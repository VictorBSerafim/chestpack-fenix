package fenix.chestpack;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.ChestRaft;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The textured chest of a larger chest boat. It rides the boat as a passenger.
 *
 * <p>The boat obeys the client of the person rowing, which turns every passenger by itself. That person gets a model
 * whose angle the server never touches, or it would always lag behind. Everyone else gets one that the server turns.
 */
final class BoatModel {
    private static final String TAG = "chestpackfenix_boat_chest";
    /** Chests in boats are 12 pixels wide and tall instead of 14. The rest covers the wooden one, which the person rowing still has. */
    private static final float SCALE = 12f / 14 * 1.05f;
    /** The model's middle is this much below the middle of its block. */
    private static final float MODEL_DROP = 0.0625f;
    private static final float CHEST_HEIGHT = 0.5625f;
    private static final float RAFT_CHEST_HEIGHT = 0.88125f;
    private static final float SEAT_HEIGHT = 0.1875f;
    private static final float RAFT_SEAT_HEIGHT = 0.5f;
    private static final float CHEST_FORWARD = -0.5f;
    /** Where clients put the only passenger of a boat without a chest, and the second one. */
    private static final float ONLY_SEAT_FORWARD = 0;
    private static final float SECOND_SEAT_FORWARD = -0.6f;
    /** Clients spread the movement of a boat over this many ticks. */
    private static final int TURN_TICKS = 3;

    private final AbstractChestBoat boat;
    private final BoatChest chest;
    private final Plugin plugin;
    private final ChestpackItems items;
    private ItemDisplay shared;
    private ItemDisplay rowersOwn;
    private Player rower;
    private boolean occupied;

    BoatModel(AbstractChestBoat boat, BoatChest chest, Plugin plugin, ChestpackItems items) {
        this.boat = boat;
        this.chest = chest;
        this.plugin = plugin;
        this.items = items;
    }

    /** Once per tick. */
    void update() {
        removeStrays();
        boolean nowOccupied = boat.getPassengers().stream().anyMatch(passenger -> !BoatChest.isModel(passenger));
        if (!isRiding(shared)) {
            discard(shared);
            occupied = nowOccupied;
            shared = mount(null);
            if (rower != null) {
                rower.hideEntity(plugin, shared);
            }
        } else if (nowOccupied != occupied) {
            occupied = nowOccupied;
            shared.setTransformation(pose());
        }
        Player nowRower = boat.getFirstPassenger() instanceof ServerPlayer player ? player.getBukkitEntity() : null;
        if (nowRower != rower || rower != null && !isRiding(rowersOwn)) {
            changeRower(nowRower);
        }
        handle(shared).setYRot(boat.getYRot());
    }

    private void changeRower(Player nowRower) {
        discard(rowersOwn);
        rowersOwn = null;
        if (rower != null) {
            rower.showEntity(plugin, shared);
            chest.showTo(((CraftPlayer) rower).getHandle(), false);
        }
        rower = nowRower;
        if (rower != null) {
            rowersOwn = mount(rower);
            rower.hideEntity(plugin, shared);
            // Last, so that the boat and the model start at the same angle.
            chest.showTo(((CraftPlayer) rower).getHandle(), true);
        }
    }

    void remove() {
        discard(shared);
        discard(rowersOwn);
        shared = null;
        rowersOwn = null;
        rower = null;
    }

    /** Portals copy the passengers of a boat, models included. */
    private void removeStrays() {
        for (Entity passenger : List.copyOf(boat.getPassengers())) {
            org.bukkit.entity.Entity entity = passenger.getBukkitEntity();
            if (entity.getScoreboardTags().contains(TAG) && !entity.equals(shared) && !entity.equals(rowersOwn)) {
                entity.remove();
            }
        }
    }

    private ItemDisplay mount(Player onlyViewer) {
        Location location = boat.getBukkitEntity().getLocation();
        location.setPitch(0);
        ItemDisplay display = location.getWorld().spawn(location, ItemDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.addScoreboardTag(TAG);
            spawned.setItemStack(items.createBoatChest(chest.tier()));
            spawned.setTransformation(pose());
            spawned.setTeleportDuration(TURN_TICKS);
            spawned.setVisibleByDefault(onlyViewer == null);
        });
        handle(display).startRiding(boat, true);
        if (onlyViewer != null) {
            onlyViewer.showEntity(plugin, display);
        }
        return display;
    }

    /** From the seat clients give to the model to where they draw the chest. */
    private Transformation pose() {
        float seatForward = occupied ? SECOND_SEAT_FORWARD : ONLY_SEAT_FORWARD;
        float up = boat instanceof ChestRaft ? RAFT_CHEST_HEIGHT - RAFT_SEAT_HEIGHT : CHEST_HEIGHT - SEAT_HEIGHT;
        return new Transformation(new Vector3f(0, up + MODEL_DROP * SCALE, CHEST_FORWARD - seatForward),
            new Quaternionf().rotationY((float) Math.PI), new Vector3f(SCALE), new Quaternionf());
    }

    private boolean isRiding(ItemDisplay display) {
        return display != null && handle(display).getVehicle() == boat;
    }

    private static Entity handle(ItemDisplay display) {
        return ((CraftEntity) display).getHandle();
    }

    private static void discard(ItemDisplay display) {
        if (display != null) {
            display.remove();
        }
    }
}
