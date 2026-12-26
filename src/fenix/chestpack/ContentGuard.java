package fenix.chestpack;

import org.bukkit.block.Container;
import org.bukkit.block.Dispenser;
import org.bukkit.entity.ChestedHorse;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;

/** A full backpack is still a chest item: vanilla uses that consume a chest would destroy everything inside it. */
final class ContentGuard implements Listener {
    private final ChestpackItems items;

    ContentGuard(ChestpackItems items) {
        this.items = items;
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        if (containsFull(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler
    public void onCrafter(CrafterCraftEvent event) {
        if (event.getBlock().getState(false) instanceof Container crafter && containsFull(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBurn(FurnaceBurnEvent event) {
        if (items.isFull(event.getFuel())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDispense(BlockDispenseEvent event) {
        if (items.isFull(event.getItem()) && event.getBlock().getState(false) instanceof Dispenser) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityUse(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof ChestedHorse
            && items.isFull(event.getPlayer().getInventory().getItem(event.getHand()))) {
            event.setCancelled(true);
        }
    }

    private boolean containsFull(ItemStack[] stacks) {
        for (ItemStack stack : stacks) {
            if (items.isFull(stack)) {
                return true;
            }
        }
        return false;
    }
}
