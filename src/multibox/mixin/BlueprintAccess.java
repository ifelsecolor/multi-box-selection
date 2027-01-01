package multibox.mixin;

import com.moulberry.axiom.blueprint.BlueprintIo;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.world_modification.CompressedBlockEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=BlueprintIo.class,remap=false)
public interface BlueprintAccess {
    @Invoker("saveBlockData")
    static CompoundTag multibox$data(CompoundTag tag,ChunkedBlockRegion blocks,
            Long2ObjectMap<CompressedBlockEntity> tiles,List<CompoundTag> entities) {
        throw new AssertionError();
    }
}
