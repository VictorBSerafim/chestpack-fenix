package fenix.chestpack;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.plugin.Plugin;

/** Everything is in {@link BoatChest}. The server insists on its own classes for boats and rafts, so there are two of these. */
final class TierChestBoat extends ChestBoat implements BoatChest.Owner {
    private final BoatChest chest;

    TierChestBoat(EntityType<? extends ChestBoat> type, Level level, Item item, Plugin plugin, ChestpackItems items) {
        super(type, level, () -> item);
        chest = new BoatChest(this, item, plugin, items);
    }

    @Override
    public BoatChest chest() {
        return chest;
    }

    @Override
    public int getContainerSize() {
        return BoatChest.isLarger(chest) ? chest.tier().slots() : super.getContainerSize();
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return BoatChest.isLarger(chest) ? chest.createMenu(syncId, playerInventory, player) : super.createMenu(syncId, playerInventory, player);
    }

    /** Used as the title of the window. */
    @Override
    public Component getDisplayName() {
        return BoatChest.isLarger(chest) && !hasCustomName() ? chest.title() : super.getDisplayName();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        chest.readTier(tag);
        super.readAdditionalSaveData(tag);
        chest.readExtraItems(tag);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        chest.moveExtraItems(tag);
    }

    @Override
    public void destroy(ServerLevel level, Item normalItem) {
        if (BoatChest.isLarger(chest)) {
            chest.destroy(level);
        } else {
            super.destroy(level, normalItem);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity tracker) {
        return BoatChest.isLarger(chest) ? chest.createPacketWithoutChest(tracker) : super.getAddEntityPacket(tracker);
    }

    @Override
    protected float getSinglePassengerXOffset() {
        return BoatChest.isLarger(chest) ? 0 : super.getSinglePassengerXOffset();
    }

    @Override
    public void tick() {
        super.tick();
        chest.tick();
    }

    @Override
    protected int getMaxPassengers() {
        return super.getMaxPassengers() + (BoatChest.isLarger(chest) ? chest.countModels() : 0);
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (BoatChest.isLarger(chest)) {
            chest.seatModelLast();
        }
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction mover) {
        if (BoatChest.isLarger(chest) && BoatChest.isModel(passenger)) {
            chest.moveModel(passenger, mover);
        } else {
            super.positionRider(passenger, mover);
        }
    }

    @Override
    public void ejectPassengers() {
        if (BoatChest.isLarger(chest)) {
            chest.ejectOthers();
        } else {
            super.ejectPassengers();
        }
    }

    @Override
    public void remove(RemovalReason reason, EntityRemoveEvent.Cause cause) {
        chest.beforeRemoval(reason);
        super.remove(reason, cause);
    }
}
