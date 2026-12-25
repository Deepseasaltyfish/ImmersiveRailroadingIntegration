package cam72cam.immersiverailroading.thirdparty.simurail;

import com.crystaelix.simurail.api.math.Frame3d;
import com.crystaelix.simurail.content.track.TrackSegment;
import net.minecraft.core.BlockPos;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Short per-axle observation window, independent of the physics step frequency. Never drives the solver. */
public final class AxleMonitor {
    private static final Logger LOG = LoggerFactory.getLogger("IR-SimuRail");
    private final Vector3d direction = new Vector3d();
    private double peak, age, cooldown;
    private int sample = -1;

    boolean slowing(double speed, double dt) {
        age += dt;
        double magnitude = Math.abs(speed);
        if (magnitude >= peak || age > 0.25) {
            peak = magnitude;
            age = 0;
        }
        return peak >= 0.5 && magnitude < peak * 0.4;
    }

    public void observe(TrackSegment segment, Frame3d axle, Frame3d local, Frame3d track, double speed, double dt,
                        Vector3d brakeImpulse, BlockPos bogey, boolean front) {
        cooldown -= dt;
        if (!SimurailCompat.isIR(segment)) {
            if (sample >= 0 && cooldown <= 0) {
                LOG.info("[IR-SimuRail] lost bogey={} front={} pos={} lastSample={} peak={}",
                        bogey, front, axle.position, sample, peak);
                cooldown = 1;
            }
            sample = -1;
            peak = age = 0;
            return;
        }
        double cosine = sample < 0 ? 1 : direction.dot(track.direction);
        boolean drop = slowing(speed, dt);
        var location = (SimurailCompat.SampleLocation) segment.edgeStart();
        int index = location.cursor.index();
        if (sample < 0 && location.platform != null && cooldown <= 0) {
            LOG.info("[IR-SimuRail] platform={} bogey={} front={} world={} local={} sample={}",
                    location.platform.getUniqueId(), bogey, front, axle.position, local.position, index);
        }
        if ((drop || cosine < 0.985) && cooldown <= 0) {
            LOG.info("[IR-SimuRail] {} bogey={} front={} pos={} sample={}->{} peak={} speed={} tangentCos={} "
                            + "vertical={} lateral={} priorBrakeImpulse={}",
                    drop ? "slowdown" : "turn", bogey, front, axle.position, sample, index, peak, speed, cosine,
                    segment.verticalDistance(local.position), segment.lateralDistance(local.position), brakeImpulse.length());
            cooldown = 1;
        }
        direction.set(track.direction);
        sample = index;
    }
}
