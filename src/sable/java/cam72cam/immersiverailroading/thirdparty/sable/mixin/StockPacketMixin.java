package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.thirdparty.sable.StockVisibility;
import cam72cam.mod.entity.Entity;
import cam72cam.mod.math.Vec3d;
import cam72cam.mod.net.Packet;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Packet.class, remap = false)
abstract class StockPacketMixin {
    @WrapOperation(method = "sendToObserving", at = @At(value = "INVOKE",
            target = "Lcam72cam/mod/entity/Entity;getPosition()Lcam72cam/mod/math/Vec3d;"))
    private Vec3d ir$recipientCenter(Entity entity, Operation<Vec3d> original) {
        return StockVisibility.observerCenter(entity, original.call(entity));
    }
}
