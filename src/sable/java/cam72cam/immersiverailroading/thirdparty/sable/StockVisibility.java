package cam72cam.immersiverailroading.thirdparty.sable;

import cam72cam.immersiverailroading.entity.EntityRollingStock;
import cam72cam.mod.entity.Entity;
import cam72cam.mod.math.Vec3d;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Project only a visibility query. Stock positions, prediction packets and rail IDs stay in the plot. */
public final class StockVisibility {
    private StockVisibility() {}

    public static Vec3 worldPosition(Level level, Vec3 pos) {
        var platform = Sable.HELPER.getContaining(level, pos);
        return project(platform == null || platform.isRemoved() ? null : platform.logicalPose(), pos);
    }

    static Vec3 project(Pose3dc pose, Vec3 pos) {
        return pose == null ? pos : pose.transformPosition(pos);
    }

    public static Vec3d observerCenter(Entity entity, Vec3d pos) {
        if (!(entity instanceof EntityRollingStock)) return pos;
        Vec3 local = pos.internal();
        Vec3 projected = worldPosition(entity.internal.level(), local);
        return projected == local ? pos : new Vec3d(projected);
    }
}
