package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.ImmersiveRailroading;
import cam72cam.immersiverailroading.library.Gauge;
import cam72cam.immersiverailroading.library.TrackItems;
import cam72cam.immersiverailroading.track.graph.*;
import cam72cam.mod.math.Vec3d;
import cam72cam.mod.math.Vec3i;
import cam72cam.mod.world.World;
import com.crystaelix.simurail.api.bogey.BogeySubtype;
import com.crystaelix.simurail.api.math.Frame3d;
import com.crystaelix.simurail.content.track.StraightTrackSegment;
import com.crystaelix.simurail.content.track.TrackSegment;
import com.crystaelix.simurail.content.track.TrackSegmentFinder;
import com.crystaelix.simurail.content.track.TrackSegmentHelper;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.content.trains.track.TrackMaterial;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import it.unimi.dsi.fastutil.objects.ObjectDoublePair;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3dc;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SimurailCompat {
    private static final TrackSegmentFinder FINDER = SimurailCompat::find;

    public static void init() {
        if (!TrackSegmentHelper.SEGMENT_FINDERS.contains(FINDER)) {
            TrackSegmentHelper.SEGMENT_FINDERS.add(FINDER);
            RailCollision.init();
            ImmersiveRailroading.info("Registered experimental SimuRail finder for standard IR track (tables)");
        }
    }

    private static boolean supported(Level level, SubLevel vehicle, Set<TrackMaterial.TrackType> types) {
        return level instanceof ServerLevel server && server.getServer().isSameThread()
                && types.contains(TrackMaterial.TrackType.STANDARD) && vehicle.logicalPose().scale().equals(1, 1, 1);
    }

    // Cold acquisition only. During travel even a closer parallel track must not steal the axle.
    private static ObjectDoublePair<StraightTrackSegment> find(Level level, SubLevel vehicle,
            Vector3dc pos, Vector3dc direction, Vector3dc up, boolean inverted, Set<TrackMaterial.TrackType> types) {
        if (!supported(level, vehicle, types)) return null;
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

        RailSpan.Match best = null;
        for (Vec3i parent : parents) {
            TrackMultiGeometrySegment block = data.getTrackBlockLoaded(parent);
            if (block == null || block.type == TrackItems.CROSSING) continue;
            // A parked train may be on a trailing branch after the switch was thrown. In a geometric
            // tie, visit the selected path first. Once attached, only the incoming edge decides.
            int selected = block.type.isSwitch() ? OffWorldMovementTrack.selectedPath(block.getSwitchStateEnum()) : 0;
            var paths = block.getPaths();
            for (int i = 0; i < paths.size(); i++) {
                int branch = (selected + i) % paths.size();
                for (TrackSingleGeometrySegment path : paths.get(branch).values()) {
                    if (path.gauge.value() != Gauge.STANDARD || path.pointsCache.size() < 2) continue;
                    RailSpan span = RailSpan.resolve(data, OffWorldMovementTrack.loadedPathEdge(data, path));
                    if (span == null) continue;
                    best = span.closest(pos, direction, up, inverted, best);
                    // There is no saved axle segment. A stopped wheel may be in the middle of a GAP.
                    for (TrackNodeId end : List.of(span.edge().from, span.edge().to)) {
                        for (TrackEdge edge : data.getOutgoingTrackEdges(end)) {
                            if (edge.edgeType != TrackEdge.EdgeType.GAP) continue;
                            RailSpan gap = RailSpan.resolve(data, edge);
                            if (gap != null && gap.from().point.distanceTo(gap.to().point) >= TrackNode.GAP_MIN_DIST)
                                best = gap.closest(pos, direction, up, inverted, best);
                        }
                    }
                }
            }
        }
        return best == null ? null : ObjectDoublePair.of(segment(level, best), best.contact().score());
    }

    public static boolean isIR(TrackSegment segment) {
        return segment instanceof StraightTrackSegment && segment.edgeStart() instanceof SampleLocation;
    }

    public static TrackSegment follow(TrackSegment current, ServerSubLevel vehicle, Frame3d axle,
                                      boolean inverted, BogeySubtype type) {
        ServerLevel level = vehicle.getLevel();
        if (current.dimension() != level.dimension() || !supported(level, vehicle, type.trackTypes())) return null;
        World world = World.get(level);
        WorldData data = WorldData.get(world);
        SampleLocation start = (SampleLocation) current.edgeStart();
        if (data == null) return null;
        RailSpan span = start.cursor.span();
        boolean rebuilt = !span.live(data);
        if (rebuilt || span.motion() != null) {
            var physics = SubLevelPhysicsSystem.require(level);
            double fraction = physics.getPartialPhysicsTick();
            RailSpan updated = rebuilt ? span.refreshTable(data, fraction) : span.substep(fraction);
            if (updated == null) return null;
            // A stationary bogey must also see the new constraint frame, even inside the old chord.
            var hit = start.cursor.onTable(updated, axle.position, axle.direction, axle.vertical, inverted,
                    (edge, towardTo, motion) -> RailSpan.resolve(data,
                            OffWorldMovementTrack.nextLoadedEdge(world, edge, towardTo, motion)));
            if (hit == null) return null;
            if (rebuilt) physics.getPipeline().wakeUp(vehicle);
            return segment(level, hit);
        }
        if (current.inProjectionRange(axle.position, axle.vertical)) {
            return current.inLineRange(axle.position, axle.vertical, inverted) ? current : null;
        }

        // The axle's facing and its travel direction are independent when backing up.
        double t = SampleContact.projection(current.start(), current.delta(), current.basis().vertical(),
                axle.position, axle.vertical);
        if (!Double.isFinite(t)) return null;
        boolean pastEnd = t > 0.5;
        Vector3dc tangent = current.basis().direction();
        Vec3d heading = new Vec3d(tangent.x(), tangent.y(), tangent.z()).scale(pastEnd ? 1 : -1);
        var hit = start.cursor.advance(pastEnd == start.increasing, heading, axle.position, axle.direction, axle.vertical,
                inverted, (edge, towardTo, motion) -> RailSpan.resolve(data,
                        OffWorldMovementTrack.nextLoadedEdge(world, edge, towardTo, motion)));
        return hit == null ? null : segment(level, hit);
    }

    private static StraightTrackSegment segment(Level level, RailSpan.Match match) {
        SampleContact hit = match.contact();
        var cursor = new RailSpan.Cursor(match.span(), hit.index());
        return new StraightTrackSegment(new SampleLocation(hit.start(), cursor, true).in(level),
                new SampleLocation(hit.end(), cursor, false).in(level), 0, 0, hit.normal(), TrackMaterial.ANDESITE);
    }

    // SimuRail swaps these nodes on reverse(). The cursor belongs to this axle, never to a global cache.
    static final class SampleLocation extends TrackNodeLocation {
        private final Vec3 sample;
        final RailSpan.Cursor cursor;
        private final boolean increasing;

        SampleLocation(Vector3dc point, RailSpan.Cursor cursor, boolean increasing) {
            super(point.x(), point.y(), point.z());
            sample = new Vec3(point.x(), point.y(), point.z());
            this.cursor = cursor;
            this.increasing = increasing;
        }

        @Override
        public Vec3 getLocation() {
            return sample;
        }
    }
}
