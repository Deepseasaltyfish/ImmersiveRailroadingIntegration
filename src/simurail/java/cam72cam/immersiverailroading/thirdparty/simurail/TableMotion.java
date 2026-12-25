package cam72cam.immersiverailroading.thirdparty.simurail;

import cam72cam.immersiverailroading.track.VecYPR;
import cam72cam.mod.math.Vec3d;
import org.joml.Vector3d;

import java.util.List;

/** Previous IR samples for one Sable tick. Interpolate only the chord under the axle, in world space. */
record TableMotion(List<VecYPR> points, Vec3d offset, double fraction) {
    SampleContact.Chord blend(SampleContact.Chord target, int index, int size) {
        double scale = (double) (points.size() - 1) / (size - 1);
        var start = base(index * scale).lerp(target.start(), fraction);
        var end = base((index + 1) * scale).lerp(target.end(), fraction);
        // Interpolate vectors rather than yaw angles: a turntable can cross 0/360 in either direction.
        int i = Math.min(points.size() - 2, (int) ((index + 0.5) * scale));
        Vec3d up = points.get(i).toMatrix3().up().add(points.get(i + 1).toMatrix3().up());
        var normal = new Vector3d(up.x, up.y, up.z).normalize().lerp(target.basis().vertical, fraction);
        return SampleContact.chord(start, end, normal);
    }

    private Vector3d base(double sample) {
        int i = Math.min((int) sample, points.size() - 1);
        VecYPR point = points.get(i);
        var result = SampleContact.base(point, offset, point.toMatrix3().up());
        if (sample > i && i + 1 < points.size()) {
            VecYPR next = points.get(i + 1);
            result.lerp(SampleContact.base(next, offset, next.toMatrix3().up()), sample - i);
        }
        return result;
    }
}
