package cam72cam.immersiverailroading.thirdparty.sable;

import cam72cam.mod.math.Vec3d;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The stock and its UMC seat live in the plot; the actual passenger never should. */
public final class StockRiding {
    private StockRiding() {}

    public static boolean inPlot(Level level, Vec3 position) {
        var plots = SubLevelContainer.getContainer(level);
        return plots != null && plots.inBounds(BlockPos.containing(position));
    }

    // Match Sable's riding pivot: rotate the eye, not the feet, while keeping the player upright.
    static Vec3 worldFeet(Pose3dc pose, Vec3 localFeet, Vec3 eyeOffset, Vec3 fallback) {
        if (pose == null) return fallback; // Plot not available yet: never send remote chunk coordinates.
        return pose.transformPosition(localFeet.add(eyeOffset)).subtract(eyeOffset);
    }

    static Vec3 localFeet(Pose3dc pose, Vec3 worldFeet, Vec3 eyeOffset) {
        return pose.transformPositionInverse(worldFeet.add(eyeOffset)).subtract(eyeOffset);
    }

    public static Vec3d mountPosition(Entity stock, Entity passenger, Vec3d original) {
        var platform = Sable.HELPER.getContaining(stock);
        if (platform == null || platform.isRemoved()) return original;
        // UMC getPosition() can already be a computed seat position. Use the real feet instead.
        Vec3 feet = passenger.position();
        return new Vec3d(localFeet(platform.logicalPose(), feet, passenger.getEyePosition().subtract(feet)));
    }

    public static Vec3d passengerPosition(Entity passenger, Vec3d position) {
        Vec3 local = position.internal();
        if (!inPlot(passenger.level(), local)) return position;
        var platform = Sable.HELPER.getContaining(passenger.level(), local);
        Vec3 feet = passenger.position();
        return new Vec3d(worldFeet(platform == null || platform.isRemoved() ? null : platform.logicalPose(),
                local, passenger.getEyePosition().subtract(feet), feet));
    }
}
