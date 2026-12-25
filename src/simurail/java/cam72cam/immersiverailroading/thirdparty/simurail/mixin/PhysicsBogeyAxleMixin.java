package cam72cam.immersiverailroading.thirdparty.simurail.mixin;

import cam72cam.immersiverailroading.thirdparty.simurail.AxleMonitor;
import cam72cam.immersiverailroading.thirdparty.simurail.SimurailCompat;
import cam72cam.immersiverailroading.thirdparty.simurail.IRTrackContact;
import com.crystaelix.simurail.api.math.Frame3d;
import com.crystaelix.simurail.config.SimurailConfig;
import com.crystaelix.simurail.content.bogey.PhysicsBogeyBlockEntity;
import com.crystaelix.simurail.content.track.TrackSegment;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.crystaelix.simurail.content.bogey.PhysicsBogeyAxle", remap = false)
abstract class PhysicsBogeyAxleMixin implements IRTrackContact {
    @Shadow protected TrackSegment trackSegment;
    @Shadow protected double trackRecheckTime;
    @Shadow protected ServerSubLevel trackSubLevel;
    @Shadow @Final protected Frame3d trackAxleFrame;
    @Shadow @Final protected Frame3d globalAxleFrame;
    @Shadow @Final protected PhysicsBogeyBlockEntity bogey;

    @Shadow @Final protected Frame3d trackFrame;
    @Shadow @Final protected Vector3d queuedBrakeForce;
    @Shadow @Final protected boolean logicalFront;
    @Shadow protected double speed;
    @Unique private AxleMonitor ir$monitor;

    @Inject(method = "updateTrack", at = @At("RETURN"))
    private void ir$observe(ServerSubLevel vehicle, double dt, CallbackInfo ci) {
        if (ir$monitor == null) {
            if (!SimurailCompat.isIR(trackSegment)) return;
            ir$monitor = new AxleMonitor();
        }
        ir$monitor.observe(trackSegment, globalAxleFrame, trackAxleFrame, trackFrame, speed, dt, queuedBrakeForce, bogey.getBlockPos(), logicalFront);
    }

    @Override
    public boolean ir$onRail(ServerSubLevel platform) {
        return SimurailCompat.onRail(trackSegment, platform);
    }

    // SimuRail's first null checks. Keep the native reset and y_fixed/z_fixed save paths intact.
    @ModifyExpressionValue(method = {"write()Lnet/minecraft/nbt/CompoundTag;", "updateGraph(Z)V"}, require = 2,
            at = @At(value = "FIELD", ordinal = 0,
                    target = "Lcom/crystaelix/simurail/content/bogey/PhysicsBogeyAxle;trackSegment:Lcom/crystaelix/simurail/content/track/TrackSegment;"))
    private TrackSegment ir$transientContact(TrackSegment segment) {
        return SimurailCompat.isIR(segment) ? null : segment;
    }

    @WrapOperation(method = "updateTrack", at = @At(value = "INVOKE",
            target = "Lcom/crystaelix/simurail/content/track/TrackSegment;inSegmentRange(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;Z)Z"))
    private boolean ir$follow(TrackSegment current, Vector3dc pos, Vector3dc up, boolean inverted,
            Operation<Boolean> original, @Local(argsOnly = true) ServerSubLevel vehicle) {
        if (!SimurailCompat.isIR(current)) return original.call(current, pos, up, inverted);
        trackSegment = SimurailCompat.follow(current, vehicle, trackSubLevel, trackAxleFrame, inverted, bogey.getOptions().type);
        // Consume this step even on loss: let native joint removal run before a fresh acquisition.
        if (trackSegment == null) {
            trackRecheckTime = Math.max(1e-6, SimurailConfig.server().physics.axleTrackCheckTime.get());
            bogey.setChanged();
        } else if (trackRecheckTime <= 0) {
            trackRecheckTime = Math.max(1e-6, SimurailConfig.server().physics.axleTrackRecheckTime.get());
        }
        return true;
    }
}
