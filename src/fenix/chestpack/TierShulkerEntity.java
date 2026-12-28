package fenix.chestpack;

import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The shulker box's counterpart of {@link TierChestEntity}. It keeps its items when broken, see {@link ShulkerListener}. */
final class TierShulkerEntity extends ShulkerBoxBlockEntity implements TierBlock {
    private final ChestTier tier;
    private TierModel model;
    private int removedTick = -1;
    private boolean dropped;

    TierShulkerEntity(BlockPos pos, BlockState state, ChestTier tier) {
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
        return openCount > 0;
    }

    @Override
    public TierModel model() {
        return model;
    }

    @Override
    public void setModel(TierModel model) {
        this.model = model;
    }

    NonNullList<ItemStack> items() {
        return getItems();
    }

    /** Blocks are removed before or after their item appears, depending on what breaks them, but always in the same tick. */
    boolean isBeingBroken() {
        return !dropped && (!isRemoved() || removedTick == MinecraftServer.currentTick);
    }

    void markDropped() {
        dropped = true;
    }

    @Override
    public int getContainerSize() {
        return tier.slots();
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal(StorageKind.SHULKER_BOX.nameOf(tier));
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
    public int[] getSlotsForFace(Direction side) {
        return IntStream.range(0, getContainerSize()).toArray();
    }

    /** A chest menu with the slots of a shulker box, which refuse other shulker boxes. */
    @Override
    protected AbstractContainerMenu createMenu(int syncId, Inventory playerInventory) {
        AbstractContainerMenu menu = tier.createMenu(syncId, playerInventory, this);
        for (int index = 0; index < getContainerSize(); index++) {
            Slot original = menu.slots.get(index);
            Slot slot = new ShulkerBoxSlot(this, index, original.x, original.y);
            slot.index = index;
            menu.slots.set(index, slot);
        }
        return menu;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        removedTick = MinecraftServer.currentTick;
        removeModel();
    }
}
