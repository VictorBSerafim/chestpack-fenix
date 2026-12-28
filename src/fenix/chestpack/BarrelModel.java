package fenix.chestpack;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Barrel;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A slightly larger barrel shown over the normal one. Entities take the light of the block they are in, and it is
 * always dark inside a barrel, so this one stands in a block next to it that lets light through.
 */
final class BarrelModel implements TierModel {
    /** Just enough to cover the normal barrel without flickering. */
    private static final float SCALE = 1.01f;
    private static final float DISTANCE = 0.75f;
    private static final BlockFace[] SIDES = {BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.DOWN};

    private final Block block;
    private final BlockFace litSide;
    private final ItemStack closedPart;
    private final ItemStack openPart;
    private final ItemDisplay display;
    private boolean shownOpen;

    BarrelModel(Block block, ChestTier tier, ChestpackItems items, boolean open) {
        this.block = block;
        litSide = litSide(block);
        closedPart = items.createModelPart(StorageKind.BARREL, tier, "closed");
        openPart = items.createModelPart(StorageKind.BARREL, tier, "open");
        shownOpen = open;
        Vector3f offset = litSide.getDirection().multiply(DISTANCE).toVector3f();
        Location location = block.getLocation().toCenterLocation().add(offset.x, offset.y, offset.z);
        display = TierModel.spawn(location, open ? openPart : closedPart, new Transformation(offset.negate(),
            rotation(((Barrel) block.getBlockData()).getFacing()), new Vector3f(SCALE), new Quaternionf()));
    }

    /** The front is lit best, since that is the side players look at. */
    private static BlockFace litSide(Block block) {
        BlockFace front = ((Barrel) block.getBlockData()).getFacing();
        if (!block.getRelative(front).getType().isOccluding()) {
            return front;
        }
        for (BlockFace side : SIDES) {
            if (!block.getRelative(side).getType().isOccluding()) {
                return side;
            }
        }
        return front;
    }

    /** Turns a model whose lid is on top like the vanilla block states do. Clients add half a turn of their own. */
    static Quaternionf rotation(BlockFace facing) {
        float tilt = switch (facing) {
            case UP -> 0;
            case DOWN -> 180;
            default -> 90;
        };
        float turn = switch (facing) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
        return new Quaternionf().rotationYXZ((float) Math.toRadians(-turn), (float) Math.toRadians(-tilt), 0)
            .rotateY((float) Math.PI);
    }

    @Override
    public boolean isUsable() {
        return TierModel.exists(display) && litSide(block) == litSide;
    }

    @Override
    public void remove() {
        display.remove();
    }

    @Override
    public void animate(boolean open) {
        if (open != shownOpen) {
            shownOpen = open;
            display.setItemStack(open ? openPart : closedPart);
        }
    }
}
