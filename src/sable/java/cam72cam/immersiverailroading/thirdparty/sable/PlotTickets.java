package cam72cam.immersiverailroading.thirdparty.sable;

import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.function.Predicate;

/** Filter the in-memory view of UMC's chunks.raw, not the save file itself. */
public final class PlotTickets {
    private PlotTickets() {}

    public static List<String> terrainOnly(List<String> lines, Predicate<ChunkPos> isPlot) {
        return lines.stream().filter(line -> {
            long key;
            try {
                key = Long.parseLong(line.trim());
            } catch (NumberFormatException ignored) {
                return true; // Preserve UMC's existing per-line error reporting.
            }
            return !isPlot.test(new ChunkPos(key));
        }).toList();
    }
}
