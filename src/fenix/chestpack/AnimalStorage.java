package fenix.chestpack;

import java.util.List;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Location;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.inventory.InventoryHolder;

/**
 * What an animal carries in a chest of ours. The slots a donkey, mule or llama has in vanilla stay in its vanilla
 * inventory and the others in its saved data. Horses and camels have none, so everything is in the saved data.
 * Everyone looking inside must share one instance.
 */
final class AnimalStorage extends SplitStorage {
    /** The first slot of the vanilla inventory is the saddle's. */
    private static final int FIRST_ITEM_SLOT = 1;
    private static final double REACH = 8;

    private final AbstractHorse animal;

    /** The tier is null for the normal chest of a horse or camel. */
    AnimalStorage(AbstractHorse animal, ChestTier tier) {
        super(animal.inventory, FIRST_ITEM_SLOT, vanillaSlots(animal), tier == null ? AnimalChest.NORMAL_SLOTS : tier.slots(),
            dataOf(animal), animal.registryAccess());
        this.animal = animal;
    }

    private static int vanillaSlots(AbstractHorse animal) {
        return animal.inventory.getContainerSize() - FIRST_ITEM_SLOT;
    }

    private static CraftPersistentDataContainer dataOf(AbstractHorse animal) {
        return animal.getBukkitEntity().getPersistentDataContainer();
    }

    /** False once the animal was loaded again or got another inventory. */
    boolean isCurrent(AbstractHorse current) {
        return animal == current && vanilla() == current.inventory;
    }

    /** What the animal would not drop by itself. */
    List<ItemStack> extraItems() {
        return getContents().subList(vanillaSlots(animal), getContainerSize()).stream().filter(item -> !item.isEmpty()).toList();
    }

    @Override
    CraftPersistentDataContainer data() {
        return dataOf(animal);
    }

    @Override
    public boolean stillValid(Player viewer) {
        return animal.isAlive() && isCurrent(animal) && viewer.canInteractWithEntity(animal, REACH);
    }

    @Override
    public InventoryHolder getOwner() {
        return (InventoryHolder) animal.getBukkitEntity();
    }

    @Override
    public Location getLocation() {
        return animal.getBukkitEntity().getLocation();
    }
}
