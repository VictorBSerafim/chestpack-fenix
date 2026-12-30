package fenix.chestpack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundHorseScreenOpenPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.inventory.CraftInventoryAbstractHorse;
import org.bukkit.craftbukkit.inventory.CraftInventoryHorse;
import org.bukkit.craftbukkit.inventory.CraftInventoryLlama;
import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Llama;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;

/**
 * The game's own screen of an animal, with the saddle, but with as many chest slots as we want: none when the chest has
 * its own window, and those of a donkey for the normal chest of a horse or camel. Clients draw the number they are told.
 */
final class AnimalScreen extends HorseInventoryMenu {
    private static final double REACH = 4;

    private final AbstractHorse animal;
    private final Slots slots;
    private final InventoryView view;

    private AnimalScreen(int syncId, Inventory playerInventory, Slots slots, AbstractHorse animal) {
        super(syncId, playerInventory, slots, animal, slots.columns());
        this.animal = animal;
        this.slots = slots;
        view = new CraftInventoryView<>(playerInventory.player.getBukkitEntity(), createBukkitInventory(slots, animal), this);
    }

    private static CraftInventoryAbstractHorse createBukkitInventory(Slots slots, AbstractHorse animal) {
        return switch (animal.getBukkitEntity()) {
            case Horse horse -> new CraftInventoryHorse(slots, animal.getBodyArmorAccess());
            case Llama llama -> new CraftInventoryLlama(slots, animal.getBodyArmorAccess());
            default -> new CraftInventoryAbstractHorse(slots, animal.getBodyArmorAccess());
        };
    }

    /** The same steps as vanilla. The chest is null when its slots stay out. */
    static void open(ServerPlayer player, AbstractHorse animal, AnimalStorage chest) {
        if (!animal.isTamed() || animal.isVehicle() && !animal.hasPassenger(player)) {
            return;
        }
        Slots slots = new Slots(animal, chest);
        AbstractContainerMenu menu = new AnimalScreen(player.nextContainerCounter(), player.getInventory(), slots, animal);
        menu.setTitle(animal.getDisplayName());
        menu = CraftEventFactory.callInventoryOpenEvent(player, menu);
        if (menu == null) {
            return;
        }
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer(InventoryCloseEvent.Reason.OPEN_NEW);
        }
        player.connection.send(new ClientboundHorseScreenOpenPacket(menu.containerId, slots.columns(), animal.getId()));
        player.containerMenu = menu;
        player.initMenu(menu);
    }

    @Override
    public InventoryView getBukkitView() {
        return view;
    }

    @Override
    public boolean stillValid(Player viewer) {
        return animal.isAlive() && slots.stillValid(viewer) && viewer.canInteractWithEntity(animal, REACH);
    }

    /** The saddle, then the chest. */
    private record Slots(AbstractHorse animal, AnimalStorage chest) implements Container {
        private static final int CHEST_START = 1;

        int columns() {
            return chest == null ? 0 : AnimalChest.NORMAL_COLUMNS;
        }

        private static boolean isChest(int slot) {
            return slot >= CHEST_START;
        }

        @Override
        public int getContainerSize() {
            return CHEST_START + (chest == null ? 0 : chest.getContainerSize());
        }

        @Override
        public boolean isEmpty() {
            return getContents().stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return isChest(slot) ? chest.getItem(slot - CHEST_START) : animal.inventory.getItem(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return isChest(slot) ? chest.removeItem(slot - CHEST_START, amount) : animal.inventory.removeItem(slot, amount);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return isChest(slot) ? chest.removeItemNoUpdate(slot - CHEST_START) : animal.inventory.removeItemNoUpdate(slot);
        }

        @Override
        public void setItem(int slot, ItemStack item) {
            if (isChest(slot)) {
                chest.setItem(slot - CHEST_START, item);
            } else {
                animal.inventory.setItem(slot, item);
            }
        }

        @Override
        public void setChanged() {
            if (chest == null) {
                animal.inventory.setChanged();
            } else {
                chest.setChanged();
            }
        }

        @Override
        public void clearContent() {
            for (int slot = 0; slot < getContainerSize(); slot++) {
                setItem(slot, ItemStack.EMPTY);
            }
        }

        @Override
        public boolean stillValid(Player viewer) {
            return chest == null || chest.stillValid(viewer);
        }

        @Override
        public List<ItemStack> getContents() {
            List<ItemStack> contents = new ArrayList<>();
            for (int slot = 0; slot < getContainerSize(); slot++) {
                contents.add(getItem(slot));
            }
            return contents;
        }

        private Container shared() {
            return chest == null ? animal.inventory : chest;
        }

        @Override
        public int getMaxStackSize() {
            return shared().getMaxStackSize();
        }

        @Override
        public void setMaxStackSize(int size) {
            shared().setMaxStackSize(size);
        }

        @Override
        public void onOpen(CraftHumanEntity viewer) {
            shared().onOpen(viewer);
        }

        @Override
        public void onClose(CraftHumanEntity viewer) {
            shared().onClose(viewer);
        }

        @Override
        public List<HumanEntity> getViewers() {
            return shared().getViewers();
        }

        @Override
        public InventoryHolder getOwner() {
            return (InventoryHolder) animal.getBukkitEntity();
        }

        @Override
        public Location getLocation() {
            return animal.getBukkitEntity().getLocation();
        }
    }
}
