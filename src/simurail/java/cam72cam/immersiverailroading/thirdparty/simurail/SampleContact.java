package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.track.VecYPR;
import cam72cam.mod.math.Vec3d;
import com.crystaelix.simurail.api.math.Basis3d;
import com.crystaelix.simurail.api.math.SimurailMath;
import com.crystaelix.simurail.content.track.TrackSegment;
import com.crystaelix.simurail.content.track.TrackSegmentHelper;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.List;

/** One chord of IR's final polyline, not a second fit of the base curve. */
record SampleContact(Vector3dc start, Vector3dc end, Vector3dc normal, double score) {
    static SampleContact closest(List<VecYPR> points, Vec3d offset, Vector3dc pos, Vector3dc dir,
                                 Vector3dc up, boolean inverted, SampleContact best) {
        double x = pos.x() - offset.x, y = pos.y() - offset.y, z = pos.z() - offset.z;
        for (int i = 1; i < points.size(); i++) {
            VecYPR a = points.get(i - 1), b = points.get(i);
            // Reject distant chords before computing orientation matrices on long tracks.
            if (x < Math.min(a.x, b.x) - 2 || x > Math.max(a.x, b.x) + 2
                    || y < Math.min(a.y, b.y) - 2 || y > Math.max(a.y, b.y) + 2
                    || z < Math.min(a.z, b.z) - 2 || z > Math.max(a.z, b.z) + 2) continue;
            var delta = new Vector3d(b.x - a.x, b.y - a.y, b.z - a.z);
            if (!(delta.lengthSquared() > 1e-12)) continue;
            double angle = 1 - Math.min(1, Math.abs(delta.dot(dir)) / delta.length());
            if (!(angle <= 0.7)) continue;
            var start = new Vector3d(a.x + offset.x, a.y + offset.y, a.z + offset.z);
            double score = SimurailMath.distanceSquaredLinePoint(start, delta, pos)
                    + TrackSegmentHelper.ORIENT_SCORE_WEIGHT * angle;
            if (!Double.isFinite(score) || best != null && score >= best.score) continue;
            Vec3d normal = a.toMatrix3().up().add(b.toMatrix3().up());
            var basis = new Basis3d().orthogonalized(delta, new Vector3d(normal.x, normal.y, normal.z));
            if (!basis.vertical.isFinite() || !TrackSegment.inSegmentRange(start, delta, basis.vertical,
                    basis.lateral, pos, up, inverted)) continue;
            best = new SampleContact(start, start.add(delta, new Vector3d()), basis.vertical, score);
        }
        return best;
    }
}
