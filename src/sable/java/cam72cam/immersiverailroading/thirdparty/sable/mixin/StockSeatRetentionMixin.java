package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.entity.EntityRollingStock;
import cam72cam.immersiverailroading.thirdparty.sable.StockRiding;
import cam72cam.mod.entity.SeatEntity;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntitySubLevelUtil.class, remap = false)
abstract class StockSeatRetentionMixin {
    // UMC spawns the proxy at the car and keeps writing its plot position. Do not kick it into
    // the world for only the first tick, or tag every UMC seat (including non-IR vehicles).
    @ModifyReturnValue(method = "shouldKick", at = @At("RETURN"))
    private static boolean ir$retainStockSeat(boolean kick, Entity entity) {
        if (kick && entity instanceof SeatEntity seat && StockRiding.inPlot(seat.level(), seat.position())) {
            return !(seat.getParent() instanceof EntityRollingStock);
        }
        return kick;
    }
}
