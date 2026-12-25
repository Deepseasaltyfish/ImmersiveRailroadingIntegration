package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.thirdparty.sable.PlotTickets;
import cam72cam.mod.math.Vec3i;
import cam72cam.mod.world.ChunkManager;
import cam72cam.mod.world.World;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = ChunkManager.class, remap = false)
abstract class PlotTicketMixin {
    // PlotChunkHolders are managed by Sable. Never remember a vanilla ticket anchor there,
    // even when the plot is temporarily unloaded or the anchor is just outside its track.
    @Inject(method = "flagEntityPos", at = @At("HEAD"), cancellable = true)
    private static void ir$skipPlotTicket(World world, Vec3i pos, CallbackInfo ci) {
        var plots = SubLevelContainer.getContainer(world.internal);
        if (plots != null && plots.inBounds(pos.internal())) ci.cancel();
    }

    // Existing saves restore anchors using NeoForge's five-argument addRegionTicket overload,
    // before the first tick. Filter before UMC populates REMEMBERED and PENDING_LOADS as well.
    @ModifyExpressionValue(method = "lambda$setup$3(Lnet/minecraft/world/level/Level;)V", at = @At(value = "INVOKE",
            target = "Ljava/nio/file/Files;readAllLines(Ljava/nio/file/Path;)Ljava/util/List;"))
    private static List<String> ir$restoreTerrainOnly(List<String> lines, Level level) {
        var plots = SubLevelContainer.getContainer(level);
        return plots == null ? lines : PlotTickets.terrainOnly(lines, plots::inBounds);
    }
}
