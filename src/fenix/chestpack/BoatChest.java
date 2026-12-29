package fenix.chestpack;

import com.google.common.collect.ImmutableList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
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
                model = new BoatModel(boat, tier, plugin, items);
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
