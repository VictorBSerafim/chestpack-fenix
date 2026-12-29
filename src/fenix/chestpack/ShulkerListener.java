package fenix.chestpack;

import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Tag;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.CauldronLevelChangeEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.block.Crafter;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.Recipe;
import org.bukkit.plugin.Plugin;

/** Larger shulker boxes keep their items as an item, so breaking, crafting and dyeing them must carry everything along. */
final class ShulkerListener implements Listener {
    private static final int CENTER = 4;

    private final Plugin plugin;
    private final ChestpackItems items;
    private final TierChests chests;

    ShulkerListener(Plugin plugin, ChestpackItems items, TierChests chests) {
        this.plugin = plugin;
        this.items = items;
        this.chests = chests;
    }

    /** First, so that plugins that move drops elsewhere already get the right item. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        event.getItems().forEach(this::restore);
    }

    /** Also covers explosions, pistons and everything else that has no drop event. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent event) {
        Item drop = event.getEntity();
        restore(drop);
        ItemStack item = drop.getItemStack();
        // Vanilla spills the contents of a destroyed container item, but knows only the first 27 slots.
        if (items.isFull(item) || isShulker(item) && items.tierOf(item).isPresent()) {
            drop.setInvulnerable(true);
        }
    }

    private void restore(Item drop) {
        ItemStack item = drop.getItemStack();
        if (isShulker(item)) {
            chests.brokenShulker(drop.getLocation(), item).ifPresent(shulker -> {
                shulker.markDropped();
                drop.setItemStack(items.createShulker(item.getType(), shulker.tier(), item.getItemMeta().customName(), shulker.items()));
            });
        }
    }

    private static boolean isShulker(ItemStack item) {
        return item != null && Tag.SHULKER_BOXES.isTagged(item.getType());
    }

    /** After {@link ContentGuard}. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent event) {
        ItemStack[] matrix = event.getInventory().getMatrix();
        ItemStack result = event.getInventory().getResult();
        Optional<ChestTier> made = tierMadeBy(event.getRecipe());
        if (made.isPresent()) {
            event.getInventory().setResult(matrix.length > CENTER ? upgrade(matrix[CENTER], made.get()).orElse(null) : null);
        } else if (isShulker(result)) {
            // Dyeing.
            for (ItemStack ingredient : matrix) {
                if (isShulker(ingredient) && !items.isFull(ingredient)) {
                    items.tierOf(ingredient).ifPresent(tier ->
                        event.getInventory().setResult(items.convertShulker(ingredient, result.getType(), tier)));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        tierMadeBy(event.getRecipe()).ifPresent(tier -> {
            Optional<ItemStack> result = event.getBlock().getState(false) instanceof Crafter crafter
                ? upgrade(crafter.getInventory().getItem(CENTER), tier) : Optional.empty();
            result.ifPresentOrElse(event::setResult, () -> event.setCancelled(true));
        });
    }

    private static Optional<ChestTier> tierMadeBy(Recipe recipe) {
        return recipe instanceof Keyed keyed ? TierRecipes.tierMadeBy(keyed.getKey(), StorageKind.SHULKER_BOX.id) : Optional.empty();
    }

    /** The recipe accepts any shulker box, because its contents make every one of them different. */
    private Optional<ItemStack> upgrade(ItemStack shulker, ChestTier tier) {
        boolean fits = isShulker(shulker) && !items.isFull(shulker) && !items.isFromAnotherPlugin(shulker)
            && ChestTier.after(items.tierOf(shulker).orElse(null)).equals(Optional.of(tier));
        return fits ? Optional.of(items.convertShulker(shulker, shulker.getType(), tier)) : Optional.empty();
    }

    /** Washing off the colour in a cauldron changes the item, but not the look stored in it. */
    @EventHandler(ignoreCancelled = true)
    public void onWash(CauldronLevelChangeEvent event) {
        if (event.getReason() != CauldronLevelChangeEvent.ChangeReason.SHULKER_WASH || !(event.getEntity() instanceof Player player)) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (items.isFull(inventory.getItemInMainHand()) || !isShulker(inventory.getItemInMainHand()) && items.isFull(inventory.getItemInOffHand())) {
            event.setCancelled(true);
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (EquipmentSlot hand : new EquipmentSlot[] {EquipmentSlot.HAND, EquipmentSlot.OFF_HAND}) {
                ItemStack held = inventory.getItem(hand);
                if (isShulker(held) && !items.isFull(held)) {
                    items.tierOf(held).ifPresent(tier -> inventory.setItem(hand, items.convertShulker(held, held.getType(), tier)));
                }
            }
        });
    }
}
