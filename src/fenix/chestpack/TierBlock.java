package fenix.chestpack;

import net.minecraft.world.level.block.entity.BlockEntity;

/** A block entity of a larger chest, barrel or ender chest, with the model that covers the normal block. */
interface TierBlock {
    String TIER_KEY = "chestpackfenix:tier";

    ChestTier tier();

    boolean isOpen();

    /** Null while there is none. */
    TierModel model();

    void setModel(TierModel model);

    default BlockEntity entity() {
        return (BlockEntity) this;
    }

    default void removeModel() {
        if (model() != null) {
            model().remove();
            setModel(null);
        }
    }
}
