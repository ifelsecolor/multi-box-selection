package multibox.mixin;

import com.moulberry.axiom.editor.windows.BlueprintCreateWindow;
import com.moulberry.axiom.editor.widgets.TagListWidget;
import com.moulberry.axiom.editor.*;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.world_modification.CompressedBlockEntity;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.nbt.CompoundTag;
import imgui.moulberry92.type.ImString;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import multibox.*;

@Mixin(value=BlueprintCreateWindow.class, remap=false)
abstract class SaveMixin {
    @Shadow @Final private static ImString blueprintName;
    @Shadow @Final private static ImString authorName;
    @Shadow @Final private static TagListWidget tagListWidget;
    @Shadow private static BlueprintPreview blueprintPreview;
    @Shadow private static ChunkedBlockRegion blockRegion;
    @Shadow private static Long2ObjectMap<CompressedBlockEntity> blockEntities;
    @Shadow private static List<CompoundTag> entities;
    @Shadow private static boolean containsAir;

    @Inject(method="open", at=@At("TAIL"))
    private static void multibox$defaultName(CallbackInfo callback) {
        var transfer = Transfer.lookup(blockRegion);
        if (transfer != null && transfer.direct() && ImGuiHelper.getString(blueprintName).isBlank()) {
            blueprintName.set("box_{number}");
        }
    }

    @Inject(method="render",at=@At("HEAD"))
    private static void multibox$process(CallbackInfo callback) { Batch.tick(); }

    @Inject(method="render", at=@At(value="INVOKE", target="Lcom/moulberry/axiom/editor/BlueprintPreview;getYaw()F", ordinal=0))
    private static void multibox$hint(CallbackInfo callback) {
        var transfer = Transfer.lookup(blockRegion);
        if (transfer != null && transfer.direct()) ExportHelp.draw(transfer.exportMask());
    }

    @Inject(method="save",at=@At("HEAD"),cancellable=true)
    private static void multibox$save(String path, NativeImage image, CallbackInfo callback) {
        String name = ImGuiHelper.getString(blueprintName).trim();
        Transfer transfer = Transfer.lookup(blockRegion);
        if (transfer == null || (!transfer.direct() && !name.contains("{number}"))) return;
        callback.cancel();
        if (!name.contains("{number}")) {
            com.moulberry.axiom.utils.ChatUtils.warning("Multi Box: include {number} in the name.");
            return;
        }
        Batch.start(transfer,path,name,ImGuiHelper.getString(authorName).trim(),tagListWidget.tags(),
            blueprintPreview.getYaw(),blueprintPreview.getPitch(),containsAir,blockRegion,blockEntities,entities);
    }
}
