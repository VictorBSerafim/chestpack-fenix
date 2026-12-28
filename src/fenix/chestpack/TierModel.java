package fenix.chestpack;

import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;

/** What players with the textures see in place of a normal block. */
interface TierModel {
    /** False when it has to be made again. */
    boolean isUsable();

    void remove();

    /** Runs once per tick. */
    void animate(boolean open);

    static ItemDisplay spawn(Location location, ItemStack part, Transformation pose) {
        return location.getWorld().spawn(location, ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setItemStack(part);
            display.setTransformation(pose);
            display.setTeleportDuration(1);
        });
    }

    static boolean exists(ItemDisplay display) {
        return display.getWorld().getEntity(display.getUniqueId()) != null;
    }
}
