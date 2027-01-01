package multibox.mixin;

import com.moulberry.axiom.gizmo.Gizmo;
import com.moulberry.axiom.clipboard.Selection;
import imgui.moulberry92.ImGui;
import com.moulberry.axiom.tools.box_select.BoxSelectTool;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import multibox.Boxes;
import multibox.Transfer;

@Mixin(value = BoxSelectTool.class, remap = false)
abstract class BoxMixin {
    @Shadow private Gizmo firstGizmo;
    @Shadow private Gizmo secondGizmo;
    @Shadow @Final private int[] mode;
    @Shadow private void setupGizmos(BlockPos first, BlockPos last) { throw new AssertionError(); }
    @Unique private final Boxes multibox$boxes = new Boxes();

    @Inject(method="displayImguiOptions", at=@At(value="INVOKE", target="Lcom/moulberry/axiom/editor/ImGuiHelper;separatorWithText(Ljava/lang/String;)V", ordinal=0, shift=At.Shift.AFTER))
    private void multibox$options(CallbackInfo callback) {
        multibox$boxes.options();
        if (firstGizmo == null && multibox$boxes.canReopen() && ImGui.button("Edit Grid##multibox")) {
            Selection.clearSelection();
            setupGizmos(multibox$boxes.first(), multibox$boxes.last());
        }
    }

    @ModifyArgs(method="render", at=@At(value="INVOKE", target="Lcom/moulberry/axiom/render/renderable/RenderableBoundingBox;render(Lcom/moulberry/axiom/render/AxiomWorldRenderContext;Lcom/moulberry/axiom/render/renderable/BoundingBoxStyle;IIIIII)V"))
    private void multibox$drag(Args args) {
        if (multibox$boxes.active()) multibox$boxes.draw(args.get(0),
            new BlockPos(args.<Integer>get(2),args.<Integer>get(3),args.<Integer>get(4)),
            new BlockPos(args.<Integer>get(5),args.<Integer>get(6),args.<Integer>get(7)));
    }

    @Inject(method="render", at=@At(value="INVOKE", target="Lcom/moulberry/axiom/render/renderable/RenderableBoundingBox;render(Lcom/moulberry/axiom/render/AxiomWorldRenderContext;Lcom/moulberry/axiom/render/renderable/BoundingBoxStyle;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V"))
    private void multibox$adjust(AxiomWorldRenderContext context, CallbackInfo callback) {
        if (multibox$boxes.active()) multibox$boxes.draw(context, firstGizmo.getTargetPosition(), secondGizmo.getTargetPosition());
    }

    @Inject(method="resetWithoutApplyingSelection", at=@At("HEAD"))
    private void multibox$clear(CallbackInfo callback) { multibox$boxes.clear(); }

    @Inject(method="render",at=@At("RETURN"))
    private void multibox$colors(AxiomWorldRenderContext context, CallbackInfo callback) {
        if (multibox$boxes.active() && firstGizmo == null && dragOrigin == null) multibox$boxes.drawConfirmed(context);
    }

    @Shadow private BlockPos dragOrigin;

    @Redirect(method="render",at=@At(value="INVOKE",target="Lcom/moulberry/axiom/clipboard/Selection;render(Lcom/moulberry/axiom/render/AxiomWorldRenderContext;Z)V"))
    private void multibox$overlay(AxiomWorldRenderContext context, boolean flag) {
        if (multibox$boxes.active() && firstGizmo==null && dragOrigin==null && multibox$boxes.replaceOverlay()) return;
        Selection.render(context,flag);
    }

    @Inject(method="displayImguiOptions",at=@At("TAIL"))
    private void multibox$actions(CallbackInfo callback) {
        if (!multibox$boxes.active()) return;
        if (firstGizmo!=null && secondGizmo!=null) {
            multibox$boxes.virtualActions(firstGizmo.getTargetPosition(),secondGizmo.getTargetPosition());
        } else if (dragOrigin==null) Transfer.actions();
    }

    @Inject(method="applyActiveSelection", at=@At("HEAD"), cancellable=true)
    private void multibox$apply(CallbackInfo callback) {
        if (multibox$boxes.active()) {
            callback.cancel();
            multibox$boxes.apply(firstGizmo.getTargetPosition(), secondGizmo.getTargetPosition(), mode[0]);
        }
    }
}
