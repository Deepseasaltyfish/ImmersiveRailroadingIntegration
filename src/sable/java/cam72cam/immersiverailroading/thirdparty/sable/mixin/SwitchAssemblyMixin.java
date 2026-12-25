package cam72cam.immersiverailroading.thirdparty.sable.mixin;

import cam72cam.immersiverailroading.IRBlocks;
import cam72cam.immersiverailroading.thirdparty.sable.SwitchRelocation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
abstract class SwitchAssemblyMixin {
    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/BlockEntity;saveWithFullMetadata(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;"))
    private static CompoundTag ir$moveSwitch(BlockEntity tile, HolderLookup.Provider lookup, Operation<CompoundTag> original,
                                            @Local(argsOnly = true) AssemblyTransform transform) {
        CompoundTag saved = original.call(tile, lookup);
        if (tile.getBlockState().getBlock() == IRBlocks.BLOCK_RAIL.internal) {
            SwitchRelocation.moveBranches(saved, transform::apply);
        }
        return saved;
    }
}
