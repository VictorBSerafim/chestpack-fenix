package fenix.chestpack;

import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractChestBoat;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.entity.HumanEntity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * What {@link TierChestBoat} and {@link TierChestRaft} have in common. Without a tier they are exactly the vanilla ones.
 * The textured chest rides along as an extra passenger, so it follows the boat smoothly, and it never takes the seat.
 *
 * <p>Clients draw a wooden chest in every chest boat, and it would show through ours whenever the two are not perfectly
 * aligned. So they are told that this is a boat without a chest. Only the person rowing gets the real one, because a
 * client asks for the chest with the inventory key only when it rides a chest boat.
 */
final class BoatChest {
    /** A chest boat or raft of ours. */
    interface Owner {
        BoatChest chest();
    }

    private static final String BUKKIT_VALUES = "BukkitValues";

    private final AbstractChestBoat boat;
    private final Item item;
    private final ChestpackItems items;
    private final Plugin plugin;
    /** Null for a normal boat. */
    private ChestTier tier;
    private BoatModel model;

    BoatChest(AbstractChestBoat boat, Item item, Plugin plugin, ChestpackItems items) {
        this.boat = boat;
        this.item = item;
        this.plugin = plugin;
        this.items = items;
    }

    ChestTier tier() {
        return tier;
    }

    /** Vanilla constructors already call some of the methods that ask this. */
    static boolean isLarger(BoatChest chest) {
        return chest != null && chest.tier != null;
    }

    void upgrade(ChestTier next) {
        // Anyone looking inside would keep the old number of slots.
        List.copyOf(boat.getViewers()).forEach(HumanEntity::closeInventory);
        boat.unpackLootTable(null);
        List<ItemStack> contents = List.copyOf(boat.getItemStacks());
        tier = next;
        boat.clearItemStacks();
        for (int slot = 0; slot < contents.size(); slot++) {
            boat.getItemStacks().set(slot, contents.get(slot));
        }
        data().set(items.tierKey(), PersistentDataType.STRING, next.id);
        removeModel();
        showWithoutChest();
    }

    /** For those who already saw it as a normal chest boat. */
    private void showWithoutChest() {
        ChunkMap.TrackedEntity tracked = boat.moonrise$getTrackedEntity();
        if (tracked != null) {
            for (ServerPlayerConnection viewer : List.copyOf(tracked.seenBy)) {
                showTo(viewer.getPlayer(), false);
            }
        }
    }

    /** Clients can't change the type of an entity, so they get it again. In one bundle, no frame is drawn without it. */
    void showTo(ServerPlayer viewer, boolean withWoodenChest) {
        ChunkMap.TrackedEntity tracked = boat.moonrise$getTrackedEntity();
        if (tracked == null || boat.isRemoved() || !tracked.seenBy.contains(viewer.connection)) {
            return;
        }
        List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
        packets.add(new ClientboundRemoveEntitiesPacket(boat.getId()));
        tracked.serverEntity.sendPairingData(viewer, packet ->
            packets.add(withWoodenChest && packet instanceof ClientboundAddEntityPacket ? createPacketForRower() : packet));
        viewer.connection.send(new ClientboundBundlePacket(packets));
    }

    /** Where the tracker says the boat is, since its next movements are relative to that. */
    Packet<ClientGamePacketListener> createPacketWithoutChest(ServerEntity tracker) {
        return createPacket(typeWithoutChest(), tracker.getPositionBase(), tracker.getLastSentYRot(), tracker.getLastSentMovement());
    }

    /** Their client is the one that moves the boat, so it must not be sent back to an older place. */
    private Packet<ClientGamePacketListener> createPacketForRower() {
        return createPacket(boat.getType(), boat.position(), boat.getYRot(), boat.getDeltaMovement());
    }

    private ClientboundAddEntityPacket createPacket(EntityType<?> type, Vec3 position, float yaw, Vec3 movement) {
        return new ClientboundAddEntityPacket(boat.getId(), boat.getUUID(), position.x, position.y, position.z,
            boat.getXRot(), yaw, type, 0, movement, 0);
    }

    private EntityType<?> typeWithoutChest() {
        ResourceLocation id = EntityType.getKey(boat.getType());
        return BuiltInRegistries.ENTITY_TYPE.getValue(id.withPath(path -> path.replace("_chest_", "_")));
    }

    private CraftPersistentDataContainer data() {
        return boat.getBukkitEntity().getPersistentDataContainer();
    }

    AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        if (boat.getContainerLootTable() != null && player.isSpectator()) {
            return null;
        }
        boat.unpackLootTable(player);
        return tier.createMenu(syncId, playerInventory, boat);
    }

    Component title() {
        return Component.literal("Bote com " + StorageKind.CHEST.nameOf(tier).toLowerCase(Locale.ROOT));
    }

    /** Before vanilla reads the items, since the number of slots depends on it. */
    void readTier(CompoundTag tag) {
        // The server reads its own copy of these values later.
        tier = ChestTier.byId(tag.getCompound(BUKKIT_VALUES).getString(TierBlock.TIER_KEY)).orElse(null);
    }

    void readExtraItems(CompoundTag tag) {
        if (tier != null) {
            ExtraItems.load(tag.getCompound(BUKKIT_VALUES).get(ExtraItems.KEY), boat.getItemStacks(), boat.registryAccess());
        }
    }

    void moveExtraItems(CompoundTag tag) {
        if (tier != null && boat.getContainerLootTable() == null) {
            ExtraItems.moveOut(tag, data());
        }
    }

    /** The same steps as vanilla, with the larger boat as the item. */
    void destroy(ServerLevel level) {
        boat.kill(level);
        if (level.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            ItemStack drop = CraftItemStack.asNMSCopy(items.createTierBoat(CraftItemStack.asNewCraftStack(item).getType(), tier));
            drop.set(DataComponents.CUSTOM_NAME, boat.getCustomName());
            boat.spawnAtLocation(level, drop);
        }
    }

    void tick() {
        if (tier != null && !boat.isRemoved()) {
            if (model == null) {
                model = new BoatModel(boat, this, plugin, items);
            }
            model.update();
        }
    }

    void removeModel() {
        if (model != null) {
            model.remove();
            model = null;
        }
    }

    static boolean isModel(Entity passenger) {
        return passenger instanceof Display;
    }

    int countModels() {
        return (int) boat.getPassengers().stream().filter(BoatChest::isModel).count();
    }

    /** Clients seat passengers by their order, so the model always comes last. */
    void seatModelLast() {
        boat.passengers = ImmutableList.sortedCopyOf(Comparator.comparing(BoatChest::isModel), boat.passengers);
    }

    /** Boats also turn their passengers, but the model's angle is set by {@link BoatModel} alone. */
    void moveModel(Entity passenger, Entity.MoveFunction mover) {
        Vec3 seat = boat.getPassengerRidingPosition(passenger);
        mover.accept(passenger, seat.x, seat.y, seat.z);
    }

    /** A sinking boat throws everyone out on every tick. */
    void ejectOthers() {
        List.copyOf(boat.getPassengers()).stream().filter(passenger -> !isModel(passenger)).forEach(Entity::stopRiding);
    }

    void beforeRemoval(Entity.RemovalReason reason) {
        if (reason.shouldDestroy() || reason == Entity.RemovalReason.CHANGED_DIMENSION) {
            removeModel();
        }
    }
}
