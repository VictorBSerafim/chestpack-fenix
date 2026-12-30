package fenix.chestpack;

import org.bukkit.entity.ChestBoat;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Larger chests on boats. */
final class VehicleListener implements Listener {
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onUse(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof ChestBoat boat)) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItem(event.getHand());
        BoatChest larger = TierBoats.of(boat);
        if (BoatChest.isLarger(larger) && event.getHand() == EquipmentSlot.OFF_HAND) {
            // Clients see a boat without a chest, where sneaking does nothing, so they also try the other hand.
            event.setCancelled(true);
        } else if (larger != null && Upgrade.isPaying(player, held, larger.tier())) {
            event.setCancelled(true);
            ChestTier next = ChestTier.after(larger.tier()).orElseThrow();
            if (Upgrade.pay(player, held, next)) {
                larger.upgrade(next);
                Upgrade.announce(player, boat.getLocation(), StorageKind.CHEST, next);
            }
        }
    }

    /** For the same reason they also use what they hold, such as food or another boat. */
    @EventHandler(priority = EventPriority.LOW)
    public void onUseItem(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_AIR
            && event.getPlayer().getOpenInventory().getTopInventory().getHolder(false) instanceof ChestBoat) {
            event.setCancelled(true);
        }
    }
}
