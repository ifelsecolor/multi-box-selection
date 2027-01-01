package multibox.mixin;

import java.util.concurrent.CompletableFuture;
import com.moulberry.axiom.clipboard.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import multibox.Transfer;
import multibox.Optimization;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Selection.class, remap=false)
abstract class CopyMixin {
    @Redirect(method="performCopyLikeAction", at=@At(value="INVOKE", target="Lcom/moulberry/axiom/clipboard/SelectionBuffer;callCopy(ZZ)Ljava/util/concurrent/CompletableFuture;"))
    private static CompletableFuture<SelectionBuffer.CopyResult> multibox$copy(SelectionBuffer source, boolean cut, boolean air,
            boolean withAir, boolean entities, boolean cutting, boolean clipboard, boolean placement) {
        return Transfer.copy(source,cut,air,clipboard && !placement && !entities && !cut);
    }

    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private static void multibox$render(AxiomWorldRenderContext context, boolean outline, CallbackInfo callback) {
        if (Optimization.render(context)) callback.cancel();
    }

    @Inject(method="setBuffer",at=@At("HEAD"))
    private static void multibox$reset(SelectionBuffer buffer, CallbackInfo callback) {
        Optimization.reset();
    }
}
