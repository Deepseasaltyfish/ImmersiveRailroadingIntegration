package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.entity.EntityRidableRollingStock;
import cam72cam.immersiverailroading.thirdparty.sable.StockRiding;
import cam72cam.mod.entity.Player;
import cam72cam.mod.math.Vec3d;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityRidableRollingStock.class, remap = false)
abstract class StockRemountMixin {
    // Leaving an assigned seat can remount a standing player on the next tick.
    @WrapOperation(method = "lambda$onTick$0", at = @At(value = "INVOKE",
            target = "Lcam72cam/mod/entity/Player;setPosition(Lcam72cam/mod/math/Vec3d;)V"))
    private void ir$remountPosition(Player player, Vec3d pos, Operation<Void> original) {
        original.call(player, StockRiding.passengerPosition(player.internal, pos));
    }
}
