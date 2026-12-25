package cam72cam.immersiverailroading.thirdparty.simurail.mixin;

import cam72cam.immersiverailroading.IRBlocks;
import cam72cam.immersiverailroading.thirdparty.simurail.PlotRegionRequests;
import cam72cam.immersiverailroading.track.graph.TrackRegionUtil;
import cam72cam.immersiverailroading.track.graph.WorldData;
import cam72cam.mod.math.Vec3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.Set;

/** Plots can be millions of blocks beyond IR's player radius. Let IR load and expire its own regions. */
@Mixin(value = WorldData.class, remap = false)
abstract class PlotRegionMixin implements PlotRegionRequests {
    @Unique private final Set<ServerSubLevel> ir$requestedPlots = new HashSet<>();

    @Override
    public void ir$requestPlot(ServerSubLevel platform) {
        ir$requestedPlots.add(platform);
    }

    @Inject(method = "computeRequiredRegions", at = @At("RETURN"))
    private void ir$includePlots(CallbackInfoReturnable<Set<Long>> cir) {
        // Once per IR refresh, not per axle/substep. A long rail's parent may be across a region border.
        for (var platform : ir$requestedPlots) {
            if (platform.isRemoved()) continue;
            for (var holder : platform.getPlot().getLoadedChunks()) {
                for (var tile : holder.getChunk().getBlockEntities().values()) {
                    if (tile.isRemoved() || tile.getBlockState().getBlock() != IRBlocks.BLOCK_RAIL.internal) continue;
                    var pos = tile.getBlockPos();
                    cir.getReturnValue().add(TrackRegionUtil.vecToRegion(new Vec3i(pos.getX(), pos.getY(), pos.getZ())));
                    break; // All parents in this chunk belong to the same IR region.
                }
            }
        }
        ir$requestedPlots.clear();
    }
}
