package cam72cam.immersiverailroading.thirdparty.sable;

import cam72cam.mod.math.Vec3i;
import cam72cam.mod.serialization.TagCompound;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.function.UnaryOperator;

/** Rewrite only the copied TileRail payload, before UMC deserializes it and IR builds the destination graph. */
public final class SwitchRelocation {
    private SwitchRelocation() {}

    public static void moveBranches(CompoundTag saved, UnaryOperator<BlockPos> transform) {
        var data = saved.contains("instanceData", Tag.TAG_COMPOUND) ? saved.getCompound("instanceData") : saved;
        if (!data.contains("subInfoPos", Tag.TAG_COMPOUND)) return;
        var list = data.getCompound("subInfoPos");
        int count = list.getInt("amount");
        if (count <= 0 || count >= list.size()) return;
        var moved = new TagCompound(list.copy());
        for (int i = 0; i < count; i++) {
            String key = Integer.toString(i);
            if (!list.contains(key, Tag.TAG_LONG)) {
                if (!list.contains(key, Tag.TAG_COMPOUND)) return;
                var point = list.getCompound(key);
                if (!point.contains("X", Tag.TAG_INT) || !point.contains("Y", Tag.TAG_INT)
                        || !point.contains("Z", Tag.TAG_INT)) return;
            }
            Vec3i old = moved.getVec3i(key);
            BlockPos pos = transform.apply(new BlockPos(old.x, old.y, old.z));
            moved.setVec3i(key, new Vec3i(pos.getX(), pos.getY(), pos.getZ()));
        }
        data.put("subInfoPos", moved.internal);
    }
}
