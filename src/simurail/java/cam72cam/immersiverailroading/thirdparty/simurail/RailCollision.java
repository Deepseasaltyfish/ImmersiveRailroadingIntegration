package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.IRBlocks;
import com.crystaelix.simurail.content.bogey.PhysicsBogeyBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback.CollisionResult;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Rapier bakes shapes per BlockState with no tile entity. UMC then falls back to a full cube.
 * Keep the collider: only discard contacts against an actual IR-guided vehicle, not all Sable bodies. */
public final class RailCollision {
    private static final Logger LOG = LoggerFactory.getLogger("IR-SimuRail");
    private static final String MODE = System.getProperty("ir.simurail.railCollision", "filter");
    private static final CollisionResult IGNORE = new CollisionResult(new Vector3d(), true);
    private static final BlockSubLevelCollisionCallback CALLBACK = RailCollision::contact;
    private static long lastReport;
    private static boolean reportedGuided;
    private static int skipped, kept;

    static void init() {
        LOG.info("[IR-SimuRail] railCollision={} (filter / observe / off)", MODE);
    }

    public static BlockSubLevelCollisionCallback callback(BlockSubLevelCollisionCallback original, BlockState state) {
        if (original != null || "off".equals(MODE)) return original;
        var block = state.getBlock();
        return block == IRBlocks.BLOCK_RAIL.internal || block == IRBlocks.BLOCK_RAIL_GAG.internal ? CALLBACK : null;
    }

    private static CollisionResult contact(BlockPos rail, BlockPos other, Vector3d point, double impact) {
        var system = SubLevelPhysicsSystem.currentlySteppingSystem;
        if (system == null) return CollisionResult.NONE;
        var level = system.getLevel();
        if (!level.getServer().isSameThread()) return CollisionResult.NONE;
        var platform = (ServerSubLevel) Sable.HELPER.getContaining(level, rail);
        if (platform != null && platform.isRemoved()) return CollisionResult.NONE;
        var body = other == null ? null : Sable.HELPER.getContaining(level, other);
        boolean guided = body instanceof ServerSubLevel vehicle && vehicle != platform && guided(vehicle, platform);
        boolean discard = guided && "filter".equals(MODE);
        if (discard) skipped++; else kept++;
        long now = System.nanoTime();
        if (lastReport == 0 || (guided && !reportedGuided) || now - lastReport >= 5_000_000_000L) {
            reportedGuided |= guided;
            LOG.info("[IR-SimuRail] contact rail={} other={} guided={} impact={} filtered={} kept={} (since last report)",
                    rail, other, guided, impact, skipped, kept);
            skipped = kept = 0;
            lastReport = now;
        }
        return discard ? IGNORE : CollisionResult.NONE;
    }

    private static boolean guided(ServerSubLevel vehicle, ServerSubLevel platform) {
        for (var actor : vehicle.getPlot().getBlockEntityActors()) {
            if (actor instanceof PhysicsBogeyBlockEntity bogey && bogey.getOptions().enabled
                    && (onRail(bogey.getAxle(true), platform) || onRail(bogey.getAxle(false), platform))) return true;
        }
        return false;
    }

    private static boolean onRail(Object axle, ServerSubLevel platform) {
        return axle instanceof IRTrackContact contact && contact.ir$onRail(platform);
    }
}
