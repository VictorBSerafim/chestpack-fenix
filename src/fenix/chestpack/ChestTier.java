package fenix.chestpack;

import java.util.Optional;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import org.bukkit.Material;

/** Sizes of the larger storages, from smallest to largest. The ids are saved in the world and used by the resource pack. */
enum ChestTier {
    IRON("iron", 4, "ferro", Material.IRON_INGOT, "lingotes de ferro"),
    GOLD("gold", 5, "ouro", Material.GOLD_INGOT, "lingotes de ouro"),
    DIAMOND("diamond", 6, "diamante", Material.DIAMOND, "diamantes");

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

    /** A normal bundle holds one. */
    int bundlePacks() {
        return ordinal() + 2;
    }

    AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Container container) {
        MenuType<ChestMenu> type = switch (this) {
            case IRON -> MenuType.GENERIC_9x4;
            case GOLD -> MenuType.GENERIC_9x5;
            case DIAMOND -> MenuType.GENERIC_9x6;
        };
        return new ChestMenu(type, syncId, playerInventory, container, rows);
    }

    static Optional<ChestTier> byId(String id) {
        for (ChestTier tier : values()) {
            if (tier.id.equals(id)) {
                return Optional.of(tier);
            }
        }
        return Optional.empty();
    }

    /** The tier that follows the given one, where null stands for a normal block. */
    static Optional<ChestTier> after(ChestTier tier) {
        int next = tier == null ? 0 : tier.ordinal() + 1;
        return next < values().length ? Optional.of(values()[next]) : Optional.empty();
    }
}
