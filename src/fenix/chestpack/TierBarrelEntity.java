package fenix.chestpack;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The barrel's counterpart of {@link TierChestEntity}. */
final class TierBarrelEntity extends BarrelBlockEntity implements TierBlock {
    private final ChestTier tier;
    private TierModel model;

    TierBarrelEntity(BlockPos pos, BlockState state, ChestTier tier) {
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
        return getBlockState().getValue(BarrelBlock.OPEN);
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
        return Component.literal(StorageKind.BARREL.nameOf(tier));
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
}
