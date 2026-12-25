package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.library.Gauge;
import cam72cam.immersiverailroading.library.TrackItems;
import cam72cam.immersiverailroading.track.VecYPR;
import cam72cam.immersiverailroading.track.graph.*;
import cam72cam.mod.math.Vec3d;
import org.joml.Vector3dc;

import java.util.List;

/** A view of a directed IR edge, not a second graph. An axle retains only its current span and sample. */
record RailSpan(TrackEdge edge, TrackNode from, TrackNode to, List<VecYPR> points, Vec3d offset,
                int first, int last, TableMotion motion) {
    RailSpan(TrackEdge edge, TrackNode from, TrackNode to, List<VecYPR> points, Vec3d offset, int first, int last) {
        this(edge, from, to, points, offset, first, last, null);
    }

    static RailSpan resolve(WorldData data, TrackEdge edge) {
        if (edge == null) return null;
        TrackNode from = data.getTrackNode(edge.from), to = data.getTrackNode(edge.to);
        if (!supported(data, from) || !supported(data, to)) return null;
        if (edge.edgeType == TrackEdge.EdgeType.GAP) {
            // GAP node points already include both placement and rail height. No second offset.
            return new RailSpan(edge, from, to, List.of(from.point, to.point), Vec3d.ZERO, 0, 1);
        }
        if (from.trackSingleGeometrySegment != to.trackSingleGeometrySegment || from.index == to.index) return null;
        var points = from.trackSingleGeometrySegment.pointsCache;
        return new RailSpan(edge, from, to, points, from.point.subtract(points.get(from.index)), from.index, to.index);
    }

    private static boolean supported(WorldData data, TrackNode node) {
        if (node == null) return false;
        var path = node.trackSingleGeometrySegment;
        var block = data.getTrackBlockLoaded(path.parentAbsPos);
        return block != null && block.type != TrackItems.CROSSING
                && path.gauge.value() == Gauge.STANDARD && node.index >= 0 && node.index < path.pointsCache.size();
    }

    boolean live(WorldData data) {
        return data.getTrackNode(edge.from) == from && data.getTrackNode(edge.to) == to
                && data.getTrackEdges().contains(edge)
                && (edge.edgeType == TrackEdge.EdgeType.GAP || points == from.trackSingleGeometrySegment.pointsCache);
    }

    // WorldData.updateTablePos keeps the path objects, but replaces nodes, edges and the sample list.
    // A rebuild at the same coordinates (new path object) must instead invalidate the contact.
    RailSpan refreshTable(WorldData data, double fraction) {
        if (!table(data, from) && !table(data, to)) return null;
        TrackEdge replacement = null;
        if (edge.edgeType == TrackEdge.EdgeType.NORMAL && points.size() != from.trackSingleGeometrySegment.pointsCache.size()) {
            // If rounding changed the sample count the old last node ID is no longer the endpoint.
            replacement = OffWorldMovementTrack.loadedPathEdge(data, from.trackSingleGeometrySegment);
        } else {
            for (var candidate : data.getOutgoingTrackEdges(edge.from)) {
                if (edge.equals(candidate)) {
                    replacement = candidate;
                    break;
                }
            }
        }
        RailSpan target = resolve(data, replacement);
        if (target == null || target.from.trackSingleGeometrySegment != from.trackSingleGeometrySegment
                || target.to.trackSingleGeometrySegment != to.trackSingleGeometrySegment) return null;
        return target.movingFrom(points, offset, fraction);
    }

    private static boolean table(WorldData data, TrackNode node) {
        var parent = data.getTrackBlockLoaded(node.trackSingleGeometrySegment.parentAbsPos);
        return parent != null && parent.type.isTable();
    }

    RailSpan movingFrom(List<VecYPR> oldPoints, Vec3d oldOffset, double fraction) {
        TableMotion step = fraction >= 1 ? null : new TableMotion(oldPoints, oldOffset, fraction);
        return new RailSpan(edge, from, to, points, offset, first, last, step);
    }

    RailSpan substep(double fraction) {
        // Discard the previous list on the last substep. Never chain snapshots across ticks.
        return movingFrom(motion.points(), motion.offset(), fraction);
    }

    private SampleContact.Chord chord(int i) {
        VecYPR a = points.get(i), b = points.get(i + 1);
        if (edge.edgeType == TrackEdge.EdgeType.GAP && a.distanceTo(b) < TrackNode.GAP_MIN_DIST) return null;
        var target = SampleContact.chord(a, b, offset);
        return motion == null || target == null ? target : motion.blend(target, i, points.size());
    }

    Match closest(Vector3dc pos, Vector3dc dir, Vector3dc up, boolean inverted, Match best) {
        SampleContact previous = best == null ? null : best.contact;
        SampleContact hit = SampleContact.closest(points, offset, pos, dir, up, inverted, previous);
        return hit == previous ? best : new Match(this, hit);
    }

    interface Next {
        RailSpan exit(TrackEdge incoming, boolean towardTo, Vec3d heading);
    }

    record Cursor(RailSpan span, int index) {
        /** Reproject on the same moving deck, not on a nearby approach or another track. */
        Match onTable(RailSpan updated, Vector3dc pos, Vector3dc dir, Vector3dc up, boolean inverted, Next next) {
            int i = index;
            if (span.points.size() != updated.points.size()) {
                i = (int) ((index + 0.5) * (updated.points.size() - 1) / (span.points.size() - 1));
            }
            var chord = updated.chord(i);
            if (chord == null) return null;
            SampleContact hit = chord.match(i, pos, dir, up, inverted);
            if (hit != null) return new Match(updated, hit);
            double t = SampleContact.projection(chord.start(), chord.delta(), chord.basis().vertical, pos, up);
            if (!Double.isFinite(t) || (t >= 0 && t <= 1)) return null;
            Vector3dc tangent = chord.basis().direction;
            Vec3d heading = new Vec3d(tangent.x(), tangent.y(), tangent.z()).scale(t > 1 ? 1 : -1);
            return new Cursor(updated, i).advance(t > 1, heading, pos, dir, up, inverted, next);
        }

        /** Walk only the contiguous samples on the chosen route. No parent scan, including at a turnout. */
        Match advance(boolean increasing, Vec3d heading, Vector3dc pos, Vector3dc dir, Vector3dc up,
                      boolean inverted, Next next) {
            RailSpan current = span;
            int step = increasing ? 1 : -1;
            int i = index + step;
            // Bound teleports, repeated samples and cycles of zero-length GAPs.
            for (int hops = 0; hops < 64; hops++) {
                if (i < Math.min(current.first, current.last) || i >= Math.max(current.first, current.last)) {
                    boolean towardTo = step == Integer.compare(current.last, current.first);
                    current = next.exit(current.edge, towardTo, heading);
                    if (current == null) return null;
                    step = Integer.compare(current.last, current.first);
                    i = step > 0 ? current.first : current.first - 1;
                }
                var chord = current.chord(i);
                if (chord != null) {
                    SampleContact hit = chord.match(i, pos, dir, up, inverted);
                    if (hit != null) return new Match(current, hit);
                    // Skip only chords already passed. A lateral miss is not a reason to hunt ahead.
                    double t = SampleContact.projection(chord.start(), chord.delta(), chord.basis().vertical, pos, up);
                    if (!Double.isFinite(t) || (step > 0 ? t <= 1 : t >= 0)) return null;
                    Vector3dc tangent = chord.basis().direction;
                    heading = new Vec3d(tangent.x(), tangent.y(), tangent.z()).scale(step);
                }
                i += step;
            }
            return null;
        }
    }

    record Match(RailSpan span, SampleContact contact) {}
}
