package fenix.chestpack;

import com.mojang.datafixers.util.Pair;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.ItemStack;

/**
 * The visible chest of an animal: the hat of an invisible armor stand that only exists on the clients, so the
 * animal has no extra passenger for the server or for other plugins.
 *
 * <p>While someone rides, clients are told that the stand rides too. They turn a riding armor stand together with the
 * animal, without waiting for the server. While nobody does, the stand only follows, because clients would hide the
 * animal's name and refuse some clicks if it had a passenger. The resource pack moves the hat to the animal's sides.
 *
 * <p>Clients draw a wooden chest on donkeys and mules, in the same place. Those who have our textures are told that the
 * animal has no chest. Only its look depends on that, because the server decides what the animal's screen shows.
 */
final class AnimalChestModel {
    /** Where clients seat everyone but the first passenger of a camel. */
    private static final double CAMEL_BACK_SEAT = -0.7;
    /** The server repeats the passengers in the tick after some changes, which would leave the stand out again. */
    private static final int SEAT_REPEATS = 2;
    /** Clients let a rider's head and the animal's body differ by up to 50 degrees before they turn the rider. */
    private static final float HEAD_STEP = 5;
    private static final float TURN_STEP = 1;
    private static final double MOVE_STEP_SQUARED = 1.0E-6;

    private static final EntityDataAccessor<Boolean> WOODEN_CHEST = findWoodenChest();

    private final AbstractHorse animal;
    private final ArmorStand stand;
    private final Set<ServerPlayerConnection> viewers = new HashSet<>();
    private final Set<UUID> playersWithTextures;
    /** Those who were told that a donkey or mule has no chest. */
    private final Set<ServerPlayerConnection> withoutWoodenChest = new HashSet<>();
    private net.minecraft.world.item.ItemStack item = net.minecraft.world.item.ItemStack.EMPTY;
    private List<Entity> riders = List.of();
    private int seatRepeats;
    private Vec3 sentPosition = Vec3.ZERO;
    private float sentTurn;
    private float sentHeadTurn;

    /** The set keeps changing as players load the textures. */
    AnimalChestModel(AbstractHorse animal, Set<UUID> playersWithTextures) {
        this.animal = animal;
        this.playersWithTextures = playersWithTextures;
        stand = new ArmorStand(animal.level(), animal.getX(), animal.getY(), animal.getZ());
        stand.setInvisible(true);
        stand.setMarker(true);
        stand.setNoGravity(true);
    }

    void setItem(ItemStack chest) {
        item = CraftItemStack.asNMSCopy(chest);
        send(List.of(createItemPacket()));
    }

    void forget(ServerPlayerConnection viewer) {
        viewers.remove(viewer);
        withoutWoodenChest.remove(viewer);
    }

    /** True if their client had been told that there is none. The next update tells it again. */
    boolean showWoodenChestAgain(ServerPlayerConnection viewer) {
        return withoutWoodenChest.remove(viewer);
    }

    /** Back to what the game shows without this plugin. */
    void restore() {
        remove();
        withoutWoodenChest.forEach(viewer -> viewer.send(createWoodenChestPacket(true)));
        withoutWoodenChest.clear();
    }

    void remove() {
        send(List.of(createRemovalPacket()));
        viewers.clear();
    }

    /** At the end of each tick. */
    void update() {
        ChunkMap.TrackedEntity tracked = animal.moonrise$getTrackedEntity();
        if (tracked == null || !animal.isAlive()) {
            if (!viewers.isEmpty()) {
                remove();
            }
            return;
        }
        viewers.removeIf(viewer -> {
            boolean gone = !tracked.seenBy.contains(viewer);
            if (gone) {
                withoutWoodenChest.remove(viewer);
                viewer.send(createRemovalPacket());
            }
            return gone;
        });
        if (tracked.seenBy.isEmpty()) {
            return;
        }
        follow(tracked.serverEntity.getPositionBase());
        for (ServerPlayerConnection viewer : tracked.seenBy) {
            if (viewers.add(viewer)) {
                viewer.send(new ClientboundBundlePacket(createSpawnPackets()));
            }
        }
        // A chest that was just put on is only sent in the next tick, and would undo this.
        if (animal instanceof AbstractChestedHorse && !animal.getEntityData().isDirty()) {
            hideWoodenChest(tracked.seenBy);
        }
    }

    private void hideWoodenChest(Set<ServerPlayerConnection> everyone) {
        for (ServerPlayerConnection viewer : everyone) {
            if (playersWithTextures.contains(viewer.getPlayer().getUUID()) && withoutWoodenChest.add(viewer)) {
                viewer.send(createWoodenChestPacket(false));
            }
        }
    }

    /** The position is the one clients know, since they spread both movements over the same ticks. */
    private void follow(Vec3 animalPosition) {
        List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
        List<Entity> nowRiding = animal.getPassengers();
        if (!nowRiding.equals(riders)) {
            riders = nowRiding;
            seatRepeats = SEAT_REPEATS;
        }
        boolean seatsChanged = seatRepeats > 0;
        if (seatsChanged) {
            seatRepeats--;
            packets.add(createSeatPacket());
        }
        float turn = animal.yBodyRot;
        if (Mth.degreesDifferenceAbs(turn, sentHeadTurn) > HEAD_STEP) {
            sentHeadTurn = turn;
            packets.add(new ClientboundRotateHeadPacket(stand, Mth.packDegrees(turn)));
        }
        Vec3 position = animalPosition.add(seat(turn));
        if (riders.isEmpty() && (seatsChanged || position.distanceToSqr(sentPosition) > MOVE_STEP_SQUARED
            || Mth.degreesDifferenceAbs(turn, sentTurn) > TURN_STEP)) {
            packets.add(new ClientboundEntityPositionSyncPacket(stand.getId(), new PositionMoveRotation(position, Vec3.ZERO, turn, 0), false));
            sentTurn = turn;
            sentPosition = position;
        } else if (!riders.isEmpty()) {
            // Only used for those who see it for the first time.
            sentTurn = turn;
            sentPosition = position;
        }
        if (!packets.isEmpty()) {
            send(List.of(new ClientboundBundlePacket(packets)));
        }
    }

    /** Where clients would seat the stand, so that it looks the same with and without riders. */
    private Vec3 seat(float turn) {
        double height = animal.getPassengerRidingPosition(stand).y - animal.getY();
        return new Vec3(0, height, animal instanceof Camel ? CAMEL_BACK_SEAT : 0).yRot(-turn * Mth.DEG_TO_RAD);
    }

    private List<Packet<? super ClientGamePacketListener>> createSpawnPackets() {
        List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>(List.of(
            new ClientboundAddEntityPacket(stand.getId(), stand.getUUID(), sentPosition.x, sentPosition.y, sentPosition.z,
                0, sentTurn, stand.getType(), 0, Vec3.ZERO, sentTurn),
            new ClientboundSetEntityDataPacket(stand.getId(), stand.getEntityData().getNonDefaultValues()),
            createItemPacket()));
        if (!riders.isEmpty()) {
            packets.add(createSeatPacket());
        }
        return packets;
    }

    private Packet<ClientGamePacketListener> createItemPacket() {
        return new ClientboundSetEquipmentPacket(stand.getId(), List.of(Pair.of(EquipmentSlot.HEAD, item)));
    }

    private Packet<ClientGamePacketListener> createWoodenChestPacket(boolean visible) {
        return new ClientboundSetEntityDataPacket(animal.getId(), List.of(SynchedEntityData.DataValue.create(WOODEN_CHEST, visible)));
    }

    @SuppressWarnings("unchecked")
    private static EntityDataAccessor<Boolean> findWoodenChest() {
        try {
            Field field = AbstractChestedHorse.class.getDeclaredField("DATA_ID_CHEST");
            field.setAccessible(true);
            return (EntityDataAccessor<Boolean>) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("This is not the server version this plugin was made for", e);
        }
    }

    private Packet<ClientGamePacketListener> createRemovalPacket() {
        return new ClientboundRemoveEntitiesPacket(stand.getId());
    }

    /** The stand comes last, because the first passenger is the one who steers. */
    private Packet<ClientGamePacketListener> createSeatPacket() {
        List<Integer> seated = new ArrayList<>(riders.stream().map(Entity::getId).toList());
        if (!riders.isEmpty()) {
            seated.add(stand.getId());
        }
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(animal.getId());
            buffer.writeVarIntArray(seated.stream().mapToInt(Integer::intValue).toArray());
            return ClientboundSetPassengersPacket.STREAM_CODEC.decode(buffer);
        } finally {
            buffer.release();
        }
    }

    private void send(List<? extends Packet<?>> packets) {
        viewers.forEach(viewer -> packets.forEach(viewer::send));
    }
}
