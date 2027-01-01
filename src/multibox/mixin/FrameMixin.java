package multibox.mixin;

import multibox.SlicedCopy;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Minecraft.class,remap=false)
abstract class FrameMixin {
    @Inject(method="runTick",at=@At("HEAD"))
    private void multibox$advance(CallbackInfo callback) { SlicedCopy.tick(); }
}
