package multibox;

import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import com.moulberry.axiom.clipboard.*;
import com.moulberry.axiom.mask.MaskContext;
import com.moulberry.axiom.mask.MaskElement;
import com.moulberry.axiom.mask.MaskManager;
import com.moulberry.axiom.mask.elements.ConstantMaskElement;
import com.moulberry.axiom.mask.elements.BlockConditionMaskElement;
import com.moulberry.axiom.mask.elements.NotMaskElement;
import com.moulberry.axiom.world_modification.CompressedBlockEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.Predicate;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import com.moulberry.axiom.AxiomClient;
import com.moulberry.axiom.restrictions.AxiomPermission;
import com.moulberry.axiom.editor.windows.BlueprintCreateWindow;
import com.moulberry.axiom.utils.ChatUtils;
import imgui.moulberry92.ImGui;

public record Transfer(Grid grid, BlockPos offset, MaskElement exportMask) {
    public boolean direct() { return exportMask != null; }
    private static WeakReference<SelectionBuffer> selection = new WeakReference<>(null);
    private static Grid current;
    private static final Map<ChunkedBlockRegion, Transfer> copies = Collections.synchronizedMap(new WeakHashMap<>());

    private static WeakReference<Object> world = new WeakReference<>(null);
    private static boolean pending;
    private static Grid virtualGrid;
    private static WeakReference<Object> virtualWorld = new WeakReference<>(null);
    public static void invalidateVirtual() { virtualGrid=null; }
    static boolean valid(Grid grid) {
        return grid!=null && (grid==confirmed() || (grid==virtualGrid && virtualWorld.get()!=null && virtualWorld.get()==Minecraft.getInstance().level));
    }

    static void virtual(Grid plan) {
        if (pending || Batch.busy()) return;
        virtualGrid=plan;
        virtualWorld=new WeakReference<>(Minecraft.getInstance().level);
        open(plan);
    }

    public static void remember(Grid grid, boolean independent) {
        invalidateVirtual();
        selection = new WeakReference<>(Selection.getSelectionBuffer());
        world = new WeakReference<>(Minecraft.getInstance().level);
        current = independent ? grid : null;
    }

    public static boolean isCurrent() {
        return current != null && world.get() != null && world.get() == Minecraft.getInstance().level
            && selection.get() == Selection.getSelectionBuffer() && Selection.selectedBlockCount() > 0;
    }

    public static Grid confirmed() { return isCurrent() ? current : null; }

    public static void actions() {
        if (Batch.busy()) {
            Batch.controls();
            return;
        }
        Grid grid = confirmed();
        if (grid == null) return;
        if (pending) {
            ImGui.textUnformatted("Reading selection...");
            return;
        }
        if (!ImGui.button("Save Blueprints ("+grid.count()+")##multibox")) return;
        open(grid);
    }

    private static void open(Grid grid) {
        if (!AxiomClient.hasPermission(AxiomPermission.CAN_EXPORT_BLOCKS)) {
            ChatUtils.error("Multi Box: export not allowed.");
            return;
        }
        if (Selection.copyWithEntities) {
            ChatUtils.warning("Multi Box: disable Copy Entities or use Ctrl+C for entities.");
            return;
        }
        MaskElement mask = MaskManager.getSelectionMask();
        if (mask instanceof ConstantMaskElement constant && !constant.getConstant()) {
            ChatUtils.info("Multi Box: Tool Mask excludes all blocks.");
            return;
        }
        preview(grid,0,mask);
    }

    private static void preview(Grid grid, long start, MaskElement mask) {
        if (!valid(grid) || !AxiomClient.hasPermission(AxiomPermission.CAN_EXPORT_BLOCKS)) {
            pending = false;
            return;
        }
        pending = true;
        try {
            var nextTask = CompletableFuture.delayedExecutor(0, TimeUnit.MILLISECONDS, Minecraft.getInstance());
            read(grid,start,mask,true,true).whenCompleteAsync((result,error) -> {
                pending = false;
                if (!valid(grid)) return;
                if (error != null) {
                    ChatUtils.error("Multi Box: "+error.getMessage());
                    return;
                }
                if (result == null || result.chunkedBlockRegion().isEmpty()) {
                    if (start+1 < grid.count()) preview(grid,start+1,mask);
                    else ChatUtils.info("Multi Box: no boxes matched the selection.");
                    return;
                }
                copies.put(result.chunkedBlockRegion(),new Transfer(grid,result.realOffset(),mask));
                BlueprintCreateWindow.open(result.chunkedBlockRegion(),result.blockEntities(),new ArrayList<>(),true);
            },nextTask);
        } catch (RuntimeException failure) {
            pending = false;
            ChatUtils.error("Multi Box: "+failure.getMessage());
        }
    }

    private static Predicate<BlockState> blockFilter(MaskElement mask) {
        if (mask instanceof BlockConditionMaskElement block) return block.getBlockCondition()::matches;
        if (mask instanceof NotMaskElement not && not.getChild() instanceof BlockConditionMaskElement block)
            return state -> !block.getBlockCondition().matches(state);
        return null;
    }

    private static CompletableFuture<SelectionBuffer.CopyResult> copyCell(SelectionBuffer cell, boolean air, Predicate<BlockState> filter) {
        var copy = cell.callCopy(false,air);
        if (filter == null) return copy;
        return copy.thenApplyAsync(data -> {
            if (data == null || data.chunkedBlockRegion().isEmpty()) return data;
            var blocks = new ChunkedBlockRegion();
            var tiles = new Long2ObjectOpenHashMap<CompressedBlockEntity>();
            data.chunkedBlockRegion().forEachEntry((xx,yy,zz,state) -> {
                if (!filter.test(state)) return;
                blocks.addBlock(xx,yy,zz,state);
                if (data.blockEntities() == null || data.blockEntities().isEmpty()) return;
                long key = BlockPos.asLong(xx,yy,zz);
                var tile = data.blockEntities().get(key);
                if (tile != null) tiles.put(key,tile);
            });
            return new SelectionBuffer.CopyResult(blocks,tiles,data.realOffset());
        },Minecraft.getInstance());
    }

    public static CompletableFuture<SelectionBuffer.CopyResult> read(Grid grid,long index,MaskElement mask,boolean air,boolean retainEmpty) {
        if (!valid(grid)) throw new IllegalStateException("Selection changed");
        var min = new BlockPos(grid.left(index),grid.bottom(index),grid.back(index));
        var max = min.offset(grid.east().cell()-1,grid.up().cell()-1,grid.south().cell()-1);
        SelectionBuffer selected = grid==virtualGrid ? null : Selection.getSelectionBuffer();
        SelectionBuffer cell;
        var filter = blockFilter(mask);
        boolean skipWorldTest = filter != null || (mask instanceof ConstantMaskElement constant && constant.getConstant());
        if (skipWorldTest && (selected==null || (selected instanceof SelectionBuffer.AABB && selected.contains(min.getX(),min.getY(),min.getZ())
                && selected.contains(max.getX(),max.getY(),max.getZ())))) {
            cell = new SelectionBuffer.AABB(min,max);
        } else {
            var region = new com.moulberry.axiom.render.regions.ChunkedBooleanRegion();
            var context = skipWorldTest ? null : new MaskContext(Minecraft.getInstance().level);
            for (int xx=min.getX();xx<=max.getX();xx++)
                for (int yy=min.getY();yy<=max.getY();yy++)
                    for (int zz=min.getZ();zz<=max.getZ();zz++) {
                        if (selected!=null && !selected.contains(xx,yy,zz)) continue;
                        if (context != null) {
                            context.setPosition(xx,yy,zz);
                            if (!mask.test(context)) continue;
                        }
                        region.add(xx,yy,zz);
                    }
            cell = new SelectionBuffer.Set(region);
        }
        if (selected==null) cell=com.moulberry.axiom.restrictions.ClientRestrictions.constrainSelection(cell);
        if (cell.isEmpty()) {
            cell.close();
            return CompletableFuture.completedFuture(null);
        }
        SelectionBuffer bounded=cell;
        try {
            var result=copyCell(bounded,air,filter);
            if (!air && retainEmpty) {
                result=result.thenComposeAsync(data -> {
                    if (data!=null && data.chunkedBlockRegion().isEmpty() && valid(grid)
                            && AxiomClient.hasPermission(AxiomPermission.CAN_EXPORT_BLOCKS)) return copyCell(bounded,true,filter);
                    return CompletableFuture.completedFuture(data);
                },Minecraft.getInstance());
            }
            if (!result.isDone()) return result.whenCompleteAsync((value,error) -> bounded.close(),Minecraft.getInstance());
            bounded.close();
            return result;
        } catch (RuntimeException problem) {
            bounded.close();
            throw problem;
        }
    }

    public static CompletableFuture<SelectionBuffer.CopyResult> copy(SelectionBuffer source, boolean cut, boolean air, boolean plain) {
        Grid grid = current;
        boolean track = grid != null && source == selection.get() && isCurrent();
        var future = SlicedCopy.start(source,cut,air,plain);
        if (!track) return future;
        return future.thenApply(result -> {
            if (result != null) copies.put(result.chunkedBlockRegion(), new Transfer(grid,result.realOffset(),null));
            return result;
        });
    }

    public static Transfer lookup(ChunkedBlockRegion region) { return copies.get(region); }
    public long index(int xx,int yy,int zz) {
        return grid.index(xx-offset.getX(), yy-offset.getY(), zz-offset.getZ());
    }
    public BlockPos center(long index) {
        return offset.offset(grid.left(index)+(grid.east().cell()-1)/2,
            grid.bottom(index)+(grid.up().cell()-1)/2,grid.back(index)+(grid.south().cell()-1)/2);
    }
}
