package fenix.chestpack;

import org.bukkit.Location;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The textured body and lid shown over a larger chest. The normal chest stays underneath and opens on its own, so the
 * lid follows the client's animation step by step: any difference would let the wooden lid show through.
 *
 * <p>Positions are in blocks from the centre of the chest, with y up and z towards its back.
 */
final class ChestModel {
    private static final int OPENING_TICKS = 10;
    private static final Vector3f HINGE = new Vector3f(0, 0.0625f, 0.4375f);
    private static final Vector3f BODY_CENTER = new Vector3f(0, -0.1875f, 0);
    private static final Vector3f LID_CENTER = new Vector3f(0, 0.21875f, 0);
    /** Just enough to cover the normal chest without flickering. The lid moves, so it needs a little more. */
    private static final Vector3f BODY_SCALE = new Vector3f(1.02f);
    private static final Vector3f LID_SCALE = new Vector3f(1.025f, 1.06f, 1.025f);

    private final ItemDisplay body;
    private final ItemDisplay lid;
    private int openedTicks;

    ChestModel(Location center, Chest chest, ChestTier tier, ChestpackItems items) {
        // Item displays show the back of the model towards their yaw.
        Location location = center.clone().setDirection(chest.getFacing().getOppositeFace().getDirection());
        body = spawn(location, items, tier, "body", pose(BODY_CENTER, BODY_SCALE, 0));
        lid = spawn(location, items, tier, "lid", pose(LID_CENTER, LID_SCALE, 0));
    }

    private static ItemDisplay spawn(Location location, ChestpackItems items, ChestTier tier, String part, Transformation pose) {
        return location.getWorld().spawn(location, ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setItemStack(items.createModelPart(tier, part));
            display.setTransformation(pose);
            display.setInterpolationDuration(1);
        });
    }

    boolean exists() {
        return exists(body) && exists(lid);
    }

    private static boolean exists(ItemDisplay display) {
        return display.getWorld().getEntity(display.getUniqueId()) != null;
    }

    void remove() {
        body.remove();
        lid.remove();
    }

    /** Must run once per tick, like the client's own animation. */
    void moveLid(boolean open) {
        int next = Math.clamp(openedTicks + (open ? 1 : -1), 0, OPENING_TICKS);
        if (next != openedTicks) {
            openedTicks = next;
            lid.setInterpolationDelay(0);
            lid.setTransformation(pose(LID_CENTER, LID_SCALE, lidAngle(next)));
        }
    }

    /** The vanilla chest renderer's curve, in radians. */
    static float lidAngle(int openedTicks) {
        float closed = 1 - (float) openedTicks / OPENING_TICKS;
        return (1 - closed * closed * closed) * (float) (Math.PI / 2);
    }

    /** Scales a part around its own centre and then turns it around the hinge. */
    static Transformation pose(Vector3f center, Vector3f scale, float angle) {
        Quaternionf rotation = new Quaternionf().rotationX(angle);
        Vector3f translation = new Vector3f(center).sub(new Vector3f(center).mul(scale)).sub(HINGE);
        rotation.transform(translation).add(HINGE);
        return new Transformation(translation, rotation, new Vector3f(scale), new Quaternionf());
    }
}
