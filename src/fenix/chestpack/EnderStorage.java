package fenix.chestpack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.InventoryHolder;

/**
 * What one player sees in a larger ender chest: the 27 slots vanilla shares between all ender chests, then the player's
 * extra ones. A chest shows as many as its tier allows, and the others stay saved.
 *
 * <p>The extra slots are written to the player's data on every change, so they are always saved together with the
 * inventory the items came from.
 */
final class EnderStorage implements Container {
    private static final int EXTRA_SLOTS = ChestTier.DIAMOND.slots() - ExtraItems.VANILLA_SLOTS;

    private final ServerPlayer player;
    private final PlayerEnderChestContainer shared;
    private final ChestTier tier;
    /** Numbered like the slots of the menu, so the first 27 are never used. */
    private final NonNullList<ItemStack> extra = NonNullList.withSize(ExtraItems.VANILLA_SLOTS + EXTRA_SLOTS, ItemStack.EMPTY);
    private final List<HumanEntity> viewers = new ArrayList<>();
    private int maxStackSize = MAX_STACK;

    EnderStorage(ServerPlayer player, ChestTier tier) {
        this.player = player;
        this.tier = tier;
        shared = player.getEnderChestInventory();
        ExtraItems.load(playerData(), extra, player.registryAccess());
    }

    private CraftPersistentDataContainer playerData() {
        return player.getBukkitEntity().getPersistentDataContainer();
    }

    private static boolean isShared(int slot) {
        return slot < ExtraItems.VANILLA_SLOTS;
    }

    @Override
    public int getContainerSize() {
        return tier.slots();
    }

    @Override
    public boolean isEmpty() {
        return getContents().stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return isShared(slot) ? shared.getItem(slot) : extra.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (isShared(slot)) {
            return shared.removeItem(slot, amount);
        }
        ItemStack removed = ContainerHelper.removeItem(extra, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (isShared(slot)) {
            return shared.removeItemNoUpdate(slot);
        }
        ItemStack removed = ContainerHelper.takeItem(extra, slot);
        save();
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack item) {
        if (isShared(slot)) {
            shared.setItem(slot, item);
        } else {
            extra.set(slot, item);
            item.limitSize(getMaxStackSize(item));
            setChanged();
        }
    }

    @Override
    public void setChanged() {
        shared.setChanged();
        save();
    }

    private void save() {
        ExtraItems.save(playerData(), extra, player.registryAccess());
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
    public void clearContent() {
        for (int slot = 0; slot < getContainerSize(); slot++) {
            setItem(slot, ItemStack.EMPTY);
        }
    }

    @Override
    public int getMaxStackSize() {
        return maxStackSize;
    }

    @Override
    public void setMaxStackSize(int size) {
        maxStackSize = size;
    }

    @Override
    public List<ItemStack> getContents() {
        List<ItemStack> contents = new ArrayList<>(getContainerSize());
        for (int slot = 0; slot < getContainerSize(); slot++) {
            contents.add(getItem(slot));
        }
        return contents;
    }

    @Override
    public void onOpen(CraftHumanEntity viewer) {
        viewers.add(viewer);
    }

    @Override
    public void onClose(CraftHumanEntity viewer) {
        viewers.remove(viewer);
    }

    @Override
    public List<HumanEntity> getViewers() {
        return viewers;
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
