package fenix.chestpack;

import java.util.Optional;
import org.bukkit.Material;

/** Larger chests, from smallest to largest. The ids are saved in the world and used by the resource pack. */
enum ChestTier {
    IRON("iron", 4, "Baú de ferro", Material.IRON_INGOT, "lingotes de ferro"),
    GOLD("gold", 5, "Baú de ouro", Material.GOLD_INGOT, "lingotes de ouro"),
    DIAMOND("diamond", 6, "Baú de diamante", Material.DIAMOND, "diamantes");

    static final int UPGRADE_COST = 8;
    private static final int SLOTS_PER_ROW = 9;

    final String id;
    final int rows;
    final String displayName;
    final Material material;
    final String materialName;

    ChestTier(String id, int rows, String displayName, Material material, String materialName) {
        this.id = id;
        this.rows = rows;
        this.displayName = displayName;
        this.material = material;
        this.materialName = materialName;
    }

    int slots() {
        return rows * SLOTS_PER_ROW;
    }

    static Optional<ChestTier> byId(String id) {
        for (ChestTier tier : values()) {
            if (tier.id.equals(id)) {
                return Optional.of(tier);
            }
        }
        return Optional.empty();
    }

    /** The tier that follows the given one, where null stands for a normal chest. */
    static Optional<ChestTier> after(ChestTier tier) {
        int next = tier == null ? 0 : tier.ordinal() + 1;
        return next < values().length ? Optional.of(values()[next]) : Optional.empty();
    }
}
