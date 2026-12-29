package fenix.chestpack;

import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Full backpacks hold items, so storing them in one another would give endless room. They never go into a container,
 * like shulker boxes in vanilla, and each player carries one at most. Larger bundles with items stay out of shulker boxes. Those stored before this rule can still be taken out.
 */
final class CarryLimit implements Listener {
    static final int MAX_CARRIED = 1;
    static final String LIMIT_MESSAGE = "Você já carrega uma mochila cheia. Só dá para levar uma.";
    static final String BUNDLE_MESSAGE = "Trouxa maior com itens não entra em shulker. Vazia pode ir.";
    private static final String STORAGE_MESSAGE = "Mochila cheia não pode ser guardada: coloque o baú no chão.";

    private final ChestpackItems items;

    CarryLimit(ChestpackItems items) {
        this.items = items;
    }

    private boolean isAtLimit(Player player) {
        return items.countFull(player) >= MAX_CARRIED;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack current = event.getCurrentItem();
        ItemStack stored = storedBy(event, player.getInventory());
        if (isBundling(event.getCursor(), current) || items.isFull(stored)) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, STORAGE_MESSAGE);
        } else if (isShulkerBox(event.getView().getTopInventory()) && TierBundles.isLargerWithItems(stored)) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, BUNDLE_MESSAGE);
        } else if (isInStorage(event) && items.isFull(current) && !isDropping(event.getAction()) && isAtLimit(player)) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, LIMIT_MESSAGE);
        }
    }

    /** What this click would put into the open container. */
    private static ItemStack storedBy(InventoryClickEvent event, PlayerInventory own) {
        if (!isStorage(event.getView().getTopInventory())) {
            return null;
        }
        if (!isInStorage(event)) {
            return event.isShiftClick() ? event.getCurrentItem() : null;
        }
        return switch (event.getClick()) {
            case NUMBER_KEY -> own.getItem(event.getHotbarButton());
            case SWAP_OFFHAND -> own.getItemInOffHand();
            default -> event.getCursor();
        };
    }

    private static boolean isInStorage(InventoryClickEvent event) {
        Inventory clicked = event.getClickedInventory();
        return clicked != null && clicked == event.getView().getTopInventory() && isStorage(clicked);
    }

    /** With no container open, the top inventory is the player's own 2x2 crafting grid. */
    private static boolean isStorage(Inventory top) {
        return top.getType() != InventoryType.CRAFTING && top.getType() != InventoryType.CREATIVE;
    }

    static boolean isShulkerBox(Inventory inventory) {
        return inventory.getType() == InventoryType.SHULKER_BOX || inventory.getHolder(false) instanceof ShulkerBox;
    }

    private boolean isBundling(ItemStack cursor, ItemStack current) {
        return items.isFull(cursor) && TierBundles.isBundle(current) || TierBundles.isBundle(cursor) && items.isFull(current);
    }

    private static boolean isDropping(InventoryAction action) {
        return action == InventoryAction.DROP_ALL_SLOT || action == InventoryAction.DROP_ONE_SLOT;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(event.getWhoClicked() instanceof Player player) || !isStorage(top)
            || event.getRawSlots().stream().noneMatch(slot -> slot < top.getSize())) {
            return;
        }
        if (items.isFull(event.getOldCursor())) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, STORAGE_MESSAGE);
        } else if (isShulkerBox(top) && TierBundles.isLargerWithItems(event.getOldCursor())) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, BUNDLE_MESSAGE);
        }
    }

    /** Hoppers, hopper minecarts and droppers. */
    @EventHandler(ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        if (items.isFull(event.getItem())
            || TierBundles.isLargerWithItems(event.getItem()) && isShulkerBox(event.getDestination())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (items.isFull(event.getItem().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && items.isFull(event.getItem().getItemStack()) && isAtLimit(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        ArmorStand stand = event.getRightClicked();
        if (items.isFull(stand.getEquipment().getItem(event.getSlot())) && !items.isFull(event.getPlayerItem())
            && isAtLimit(event.getPlayer())) {
            event.setCancelled(true);
            ChestpackListener.refuse(event.getPlayer(), LIMIT_MESSAGE);
        }
    }
}
