package multibox;

import com.mojang.blaze3d.platform.NativeImage;
import com.moulberry.axiom.AxiomClient;
import com.moulberry.axiom.blueprint.*;
import com.moulberry.axiom.editor.BlueprintPreview;
import com.moulberry.axiom.editor.windows.clipboard.BlueprintBrowserWindow;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.restrictions.AxiomPermission;
import com.moulberry.axiom.utils.*;
import com.moulberry.axiom.world_modification.CompressedBlockEntity;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import multibox.mixin.BlueprintAccess;
import com.moulberry.axiom.hooks.NativeImageExt;
import imgui.moulberry92.ImGui;
import net.minecraft.world.phys.Vec3;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class Batch {
    private static final class Part {
        final ChunkedBlockRegion blocks = new ChunkedBlockRegion();
        final Long2ObjectMap<CompressedBlockEntity> tileData = new Long2ObjectOpenHashMap<>();
        final List<CompoundTag> entities = new ArrayList<>();
        BlueprintHeader header;
        Path path;
    }

    private static Batch running;
    private final Queue<Part> queue = new ArrayDeque<>();
    private record Frame(Part part, BlueprintPreview preview, CompletableFuture<NativeImage> image) {}
    private final Queue<Frame> frames = new ArrayDeque<>();
    private final Queue<BlueprintPreview> free = new ArrayDeque<>();
    private final Queue<CompletableFuture<Path>> writes = new ArrayDeque<>();
    private final int resolution=Performance.pixels(), slots=Performance.slots();
    private final long budget=Performance.budget(), started=System.nanoTime();
    private final boolean skipAir=Performance.skipAir();
    private long assigned, skipped, total, pauseStart, pausedNanos;
    private boolean stopping;
    private String error;
    private final Object level = Minecraft.getInstance().level;
    private float yaw, pitch;
    private long saved, next;
    private Grid direct;
    private com.moulberry.axiom.mask.MaskElement exportMask;
    private boolean copyAir;
    private CompletableFuture<com.moulberry.axiom.clipboard.SelectionBuffer.CopyResult> reading;
    private String pattern, file, author;
    private List<String> tags;
    private Path target;

    public static boolean busy() { return running!=null; }
    public static void stop() {
        Batch job=running;
        if (job==null) return;
        job.stopping=true;
        job.queue.clear();
        for (Frame frame : job.frames) frame.image.thenAccept(NativeImage::close);
        job.frames.clear();
    }

    private String status() {
        long time=(pauseStart==0 ? System.nanoTime() : pauseStart)-started-pausedNanos;
        return String.format(Locale.ROOT,"%d / %d | %.1f BP/s | %.1fs",saved,total,
                saved*1e9/Math.max(1,time),time/1e9);
    }

    public static void controls() {
        var job=running;
        if (job==null) return;
        ImGui.textUnformatted(job.status());
        ImGui.progressBar((float)(job.saved+job.skipped)/Math.max(1,job.total));
        if (job.skipped!=0) ImGui.textUnformatted("Skipped: "+job.skipped);
        if (job.stopping) { ImGui.textUnformatted("Finishing writes..."); return; }
        if (ImGui.button(job.pauseStart==0 ? "Pause##multibox" : "Resume##multibox")) {
            if (job.pauseStart==0) job.pauseStart=System.nanoTime();
            else { job.pausedNanos+=System.nanoTime()-job.pauseStart; job.pauseStart=0; }
        }
        ImGui.sameLine();
        if (ImGui.button("Stop export##multibox")) stop();
    }

    public static void start(Transfer transfer, String path, String pattern, String author, List<String> tags,
            float yaw, float pitch, boolean air, ChunkedBlockRegion region,
            Long2ObjectMap<CompressedBlockEntity> tiles, List<CompoundTag> entities) {
        if (running != null) {
            ChatUtils.warning("Multi Box: another export is running.");
            return;
        }
        try {
            var job = new Batch();
            job.yaw = yaw;
            job.pitch = pitch;
            if (author.isBlank()) author = Minecraft.getInstance().player.getName().getString();
            Path target = Path.of(path).toAbsolutePath();
            String file = target.getFileName().toString().replace(".bp.bp", ".bp");
            if (!file.contains("{number}")) throw new IOException("Keep {number} in the file name.");
            if (!file.endsWith(".bp")) file += ".bp";
            if (transfer.direct()) {
                job.direct=transfer.grid();
                job.total=job.direct.count();
                job.exportMask=transfer.exportMask();
                job.copyAir=com.moulberry.axiom.clipboard.Selection.copyWithAir;
                job.pattern=pattern;
                job.file=file;
                job.target=target;
                job.author=author;
                job.tags=List.copyOf(tags);
                ChatUtils.info("Multi Box: reading "+job.direct.count()+" boxes. Keep the selection and Editor open.");
                running=job;
                return;
            }
            var parts = new TreeMap<Long,Part>();
            region.forEachEntry((xx,yy,zz,state) -> {
                long index = transfer.index(xx,yy,zz);
                if (index < 0) throw new IllegalArgumentException("Copy only one Multi Box grid (Replace mode).");
                BlockPos local = new BlockPos(xx,yy,zz).subtract(transfer.center(index));
                Part part=parts.computeIfAbsent(index,key -> new Part());
                part.blocks.addBlock(local,state);
                if (tiles != null) {
                    var data = tiles.get(BlockPos.asLong(xx,yy,zz));
                    if (data != null) part.tileData.put(local.asLong(),data);
                }
            });
            if (entities != null) for (var entity : entities) {
                var pos = BlockPos.containing(EntityDataUtils.getEntityPosition(entity));
                long index = transfer.index(pos.getX(),pos.getY(),pos.getZ());
                if (!parts.containsKey(index)) continue;
                var copy = entity.copy();
                EntityDataUtils.offsetEntityRecursive(copy, Vec3.atLowerCornerOf(transfer.center(index)).scale(-1));
                parts.get(index).entities.add(copy);
            }
            for (Part part : parts.values()) {
                if (part.blocks.isEmpty()) continue;
                String number = Integer.toString(job.queue.size()+1);
                part.path = target.resolveSibling(file.replace("{number}",number));
                if (Files.exists(part.path)) throw new IOException("Already exists: "+part.path.getFileName());
                part.header = new BlueprintHeader(pattern.replace("{number}",number),author,List.copyOf(tags),
                    yaw,pitch,false,part.blocks.count(),air);
                job.queue.add(part);
            }
            if (job.queue.isEmpty()) throw new IOException("No blocks to export.");
            job.total=job.queue.size();
            ChatUtils.info("Multi Box: exporting "+job.queue.size()+" blueprints.");
            running = job;
        } catch (Exception problem) {
            ChatUtils.error("Multi Box: "+problem);
        }
    }

    public static void tick() {
        var job = running;
        if (job == null) return;
        try {
            long until=System.nanoTime()+job.budget;
            do {
                if (!job.step()) break;
            } while (System.nanoTime()<until);
        } catch (Exception problem) {
            job.error=problem.toString();
            stop();
        }
    }

    private void readNext() throws IOException {
        if (reading==null) {
            reading=Transfer.read(direct,next++,exportMask,copyAir,!skipAir);
            return;
        }
        if (!reading.isDone()) return;
        var result=reading.join();
        reading=null;
        if (result==null || result.chunkedBlockRegion().isEmpty()) { skipped++; return; }
        var part=new Part();
        var center=new Transfer(direct,result.realOffset(),exportMask).center(next-1);
        boolean[] hasSolid={false};
        if (copyAir && skipAir) result.chunkedBlockRegion().forEachEntry((xx,yy,zz,state) -> {
            if (!state.isAir()) hasSolid[0]=true;
        });
        if (skipAir && copyAir && !hasSolid[0]) { skipped++; return; }
        boolean[] includesAir={copyAir};
        result.chunkedBlockRegion().forEachEntry((xx,yy,zz,state) -> {
            if (!includesAir[0] && state.isAir()) includesAir[0]=true;
            int localX=xx-center.getX(), localY=yy-center.getY(), localZ=zz-center.getZ();
            part.blocks.addBlock(localX,localY,localZ,state);
            if (result.blockEntities()!=null && !result.blockEntities().isEmpty()) {
                var data=result.blockEntities().get(BlockPos.asLong(xx,yy,zz));
                if(data!=null) part.tileData.put(BlockPos.asLong(localX,localY,localZ),data);
            }
        });
        assigned++;
        part.path=target.resolveSibling(direct.exportName(file,next-1,assigned));
        if (Files.exists(part.path)) throw new IOException("Already exists: "+part.path.getFileName());
        part.header=new BlueprintHeader(direct.exportName(pattern,next-1,assigned),author,tags,yaw,pitch,false,part.blocks.count(),includesAir[0]);
        queue.add(part);
    }

    private static byte[] nbt(CompoundTag tag) throws IOException {
        var bytes=new ByteArrayOutputStream();
        try (var output=new DataOutputStream(bytes)) { NbtIo.write(tag,output); }
        return bytes.toByteArray();
    }

    private void encode(Frame frame) throws IOException {
        Part part=frame.part;
        try (NativeImage image=frame.image.join()) {
            byte[] thumbnail=((NativeImageExt)(Object)image).axiom$asByteArray();
            var data=BlueprintAccess.multibox$data(new CompoundTag(),part.blocks,part.tileData,part.entities);
            writes.add(BlueprintWriter.submit(part.path,nbt(part.header.save(new CompoundTag())),thumbnail,nbt(data)));
        } finally {
            frame.preview.clear();
            free.add(frame.preview);
            part.blocks.clear();
        }
    }

    private boolean step() throws IOException {
        if (!writes.isEmpty() && writes.element().isDone()) {
            Path path=writes.remove().join();
            saved++;
            BlueprintBrowserWindow.updatedBlueprintPaths.add(path);
            return true;
        }
        boolean exhausted=direct==null || (reading==null && next>=direct.count());
        if (stopping || (exhausted && queue.isEmpty() && frames.isEmpty())) {
            if (!writes.isEmpty()) return false;
            running=null;
            if (error!=null) ChatUtils.error("Multi Box: "+error+" | "+status());
            else ChatUtils.info((stopping?"Stopped: ":"Saved: ")+status()+" | skipped "+skipped);
            return false;
        }
        if (level != Minecraft.getInstance().level || !AxiomClient.hasPermission(AxiomPermission.CAN_EXPORT_BLOCKS))
            throw new IOException("World changed or export not allowed.");
        if (direct!=null && !Transfer.valid(direct)) throw new IOException("Selection changed");
        if (pauseStart!=0 || writes.size()>=slots*2) return false;
        if (!frames.isEmpty() && frames.element().image.isDone()) {
            encode(frames.remove());
            return true;
        }
        if (frames.size()>=slots) return false;
        if (queue.isEmpty()) {
            if (exhausted || (reading!=null && !reading.isDone())) return false;
            readNext();
            return true;
        }
        Part part=queue.remove();
        BlueprintPreview preview=free.isEmpty()?new BlueprintPreview():free.remove();
        preview.setBlockRegion(part.blocks);
        preview.setYaw(yaw,false);
        preview.setPitch(pitch,false);
        CompletableFuture<NativeImage> image=preview.render(resolution,false,false)==-1
            ? CompletableFuture.completedFuture(new NativeImage(96,96,true)) : preview.toNativeImage(96,true);
        frames.add(new Frame(part,preview,image));
        return true;
    }
}
