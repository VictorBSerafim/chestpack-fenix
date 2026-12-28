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

/** Full backpacks and larger chests are still chest items: vanilla uses that consume a chest would waste them. */
final class ContentGuard implements Listener {
    private final ChestpackItems items;

    ContentGuard(ChestpackItems items) {
        this.items = items;
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        if (!TierRecipes.isOurs(event.getRecipe()) && containsProtected(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler
    public void onCrafter(CrafterCraftEvent event) {
        if (!TierRecipes.isOurs(event.getRecipe()) && event.getBlock().getState(false) instanceof Container crafter
            && containsProtected(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBurn(FurnaceBurnEvent event) {
        if (items.mustStayWhole(event.getFuel())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDispense(BlockDispenseEvent event) {
        if (items.mustStayWhole(event.getItem()) && event.getBlock().getState(false) instanceof Dispenser) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityUse(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof ChestedHorse
            && items.mustStayWhole(event.getPlayer().getInventory().getItem(event.getHand()))) {
            event.setCancelled(true);
        }
    }

    private boolean containsProtected(ItemStack[] stacks) {
        for (ItemStack stack : stacks) {
            if (items.mustStayWhole(stack)) {
                return true;
            }
        }
        return false;
    }
}
