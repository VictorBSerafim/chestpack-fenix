package fenix.chestpack;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A chest block entity that really has 36 to 54 slots, so hoppers, comparators and block breaking work as in vanilla.
 *
 * <p>On disk it stays a vanilla chest: vanilla would discard slots past 27, so those are saved with the chest's
 * persistent plugin data. Every copy of the chest, including the one inside a full backpack, carries them along.
 */
final class TierChestEntity extends ChestBlockEntity {
    static final String TIER_KEY = "chestpackfenix:tier";
    static final String EXTRA_ITEMS_KEY = "chestpackfenix:extra_items";
    private static final int VANILLA_SLOTS = 27;
    private static final String ITEMS = "Items";

    final ChestTier tier;
    ChestModel model;
    boolean open;

    TierChestEntity(BlockPos pos, BlockState state, ChestTier tier) {
        super(pos, state);
        this.tier = tier;
        setItems(NonNullList.withSize(tier.slots(), ItemStack.EMPTY));
    }

    @Override
    public int getContainerSize() {
        return tier.slots();
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal(tier.displayName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (persistentDataContainer.getTag(EXTRA_ITEMS_KEY) instanceof ListTag extraItems) {
            CompoundTag extra = new CompoundTag();
            extra.put(ITEMS, extraItems);
            ContainerHelper.loadAllItems(extra, getItems(), registries);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag vanillaItems = new ListTag();
        ListTag extraItems = new ListTag();
        for (Tag item : tag.getList(ITEMS, Tag.TAG_COMPOUND)) {
            int slot = ((CompoundTag) item).getByte("Slot") & 255;
            (slot < VANILLA_SLOTS ? vanillaItems : extraItems).add(item);
        }
        tag.put(ITEMS, vanillaItems);
        // Vanilla writes the persistent data right after this method returns.
        persistentDataContainer.put(EXTRA_ITEMS_KEY, extraItems);
    }

    @Override
    protected AbstractContainerMenu createMenu(int syncId, Inventory playerInventory) {
        MenuType<ChestMenu> type = switch (tier) {
            case IRON -> MenuType.GENERIC_9x4;
            case GOLD -> MenuType.GENERIC_9x5;
            case DIAMOND -> MenuType.GENERIC_9x6;
        };
        return new ChestMenu(type, syncId, playerInventory, this, tier.rows);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        removeModel();
    }

    void removeModel() {
        if (model != null) {
            model.remove();
            model = null;
        }
    }

    @Override
    protected void signalOpenCount(Level level, BlockPos pos, BlockState state, int oldCount, int newCount) {
        super.signalOpenCount(level, pos, state, oldCount, newCount);
        open = newCount > 0;
    }
}
