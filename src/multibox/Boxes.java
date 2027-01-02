package multibox;

import java.util.*;
import com.moulberry.axiom.clipboard.Selection;
import com.moulberry.axiom.collections.PositionSet;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.mask.*;
import com.moulberry.axiom.mask.elements.ConstantMaskElement;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.render.renderable.*;
import com.moulberry.axiom.utils.ChatUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import imgui.moulberry92.ImGui;

public final class Boxes {
    private final int[] type = {0}, size = {0,0,0}, gap = {0,0,0};
    private final int[][] align = {{0},{0},{0}};
    private static final String[] ANCHORS = {"Min", "Center", "Max"};
    private static final String[] AXES = {"X", "Z", "Y"};
    private static final BoundingBoxStyle[] COLORS = Arrays.stream(new int[]{
        0xff22e5ff,0xffff6079,0xff90ff59,0xffbf83ff,0xffff9d37,0xff55ffd1
    }).mapToObj(color -> new BoundingBoxStyle(1.0f,color,false,0,0)).toArray(BoundingBoxStyle[]::new);
    private final List<RenderableBoundingBox> outlines = new ArrayList<>();
    private RenderableBoundingBox frame;
    private Grid preview;
    private BlockPos savedFirst, savedLast;
    public BlockPos first() { return savedFirst; }
    public BlockPos last() { return savedLast; }
    public boolean canReopen() { return active() && savedFirst != null && Transfer.isCurrent(); }
    public boolean active() { return type[0] == 1; }

    public void options() {
        if (ImGuiHelper.combo("Type##multibox", type, new String[]{"Normal","Multi Box"})) {
            clear();
            if (!active()) Transfer.remember(null,false);
        }
        if (!active()) return;
        ImGuiHelper.separatorWithText("Multi Box Settings");
        ImGui.text("X / Z / Y");
        ImGuiHelper.inputInt("Box Size##multibox", size);
        Performance.tip("Width X, depth Z, height Y in blocks.\n0 uses the full length. Try 16, 16, 0 for full-height boxes.");
        ImGuiHelper.inputInt("Spacing##multibox", gap);
        Performance.tip("Blocks to leave between boxes. 0 puts them side by side.");
        for (int axis=0; axis<3; axis++) {
            ImGuiHelper.combo("Align "+AXES[axis]+"##multibox",align[axis],ANCHORS);
            Performance.tip("Min starts at the lower coordinate. Max starts at the higher one.\nCenter splits the leftover space between both ends.");
            size[axis] = Math.max(size[axis],0);
            gap[axis] = Math.clamp(gap[axis],0,Integer.MAX_VALUE-size[axis]);
        }
        Grid shown = preview != null ? preview : Transfer.confirmed();
        if (shown != null) {
            ImGui.text(shown.count()+" boxes");
            if (Performance.lightweight(shown)) ImGui.textUnformatted(Performance.boundsOnly(shown) ? "Bounds only - mask hidden" : "Outlines only - mask hidden");
        }
        Performance.options();
        ImGuiHelper.separatorWithText("Box Settings");
    }

    public void clear() {
        outlines.forEach(RenderableBoundingBox::close);
        outlines.clear();
        if (frame!=null) frame.close();
        frame=null;
        preview = null;
    }

    private Grid grid(BlockPos first, BlockPos last) {
        var level = Minecraft.getInstance().level;
        var vertical = Grid.Axis.aligned(first.getY(),last.getY(),size[2],gap[2],align[2][0]);
        if (level!=null) vertical=vertical.fit(level.getMinY(),level.getMinY()+level.getHeight()-1);
        return new Grid(Grid.Axis.aligned(first.getX(),last.getX(),size[0],gap[0],align[0][0]),
            vertical,
            Grid.Axis.aligned(first.getZ(),last.getZ(),size[1],gap[1],align[1][0]));
    }

    public void draw(AxiomWorldRenderContext context, BlockPos first, BlockPos last) {
        preview = grid(first,last);
        renderGrid(context,preview);
    }

    public boolean replaceOverlay() {
        Grid grid = Transfer.confirmed();
        return grid!=null && Performance.lightweight(grid);
    }

    public void drawConfirmed(AxiomWorldRenderContext context) {
        Grid grid = Transfer.confirmed();
        if (grid != null && Selection.shouldRenderSelection()) renderGrid(context,grid);
        else if (frame!=null || !outlines.isEmpty()) clear();
    }

    private void renderGrid(AxiomWorldRenderContext context, Grid grid) {
        if (!grid.usable() || Performance.hidden()) return;
        if (Performance.lightweight(grid)) {
            if (frame==null) frame=new RenderableBoundingBox();
            long last=grid.count()-1;
            frame.render(context,COLORS[0],grid.left(0),grid.bottom(0),grid.back(0),
                grid.left(last)+grid.east().cell()-1,grid.bottom(last)+grid.up().cell()-1,grid.back(last)+grid.south().cell()-1);
            if (Performance.boundsOnly(grid) || last==0) return;
        }
        int chunks=Performance.chunks();
        var camera=context.position();
        Grid nearby=chunks==0 ? grid : new Grid(grid.east().nearbyChunks(camera.x(),chunks),
            grid.up(),grid.south().nearbyChunks(camera.z(),chunks));
        long total = nearby.count();
        int drawn=0;
        int visible = (int)Math.min(total,Math.max(1,Minecraft.getInstance().getWindow().getWidth()));
        for (int slot=0; slot<visible; slot++) {
            long index = total==visible ? slot : Math.round((double)slot*(total-1)/Math.max(1,visible-1));
            int left=nearby.left(index), bottom=nearby.bottom(index), back=nearby.back(index);
            var bounds = new net.minecraft.world.phys.AABB(left,bottom,back,
                left+(double)grid.east().cell(),bottom+(double)grid.up().cell(),back+(double)grid.south().cell());
            if (context.frustum()!=null && !context.frustum().isVisible(bounds)) continue;
            if (drawn==outlines.size()) outlines.add(new RenderableBoundingBox());
            outlines.get(drawn++).render(context,COLORS[grid.colorIndex(grid.index(left,bottom,back))],left,bottom,back,
                left+grid.east().cell()-1,bottom+grid.up().cell()-1,back+grid.south().cell()-1);
        }
    }

    public void virtualActions(BlockPos first, BlockPos last) {
        if (Batch.busy()) { Batch.controls(); return; }
        if (!ImGui.button("Save grid directly##multibox")) return;
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        Grid plan=grid(first,last);
        if (plan.up().origin()<level.getMinY() || (long)plan.up().start(plan.up().count()-1)+plan.up().cell()>level.getMinY()+level.getHeight()) {
            ChatUtils.warning("Multi Box: grid outside world height.");
            return;
        }
        Transfer.virtual(plan);
    }

    public void apply(BlockPos first, BlockPos last, int mode) {
        Transfer.invalidateVirtual();
        Grid grid = grid(first,last);
        if (!grid.usable()) {
            return;
        }
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (grid.up().origin()<level.getMinY() || (long)grid.up().start(grid.up().count()-1)+grid.up().cell()>level.getMinY()+level.getHeight()) {
            ChatUtils.warning("Multi Box: outside world height. Change Align Y.");
            return;
        }
        var mask = MaskManager.getSelectionMask();
        if (mask instanceof ConstantMaskElement constant && !constant.getConstant()) return;
        boolean independent = mode == 0 || (mode == 1 && Selection.selectedBlockCount() == 0);
        if (mask instanceof ConstantMaskElement && grid.contiguous()) {
            var min = new BlockPos(grid.left(0),grid.bottom(0),grid.back(0));
            long end = grid.count()-1;
            var max = new BlockPos(grid.left(end)+grid.east().cell()-1,grid.bottom(end)+grid.up().cell()-1,grid.back(end)+grid.south().cell()-1);
            switch (mode) {
                case 0 -> { Selection.clearSelection(); Selection.addAABB(min,max); }
                case 1 -> Selection.addAABB(min,max);
                case 2 -> Selection.subtractAABB(min,max);
                case 3 -> Selection.intersectAABB(min,max);
                default -> { return; }
            }
            remember(first,last,mode,grid,independent);
            return;
        }
        if (independent && mask instanceof ConstantMaskElement) {
            var region = new com.moulberry.axiom.render.regions.ChunkedBooleanRegion();
            for (long index=0; index<grid.count(); index++) {
                var min = new BlockPos(grid.left(index),grid.bottom(index),grid.back(index));
                region.addAABB(min,min.offset(grid.east().cell()-1,grid.up().cell()-1,grid.south().cell()-1));
            }
            Selection.set(region);
            remember(first,last,mode,grid,true);
            return;
        }
        var context = new MaskContext(level);
        var selected = new PositionSet();
        for (long index=0; index<grid.count(); index++) {
            int left=grid.left(index), bottom=grid.bottom(index), back=grid.back(index);
            for (int xx=left; xx<left+grid.east().cell(); xx++)
                for (int yy=bottom; yy<bottom+grid.up().cell(); yy++)
                    for (int zz=back; zz<back+grid.south().cell(); zz++) {
                        context.setPosition(xx,yy,zz);
                        if (mask instanceof ConstantMaskElement || mask.test(context)) selected.add(xx,yy,zz);
                    }
        }
        switch (mode) {
            case 0 -> { Selection.clearSelection(); Selection.addSet(selected); }
            case 1 -> Selection.addSet(selected);
            case 2 -> Selection.subtractSet(selected);
            case 3 -> Selection.intersectSet(selected);
            default -> { return; }
        }
        remember(first,last,mode,grid,independent);
    }

    private void remember(BlockPos first, BlockPos last, int mode, Grid grid, boolean independent) {
        Transfer.remember(grid,independent || mode == 3);
        savedFirst = independent ? first.immutable() : null;
        savedLast = independent ? last.immutable() : null;
    }
}
