package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.IRBlocks;
import cam72cam.immersiverailroading.track.graph.TrackNode;
import cam72cam.immersiverailroading.track.graph.WorldData;
import com.crystaelix.simurail.api.math.Frame3d;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.joml.Vector3dc;

/** IR coordinates are storage coordinates. A null platform is terrain, not an unidentified plot. */
final class RailSpace {
    static boolean usable(ServerSubLevel platform, SubLevel vehicle) {
        return platform == null || (platform != vehicle && !platform.isRemoved()
                && platform.logicalPose().scale().equals(1, 1, 1));
    }

    static void request(WorldData data, ServerSubLevel platform) {
        if (platform != null) ((PlotRegionRequests) data).ir$requestPlot(platform);
    }

    // Do not transform the IR samples into world space: SimuRail locates the joint's first body by start().
    static Frame3d localFrame(Pose3dc pose, Vector3dc pos, Vector3dc direction, Vector3dc up) {
        var local = new Frame3d();
        pose.transformPositionInverse(pos, local.position);
        pose.transformNormalInverse(direction, local.direction);
        pose.transformNormalInverse(up, local.vertical);
        local.direction.cross(local.vertical, local.lateral);
        return local;
    }

    static boolean owns(ServerLevel level, ServerSubLevel platform, RailSpan span) {
        return span != null && owns(level, platform, span.from())
                && (span.from().trackSingleGeometrySegment == span.to().trackSingleGeometrySegment
                    || owns(level, platform, span.to()));
    }

    private static boolean owns(ServerLevel level, ServerSubLevel platform, TrackNode node) {
        var path = node.trackSingleGeometrySegment;
        var p = path.parentAbsPos;
        if (platform == null) {
            var container = SubLevelContainer.getContainer(level);
            if (container != null && (container.inBounds(p.x >> 4, p.z >> 4)
                    || container.inBounds(path.absPos.x >> 4, path.absPos.z >> 4))) return false;
            // A moved rail can leave an old IR entry. Never force a world chunk load for this check.
            var chunk = level.getChunkSource().getChunkNow(p.x >> 4, p.z >> 4);
            return chunk == null || chunk.getBlockState(new BlockPos(p.x, p.y, p.z)).getBlock() == IRBlocks.BLOCK_RAIL.internal;
        }
        var plot = platform.getPlot();
        // A branch with an unrelocated absolute subInfoPos must not bridge two coordinate spaces.
        if (!plot.contains(p.x, p.z) || !plot.contains(path.absPos.x, path.absPos.z)) return false;
        var chunk = plot.getChunk(plot.toLocal(new ChunkPos(p.x >> 4, p.z >> 4)));
        return chunk != null && chunk.getBlockState(new BlockPos(p.x, p.y, p.z)).getBlock() == IRBlocks.BLOCK_RAIL.internal;
    }

    static boolean contains(ServerLevel level, ServerSubLevel platform, Vector3dc a, Vector3dc b) {
        if (platform != null) return platform.getPlot().contains(a) && platform.getPlot().contains(b);
        var container = SubLevelContainer.getContainer(level);
        return container == null || (!container.inBounds(a) && !container.inBounds(b));
    }
}
