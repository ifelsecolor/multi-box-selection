package multibox.mixin;

import com.moulberry.axiom.editor.windows.ToolOptionsWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import multibox.Optimization;

@Mixin(value=ToolOptionsWindow.class,remap=false)
abstract class OptionsMixin {
    @Inject(method="render",at=@At(value="INVOKE",target="Lcom/moulberry/axiom/editor/ImGuiHelper;textDisabled(Ljava/lang/String;)V",shift=At.Shift.AFTER))
    private static void multibox$copyProgress(CallbackInfo callback) {
        multibox.SlicedCopy.controls();
    }

    @Inject(method="render",at=@At(value="INVOKE",target="Lcom/moulberry/axiom/tools/Tool;displayImguiOptions()V"))
    private static void multibox$status(CallbackInfo callback) { Optimization.status(); }
}
