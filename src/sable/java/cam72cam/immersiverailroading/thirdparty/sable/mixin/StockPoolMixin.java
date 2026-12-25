package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.entity.EntityRollingStock;
import cam72cam.immersiverailroading.thirdparty.sable.StockVisibility;
import cam72cam.mod.entity.EntityPool;
import cam72cam.mod.entity.ModdedEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityPool.class, remap = false)
abstract class StockPoolMixin {
    // The same distance gates despawn and wake. Keep the orphan's actual spawn chunk in plot space.
    @WrapOperation(method = "checkProximity", at = @At(value = "INVOKE",
            target = "Lcam72cam/mod/entity/ModdedEntity;position()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 ir$poolPosition(ModdedEntity entity, Operation<Vec3> original) {
        Vec3 pos = original.call(entity);
        return entity.getSelf() instanceof EntityRollingStock ? StockVisibility.worldPosition(entity.level(), pos) : pos;
    }
}
