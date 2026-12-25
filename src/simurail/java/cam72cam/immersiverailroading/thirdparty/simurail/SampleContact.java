package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.track.VecYPR;
import cam72cam.mod.math.Vec3d;
import com.crystaelix.simurail.api.math.Basis3d;
import com.crystaelix.simurail.api.math.SimurailMath;
import com.crystaelix.simurail.content.SimurailTracks;
import com.crystaelix.simurail.content.track.TrackSegment;
import com.crystaelix.simurail.content.track.TrackSegmentHelper;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.List;

/** One chord of the final IR polyline. Index is always the lower sample, regardless of vehicle orientation. */
record SampleContact(int index, Vector3dc start, Vector3dc end, Vector3dc normal, double score) {
    // IR supplies the rail head; Create uses the track base.
    private static final double HEIGHT = SimurailTracks.STANDARD_HEIGHT;

    static SampleContact closest(List<VecYPR> points, Vec3d offset, Vector3dc pos, Vector3dc dir,
                                 Vector3dc up, boolean inverted, SampleContact best) {
        double x = pos.x() - offset.x, y = pos.y() - offset.y, z = pos.z() - offset.z;
        for (int i = 0; i + 1 < points.size(); i++) {
            VecYPR a = points.get(i), b = points.get(i + 1);
            // Broad phase includes the normal correction, even on a banked track.
            if (x < Math.min(a.x, b.x) - 2.5 || x > Math.max(a.x, b.x) + 2.5
                    || y < Math.min(a.y, b.y) - 2.5 || y > Math.max(a.y, b.y) + 2.5
                    || z < Math.min(a.z, b.z) - 2.5 || z > Math.max(a.z, b.z) + 2.5) continue;
            Chord chord = chord(a, b, offset);
            if (chord == null) continue;
            SampleContact hit = chord.match(i, pos, dir, up, inverted);
            if (hit != null && (best == null || hit.score < best.score)) best = hit;
        }
        return best;
    }

    static Chord chord(VecYPR a, VecYPR b, Vec3d offset) {
        if (a.distanceTo(b) < 1e-6) return null;
        Vec3d na = a.toMatrix3().up(), nb = b.toMatrix3().up();
        Vector3d start = base(a, offset, na), end = base(b, offset, nb);
        Vec3d normal = na.add(nb);
        return chord(start, end, new Vector3d(normal.x, normal.y, normal.z));
    }

    static Chord chord(Vector3dc start, Vector3dc end, Vector3dc normal) {
        Vector3d delta = end.sub(start, new Vector3d());
        if (!(delta.lengthSquared() > 1e-12)) return null;
        var basis = new Basis3d().orthogonalized(delta, normal);
        return basis.vertical.isFinite() ? new Chord(start, end, delta, basis) : null;
    }

    record Chord(Vector3dc start, Vector3dc end, Vector3dc delta, Basis3d basis) {
        SampleContact match(int index, Vector3dc pos, Vector3dc dir, Vector3dc up, boolean inverted) {
            double angle = 1 - Math.min(1, Math.abs(basis.direction.dot(dir)));
            if (!(angle <= 0.7) || !TrackSegment.inSegmentRange(start, delta, basis.vertical,
                    basis.lateral, pos, up, inverted)) return null;
            double score = SimurailMath.distanceSquaredLinePoint(start, delta, pos)
                    + TrackSegmentHelper.ORIENT_SCORE_WEIGHT * angle;
            return Double.isFinite(score) ? new SampleContact(index, start, end, basis.vertical, score) : null;
        }
    }

    // Use the same projected contact as TrackSegment.inProjectionRange, not the raw axle centre.
    static double projection(Vector3dc start, Vector3dc delta, Vector3dc normal, Vector3dc pos, Vector3dc up) {
        double distance = SimurailMath.intersectPlaneLine(pos, up, start, normal);
        return SimurailMath.projectTLinePoint(start, delta, new Vector3d(pos).fma(distance, up));
    }

    static Vector3d base(VecYPR p, Vec3d offset, Vec3d n) {
        return new Vector3d(p.x + offset.x - HEIGHT * n.x, p.y + offset.y - HEIGHT * n.y, p.z + offset.z - HEIGHT * n.z);
    }
}
