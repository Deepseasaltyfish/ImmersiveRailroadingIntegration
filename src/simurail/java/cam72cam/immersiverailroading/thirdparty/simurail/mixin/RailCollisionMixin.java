package cam72cam.immersiverailroading.thirdparty.simurail.mixin;

import cam72cam.immersiverailroading.thirdparty.simurail.RailCollision;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockWithSubLevelCollisionCallback.class, remap = false)
interface RailCollisionMixin {
    // Sable queries this method both for neighborhood flags and for the cached Rapier collider.
    @ModifyReturnValue(method = "sable$getCallback(Lnet/minecraft/world/level/block/state/BlockState;)Ldev/ryanhcode/sable/api/physics/callback/BlockSubLevelCollisionCallback;",
            at = @At("RETURN"))
    private static BlockSubLevelCollisionCallback ir$railContact(BlockSubLevelCollisionCallback original, BlockState state) {
        return RailCollision.callback(original, state);
    }
}
