package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.entity.EntityCoupleableRollingStock;
import cam72cam.immersiverailroading.entity.physics.Simulation;
import cam72cam.immersiverailroading.thirdparty.sable.StockVisibility;
import cam72cam.mod.entity.Player;
import cam72cam.mod.math.Vec3d;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Simulation.class, remap = false)
abstract class StockSimulationMixin {
    // UMC substitutes the logical in-car position for a mounted player's getPosition().
    @WrapOperation(method = "lambda$new$2(Lcam72cam/immersiverailroading/entity/EntityCoupleableRollingStock;DLcam72cam/mod/entity/Player;)Z",
            at = @At(value = "INVOKE", target = "Lcam72cam/mod/entity/Player;getPosition()Lcam72cam/mod/math/Vec3d;"))
    private static Vec3d ir$viewerPosition(Player player, Operation<Vec3d> original) {
        Vec3d pos = original.call(player);
        return player.internal.isPassenger() ? new Vec3d(StockVisibility.worldPosition(player.internal.level(), pos.internal())) : pos;
    }

    // Restrict this to the player-distance predicate, never the constructor's VehicleRef or coupler calculations.
    @WrapOperation(method = "lambda$new$2(Lcam72cam/immersiverailroading/entity/EntityCoupleableRollingStock;DLcam72cam/mod/entity/Player;)Z",
            at = @At(value = "INVOKE", target = "Lcam72cam/immersiverailroading/entity/EntityCoupleableRollingStock;getPosition()Lcam72cam/mod/math/Vec3d;"))
    private static Vec3d ir$predictionCenter(EntityCoupleableRollingStock stock, Operation<Vec3d> original) {
        return StockVisibility.observerCenter(stock, original.call(stock));
    }
}
