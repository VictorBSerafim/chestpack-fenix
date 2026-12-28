package fenix.chestpack;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A chest block entity that really has 36 to 54 slots, so hoppers, comparators and block breaking work as in vanilla.
 * On disk it stays a vanilla chest, see {@link ExtraItems}.
 */
final class TierChestEntity extends ChestBlockEntity implements TierBlock {
    private final ChestTier tier;
    private TierModel model;
    private boolean open;

    TierChestEntity(BlockPos pos, BlockState state, ChestTier tier) {
        super(pos, state);
        this.tier = tier;
        setItems(NonNullList.withSize(tier.slots(), ItemStack.EMPTY));
    }

    @Override
    public ChestTier tier() {
        return tier;
    }

    @Override
    public boolean isOpen() {
        return open;
    }

    @Override
    public TierModel model() {
        return model;
    }

    @Override
    public void setModel(TierModel model) {
        this.model = model;
    }

    @Override
    public int getContainerSize() {
        return tier.slots();
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal(StorageKind.CHEST.nameOf(tier));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ExtraItems.load(persistentDataContainer, getItems(), registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ExtraItems.moveOut(tag, persistentDataContainer);
    }

    @Override
    protected AbstractContainerMenu createMenu(int syncId, Inventory playerInventory) {
        return tier.createMenu(syncId, playerInventory, this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        removeModel();
    }

    @Override
    protected void signalOpenCount(Level level, BlockPos pos, BlockState state, int oldCount, int newCount) {
        super.signalOpenCount(level, pos, state, oldCount, newCount);
        open = newCount > 0;
    }
}
