package fenix.chestpack;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import org.bukkit.Location;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.inventory.InventoryHolder;

/**
 * What one player sees in a larger ender chest: the 27 slots vanilla shares between all ender chests, then the player's
 * extra ones. A chest shows as many as its tier allows, and the others stay saved.
 */
final class EnderStorage extends SplitStorage {
    private final ServerPlayer player;
    private final PlayerEnderChestContainer shared;

    EnderStorage(ServerPlayer player, ChestTier tier) {
        super(player.getEnderChestInventory(), 0, ExtraItems.VANILLA_SLOTS, tier.slots(), dataOf(player), player.registryAccess());
        this.player = player;
        shared = player.getEnderChestInventory();
    }

    private static CraftPersistentDataContainer dataOf(ServerPlayer player) {
        return player.getBukkitEntity().getPersistentDataContainer();
    }

    @Override
    CraftPersistentDataContainer data() {
        return dataOf(player);
    }

    @Override
    public boolean stillValid(Player viewer) {
        return shared.stillValid(viewer);
    }

    @Override
    public void startOpen(Player viewer) {
        shared.startOpen(viewer);
    }

    @Override
    public void stopOpen(Player viewer) {
        save();
        shared.stopOpen(viewer);
    }

    @Override
    public InventoryHolder getOwner() {
        return player.getBukkitEntity();
    }

    @Override
    public Location getLocation() {
        return shared.getLocation();
    }
}
