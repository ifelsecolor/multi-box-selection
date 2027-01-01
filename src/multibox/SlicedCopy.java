package multibox;

import com.moulberry.axiom.AxiomClient;
import com.moulberry.axiom.clipboard.*;
import com.moulberry.axiom.clipboard.SelectionBuffer.CopyResult;
import com.moulberry.axiom.render.regions.*;
import com.moulberry.axiom.restrictions.AxiomPermission;
import com.moulberry.axiom.utils.ChatUtils;
import com.moulberry.axiom.world_modification.CompressedBlockEntity;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class SlicedCopy {
    private static SlicedCopy active;
    private final SelectionBuffer source;
    private final Object world=Minecraft.getInstance().level;
    private final Object clipboard=Clipboard.INSTANCE.getClipboard();
    private final CompletableFuture<CopyResult> result=new CompletableFuture<>();
    private final ChunkedBlockRegion blocks=new ChunkedBlockRegion();
    private final Long2ObjectOpenHashMap<CompressedBlockEntity> tiles=new Long2ObjectOpenHashMap<>();
    private final BlockPos offset;
    private final Sections east, up, south;
    private final LongIterator occupied;
    private final boolean air;
    private final long total, size;
    private long done;
    private CompletableFuture<CopyResult> pending;

    private SlicedCopy(SelectionBuffer source, boolean air) {
        this.source=source;
        this.air=air;
        size=source.size();
        offset=source.center().multiply(-1);
        var min=source.min();
        var max=source.max();
        east=new Sections(min.getX(),max.getX());
        up=new Sections(min.getY(),max.getY());
        south=new Sections(min.getZ(),max.getZ());
        if (source instanceof SelectionBuffer.Set selected) {
            var keys=selected.selectionRegion.unsafeGetPositionSet().chunkKeySet();
            occupied=keys.iterator();
            total=keys.size();
        } else {
            occupied=null;
            total=(long)east.count()*south.count()*up.count();
        }
    }

    static CompletableFuture<CopyResult> start(SelectionBuffer source,boolean cut,boolean air,boolean plain) {
        if (active!=null) active.cancel("New copy action");
        if (!plain || !Optimization.enabled() || source.size()<65536 || Optimization.strength(source.size())<3
                || !(source instanceof SelectionBuffer.AABB || source instanceof SelectionBuffer.Set)
                || !AxiomClient.hasPermission(AxiomPermission.CAN_EXPORT_BLOCKS)) return source.callCopy(cut,air);
        active=new SlicedCopy(source,air);
        return active.result;
    }

    public static void controls() {
        if (active==null) return;
        ImGui.textUnformatted("Copy: "+(long)(100.0*active.done/active.total)+"% ("+active.done+"/"+active.total+")");
        if (ImGui.button("Cancel Copy##multibox")) active.cancel("Cancelled");
    }

    private void cancel(String reason) {
        active=null;
        result.cancel(false);
        if (Minecraft.getInstance().level==world && world!=null) ChatUtils.warning("Copy stopped: "+reason);
    }

    public static void tick() {
        var job=active;
        if (job==null) return;
        try {
            job.advance();
        } catch (RuntimeException failure) {
            if (active==job) job.cancel(failure.toString());
        }
    }

    private void advance() {
        int strength=Optimization.strength(size);
        if (world==null || Minecraft.getInstance().level!=world || Selection.getSelectionBuffer()!=source
                || Clipboard.INSTANCE.getClipboard()!=clipboard || strength<3 || source.size()!=size
                || !AxiomClient.hasPermission(AxiomPermission.CAN_EXPORT_BLOCKS)) {
            cancel("World, selection, clipboard or settings changed");
            return;
        }
        long deadline=System.nanoTime()+(strength==4 ? 1500000L : 4000000L);
        do {
            if (pending==null) {
                var runtime=Runtime.getRuntime();
                long remaining=runtime.maxMemory()-runtime.totalMemory()+runtime.freeMemory();
                if (remaining<Math.max(128L<<20,runtime.maxMemory()/10)) {
                    cancel("Low heap space");
                    return;
                }
                var piece=section();
                if (piece==null) { done++; continue; }
                try {
                    pending=piece.callCopy(false,air);
                    if (pending.isDone()) piece.close();
                    else pending.whenCompleteAsync((value,error)->piece.close(),Minecraft.getInstance());
                } catch (RuntimeException failure) {
                    piece.close();
                    throw failure;
                }
            }
            if (!pending.isDone()) return;
            var part=pending.join();
            if (part==null) { cancel("Axiom could not read a section"); return; }
            merge(part);
            pending=null;
            done++;
        } while (done<total && System.nanoTime()<deadline);
        if (done==total) {
            active=null;
            result.complete(new CopyResult(blocks,tiles,offset));
        }
    }

    private SelectionBuffer section() {
        if (occupied!=null) {
            long key=occupied.nextLong();
            var positions=((SelectionBuffer.Set)source).selectionRegion.unsafeGetPositionSet();
            var rows=positions.getChunk(key);
            var origin=BlockPos.of(key).multiply(16);
            var region=new ChunkedBooleanRegion();
            for (int row=0;row<256;row++) {
                int bits=Short.toUnsignedInt(rows[row]);
                while (bits!=0) {
                    region.add(origin.getX()+Integer.numberOfTrailingZeros(bits),origin.getY()+(row&15),origin.getZ()+(row>>4));
                    bits&=bits-1;
                }
            }
            if (region.count()==0) { region.close(); return null; }
            return new SelectionBuffer.Set(region);
        }
        int col=(int)(done%east.count());
        int row=(int)(done/east.count()%south.count());
        int layer=(int)(done/east.count()/south.count());
        var min=new BlockPos(east.first(col),up.first(layer),south.first(row));
        var max=new BlockPos(east.last(col),up.last(layer),south.last(row));
        return new SelectionBuffer.AABB(min,max);
    }

    private void merge(CopyResult part) {
        var delta=offset.subtract(part.realOffset());
        var region=part.chunkedBlockRegion();
        if ((long)blocks.count()+region.count()>Integer.MAX_VALUE) throw new IllegalStateException("Clipboard count overflow");
        region.forEachEntry((xx,yy,zz,state)->blocks.addBlock(xx+delta.getX(),yy+delta.getY(),zz+delta.getZ(),state));
        if (part.blockEntities()!=null) for (var entry : part.blockEntities().long2ObjectEntrySet()) {
            long key=BlockPos.of(entry.getLongKey()).offset(delta).asLong();
            tiles.put(key,entry.getValue());
        }
    }
}
