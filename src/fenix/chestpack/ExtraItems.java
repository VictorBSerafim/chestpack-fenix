package fenix.chestpack;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;

/**
 * Keeps the slots that vanilla does not know about. Vanilla would discard everything past 27, so those are saved with
 * the persistent plugin data of the block. Every copy of it, including the one in a full backpack, carries them along.
 */
final class ExtraItems {
    static final String KEY = "chestpackfenix:extra_items";
    static final int VANILLA_SLOTS = 27;
    private static final String ITEMS = "Items";

    private ExtraItems() {
    }

    static void load(CraftPersistentDataContainer data, NonNullList<ItemStack> items, HolderLookup.Provider registries) {
        load(data.getTag(KEY), items, registries);
    }

    /** The tag may be missing. */
    static void load(Tag saved, NonNullList<ItemStack> items, HolderLookup.Provider registries) {
        if (saved instanceof ListTag extraItems) {
            CompoundTag extra = new CompoundTag();
            extra.put(ITEMS, extraItems);
            ContainerHelper.loadAllItems(extra, items, registries);
        }
    }

    /** Takes the extra slots out of what vanilla has just written. It writes the persistent data right after this. */
    static void moveOut(CompoundTag tag, CraftPersistentDataContainer data) {
        ListTag vanillaItems = new ListTag();
        ListTag extraItems = new ListTag();
        for (Tag item : tag.getList(ITEMS, Tag.TAG_COMPOUND)) {
            int slot = ((CompoundTag) item).getByte("Slot") & 255;
            (slot < VANILLA_SLOTS ? vanillaItems : extraItems).add(item);
        }
        tag.put(ITEMS, vanillaItems);
        data.put(KEY, extraItems);
    }

    static void save(CraftPersistentDataContainer data, NonNullList<ItemStack> items, HolderLookup.Provider registries) {
        CompoundTag extra = new CompoundTag();
        ContainerHelper.saveAllItems(extra, items, registries);
        data.put(KEY, extra.getList(ITEMS, Tag.TAG_COMPOUND));
    }

    /** Saves only the slots vanilla does not know about, for items whose first 27 are stored the vanilla way. */
    static void saveBeyondVanilla(CraftPersistentDataContainer data, NonNullList<ItemStack> items, HolderLookup.Provider registries) {
        NonNullList<ItemStack> extra = NonNullList.withSize(items.size(), ItemStack.EMPTY);
        for (int slot = VANILLA_SLOTS; slot < items.size(); slot++) {
            extra.set(slot, items.get(slot));
        }
        save(data, extra, registries);
    }

    static boolean isPresent(CraftPersistentDataContainer data) {
        return data.getTag(KEY) instanceof ListTag extraItems && !extraItems.isEmpty();
    }
}
