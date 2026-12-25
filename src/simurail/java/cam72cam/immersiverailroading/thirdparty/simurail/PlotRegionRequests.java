package cam72cam.immersiverailroading.thirdparty.simurail;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;

/** Implemented on WorldData by the optional mixin. A request lasts until the next region refresh. */
public interface PlotRegionRequests {
    void ir$requestPlot(ServerSubLevel platform);
}
