package multibox;

import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;

public final class Gate implements IMixinConfigPlugin {
    private List<String> mixins = List.of();
    public void onLoad(String name) {
        var loader = FabricLoader.getInstance();
        var axiom = loader.getModContainer("axiom").map(mod -> mod.getMetadata().getVersion().getFriendlyString());
        if (!axiom.orElse("").equals("6.2.1")) {
            System.err.println("Multi Box disabled: expected Axiom 6.2.1");
            return;
        }
        String game = loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
        String prefix = game.startsWith("1.21") ? "legacy." : "";
        mixins = List.of("BoxMixin", "CopyMixin", "SaveMixin", "BlueprintAccess", "OptionsMixin", "FrameMixin")
            .stream().map(type -> prefix + type).toList();
    }
    public boolean shouldApplyMixin(String target, String mixin) { return !mixins.isEmpty(); }
    public String getRefMapperConfig() { return null; }
    public List<String> getMixins() { return mixins; }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
