package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.ImmersiveRailroading;
import cam72cam.immersiverailroading.library.Gauge;
import cam72cam.immersiverailroading.library.TrackItems;
import cam72cam.immersiverailroading.track.graph.*;
import cam72cam.mod.math.Vec3i;
import cam72cam.mod.world.World;
import com.crystaelix.simurail.content.track.StraightTrackSegment;
import com.crystaelix.simurail.content.track.TrackSegmentFinder;
import com.crystaelix.simurail.content.track.TrackSegmentHelper;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.content.trains.track.TrackMaterial;
import dev.ryanhcode.sable.sublevel.SubLevel;
import it.unimi.dsi.fastutil.objects.ObjectDoublePair;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3dc;

import java.util.HashSet;
import java.util.Set;

/** Experimental static IR track contact only. No Create graph or simulated train movement. */
public final class SimurailCompat {
    private static final TrackSegmentFinder FINDER = SimurailCompat::find;

    public static void init() {
        if (!TrackSegmentHelper.SEGMENT_FINDERS.contains(FINDER)) {
            TrackSegmentHelper.SEGMENT_FINDERS.add(FINDER);
            ImmersiveRailroading.info("Registered experimental SimuRail finder for standard IR track");
        }
    }

    private static ObjectDoublePair<StraightTrackSegment> find(Level level, SubLevel vehicle,
            Vector3dc pos, Vector3dc direction, Vector3dc up, boolean inverted, Set<TrackMaterial.TrackType> types) {
        // WorldData and the parent index are mutable. Never query them from a physics worker.
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || !types.contains(TrackMaterial.TrackType.STANDARD)) return null;
        Vector3dc scale = vehicle.logicalPose().scale();
        if (!scale.equals(1, 1, 1)) return null;
        WorldData data = WorldData.get(World.get(level));
        if (data == null) return null;

        int x = (int) Math.floor(pos.x()), y = (int) Math.floor(pos.y()), z = (int) Math.floor(pos.z());
        Set<Vec3i> parents = new HashSet<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    var hits = data.getParentsAt(new Vec3i(x + dx, y + dy, z + dz));
                    if (hits != null) parents.addAll(hits);
                }
            }
        }

        SampleContact best = null;
        for (Vec3i parent : parents) {
            TrackMultiGeometrySegment block = data.getTrackBlockLoaded(parent);
            // A stateless finder has no incoming edge. Do not guess a route through a hub.
            if (block == null || block.type.isSwitch() || block.type.isTable() || block.type == TrackItems.CROSSING
                    || block.getPaths().size() != 1) continue;
            for (TrackSingleGeometrySegment path : block.getPaths().getFirst().values()) {
                if (path.gauge.value() != Gauge.STANDARD || path.pointsCache.size() < 2) continue;
                Vec3i origin = path.getAbsPos();
                TrackNode first = data.getTrackNode(new TrackNodeId(TrackRegionUtil.vecToRegion(origin),
                        TrackRegionUtil.toRegionBlockPos(origin), path.switchIdex, path.gauge, 0));
                if (first == null || first.trackSingleGeometrySegment != path) continue;
                // Same world offset as OffWorldMovementTrack: includes placement and rail height once.
                var offset = first.point.subtract(path.pointsCache.getFirst());
                best = SampleContact.closest(path.pointsCache, offset, pos, direction, up, inverted, best);
            }
        }
        if (best == null) return null;
        var segment = new StraightTrackSegment(new SampleLocation(best.start()).in(level),
                new SampleLocation(best.end()).in(level), 0, 0, best.normal(), TrackMaterial.ANDESITE);
        return ObjectDoublePair.of(segment, best.score());
    }

    // Create stores half-block node keys. SimuRail asks getLocation() for both ends, including on reverse().
    static final class SampleLocation extends TrackNodeLocation {
        private final Vec3 sample;

        SampleLocation(Vector3dc point) {
            super(point.x(), point.y(), point.z());
            sample = new Vec3(point.x(), point.y(), point.z());
        }

        @Override
        public Vec3 getLocation() {
            return sample;
        }
    }
}
