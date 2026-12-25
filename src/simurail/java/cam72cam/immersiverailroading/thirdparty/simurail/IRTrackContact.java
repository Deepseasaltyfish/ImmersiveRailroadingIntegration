package cam72cam.immersiverailroading.thirdparty.simurail;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;

/** Implemented by the optional axle mixin. No registry of vehicles or persistent state. */
public interface IRTrackContact {
    boolean ir$onRail(ServerSubLevel platform);
}
