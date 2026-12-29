package fenix.chestpack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.entity.HumanEntity;

/**
 * A larger window over a vanilla inventory that can't grow: first the slots vanilla has, then extra ones.
 *
 * <p>The extra slots are written to the owner's data on every change, so they are always saved together with the
 * inventory the items came from.
 */
abstract class SplitStorage implements Container {
    private final Container vanilla;
    /** Where the item slots begin in the vanilla inventory. */
    private final int vanillaStart;
    private final int vanillaSlots;
    private final int size;
    private final HolderLookup.Provider registries;
    /** Numbered like the slots of the window, so the first ones are never used. */
    private final NonNullList<ItemStack> extra = NonNullList.withSize(ChestTier.DIAMOND.slots(), ItemStack.EMPTY);
    private final List<HumanEntity> viewers = new ArrayList<>();
    private int maxStackSize = MAX_STACK;

    SplitStorage(Container vanilla, int vanillaStart, int vanillaSlots, ChestTier tier,
                 CraftPersistentDataContainer data, HolderLookup.Provider registries) {
        this.vanilla = vanilla;
        this.vanillaStart = vanillaStart;
        this.vanillaSlots = vanillaSlots;
        this.registries = registries;
        size = tier.slots();
        ExtraItems.load(data, extra, registries);
    }

    abstract CraftPersistentDataContainer data();

    Container vanilla() {
        return vanilla;
    }

    private boolean isVanilla(int slot) {
        return slot < vanillaSlots;
    }

    @Override
    public int getContainerSize() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        return getContents().stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return isVanilla(slot) ? vanilla.getItem(vanillaStart + slot) : extra.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (isVanilla(slot)) {
            return vanilla.removeItem(vanillaStart + slot, amount);
        }
        ItemStack removed = ContainerHelper.removeItem(extra, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (isVanilla(slot)) {
            return vanilla.removeItemNoUpdate(vanillaStart + slot);
        }
        ItemStack removed = ContainerHelper.takeItem(extra, slot);
        save();
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack item) {
        if (isVanilla(slot)) {
            vanilla.setItem(vanillaStart + slot, item);
        } else {
            extra.set(slot, item);
            item.limitSize(getMaxStackSize(item));
            setChanged();
        }
    }

    @Override
    public void setChanged() {
        vanilla.setChanged();
        save();
    }

    final void save() {
        ExtraItems.save(data(), extra, registries);
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < size; slot++) {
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
        List<ItemStack> contents = new ArrayList<>(size);
        for (int slot = 0; slot < size; slot++) {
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
}
