package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.entity.EntityRollingStock;
import cam72cam.immersiverailroading.thirdparty.sable.StockRiding;
import cam72cam.mod.entity.Entity;
import cam72cam.mod.entity.ModdedEntity;
import cam72cam.mod.math.Vec3d;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ModdedEntity.class, remap = false)
abstract class StockPassengerMixin {
    @WrapOperation(method = "calculatePassengerOffset", at = @At(value = "INVOKE",
            target = "Lcam72cam/mod/entity/Entity;getPosition()Lcam72cam/mod/math/Vec3d;"))
    private Vec3d ir$mountPosition(Entity passenger, Operation<Vec3d> original) {
        ModdedEntity stock = (ModdedEntity) (Object) this;
        Vec3d pos = original.call(passenger);
        return stock.getSelf() instanceof EntityRollingStock ? StockRiding.mountPosition(stock, passenger.internal, pos) : pos;
    }

    // UMC writes outside vanilla positionRider, including when restoring passengers from NBT.
    // Keep the UMC offset, door checks, dismount block search and inter-car transfers in plot space.
    @WrapOperation(method = {"updateSeat", "removeSeat", "lambda$load$1"}, require = 3, at = @At(value = "INVOKE",
            target = "Lcam72cam/mod/entity/Entity;setPosition(Lcam72cam/mod/math/Vec3d;)V"))
    private void ir$passengerPosition(Entity passenger, Vec3d pos, Operation<Void> original) {
        if (((ModdedEntity) (Object) this).getSelf() instanceof EntityRollingStock) {
            pos = StockRiding.passengerPosition(passenger.internal, pos);
        }
        original.call(passenger, pos);
    }

    @WrapOperation(method = "updateSeat", at = @At(value = "INVOKE",
            target = "Lcam72cam/mod/entity/Entity;setVelocity(Lcam72cam/mod/math/Vec3d;)V"))
    private void ir$passengerMotion(Entity passenger, Vec3d motion, Operation<Void> original) {
        ModdedEntity stock = (ModdedEntity) (Object) this;
        if (stock.getSelf() instanceof EntityRollingStock) {
            var platform = Sable.HELPER.getContaining(stock);
            if (platform != null && !platform.isRemoved()) {
                motion = new Vec3d(platform.logicalPose().transformNormal(motion.internal()));
            }
        }
        original.call(passenger, motion);
    }
}
