package fenix.chestpack;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing: it only knows how many of the player's own slots it shows, see {@link EnderStorage}. */
final class TierEnderChestEntity extends EnderChestBlockEntity implements TierBlock {
    private static final int LID_EVENT = 1;

    private final ChestTier tier;
    private TierModel model;
    private boolean open;

    TierEnderChestEntity(BlockPos pos, BlockState state, ChestTier tier) {
        super(pos, state);
        this.tier = tier;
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
    public boolean triggerEvent(int id, int viewers) {
        if (id == LID_EVENT) {
            open = viewers > 0;
        }
        return super.triggerEvent(id, viewers);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        removeModel();
    }
}
