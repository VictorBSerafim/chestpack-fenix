package fenix.chestpack;

import net.minecraft.core.Direction;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Metal trim shown over a shulker box of any colour. The lid rises and turns with the normal one. */
final class ShulkerModel implements TierModel {
    private static final int OPENING_TICKS = 10;
    private static final float LID_RISE = 0.5f;
    private static final float LID_TURN = (float) Math.toRadians(-270);
    /** Just enough to cover the normal box without flickering. */
    private static final float BASE_SCALE = 1.008f;
    private static final float LID_SCALE = 1.012f;

    private final Direction facing;
    private final ItemDisplay base;
    private final ItemDisplay lid;
    private int openedTicks;

    ShulkerModel(Location center, Direction facing, ChestTier tier, ChestpackItems items) {
        this.facing = facing;
        base = TierModel.spawn(center, items.createModelPart(StorageKind.SHULKER_BOX, tier, "base"), pose(facing, 0, BASE_SCALE));
        lid = TierModel.spawn(center, items.createModelPart(StorageKind.SHULKER_BOX, tier, "lid"), pose(facing, 0, LID_SCALE));
        lid.setInterpolationDuration(1);
    }

    @Override
    public boolean isUsable() {
        return TierModel.exists(base) && TierModel.exists(lid);
    }

    @Override
    public void remove() {
        base.remove();
        lid.remove();
    }

    @Override
    public void animate(boolean open) {
        int next = Math.clamp(openedTicks + (open ? 1 : -1), 0, OPENING_TICKS);
        if (next != openedTicks) {
            openedTicks = next;
            lid.setInterpolationDelay(0);
            lid.setTransformation(pose(facing, (float) next / OPENING_TICKS, LID_SCALE));
        }
    }

    static Transformation pose(Direction facing, float progress, float scale) {
        Vector3f rise = facing.step().mul(LID_RISE * progress);
        return new Transformation(rise, facing.getRotation().rotateY(LID_TURN * progress), new Vector3f(scale), new Quaternionf());
    }
}
