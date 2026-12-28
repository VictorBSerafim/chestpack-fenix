package fenix.chestpack;

import org.bukkit.Tag;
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
 * like shulker boxes in vanilla, and each player carries one at most. Those stored before this rule can still be taken out.
 */
final class CarryLimit implements Listener {
    static final int MAX_CARRIED = 1;
    static final String LIMIT_MESSAGE = "Você já carrega uma mochila cheia. Só dá para levar uma.";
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
        if (isBundling(event.getCursor(), current) || isStoring(event, player.getInventory())) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, STORAGE_MESSAGE);
        } else if (isInStorage(event) && items.isFull(current) && !isDropping(event.getAction()) && isAtLimit(player)) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, LIMIT_MESSAGE);
        }
    }

    private boolean isStoring(InventoryClickEvent event, PlayerInventory own) {
        if (!isStorage(event.getView().getTopInventory())) {
            return false;
        }
        if (!isInStorage(event)) {
            return event.isShiftClick() && items.isFull(event.getCurrentItem());
        }
        return switch (event.getClick()) {
            case NUMBER_KEY -> items.isFull(own.getItem(event.getHotbarButton()));
            case SWAP_OFFHAND -> items.isFull(own.getItemInOffHand());
            default -> items.isFull(event.getCursor());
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

    private boolean isBundling(ItemStack cursor, ItemStack current) {
        return items.isFull(cursor) && isBundle(current) || isBundle(cursor) && items.isFull(current);
    }

    private static boolean isBundle(ItemStack item) {
        return item != null && Tag.ITEMS_BUNDLES.isTagged(item.getType());
    }

    private static boolean isDropping(InventoryAction action) {
        return action == InventoryAction.DROP_ALL_SLOT || action == InventoryAction.DROP_ONE_SLOT;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (event.getWhoClicked() instanceof Player player && items.isFull(event.getOldCursor()) && isStorage(top)
            && event.getRawSlots().stream().anyMatch(slot -> slot < top.getSize())) {
            event.setCancelled(true);
            ChestpackListener.refuse(player, STORAGE_MESSAGE);
        }
    }

    /** Hoppers, hopper minecarts and droppers. */
    @EventHandler(ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        if (items.isFull(event.getItem())) {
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
