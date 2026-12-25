package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.entity.EntityRollingStock;
import cam72cam.immersiverailroading.thirdparty.sable.StockRiding;
import cam72cam.mod.entity.SeatEntity;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SeatEntity.class, remap = false)
abstract class StockSeatMixin {
    // Vanilla also positions the rider, independently of UMC's seat ticker. Use the same anchor
    // instead of snapping to the car centre. Sable skips projection if the result is already world-space.
    @ModifyReturnValue(method = "getPassengerRidingPosition", at = @At("RETURN"))
    private Vec3 ir$ridingAnchor(Vec3 original, Entity passenger) {
        SeatEntity seat = (SeatEntity) (Object) this;
        if (!StockRiding.inPlot(seat.level(), seat.position()) || !(seat.getParent() instanceof EntityRollingStock stock)) {
            return original;
        }
        var rider = seat.getEntityPassenger();
        if (rider == null || rider.internal != passenger) return original;
        var local = stock.internal.calculateRiderWorldPosition(rider);
        // The passenger list can arrive before PassengerPositionsPacket.
        Vec3 feet = local == null ? passenger.position() : StockRiding.passengerPosition(passenger, local).internal();
        return feet.add(passenger.getVehicleAttachmentPoint(seat));
    }
}
