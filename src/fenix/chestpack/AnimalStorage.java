package fenix.chestpack;

import java.util.List;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Location;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.inventory.InventoryHolder;

/**
 * What a donkey, mule or llama carries in a larger chest. The animal's own screen stops at 15 slots, so the first ones
 * stay in its vanilla inventory and the others in its saved data. Everyone looking inside must share one instance.
 */
final class AnimalStorage extends SplitStorage {
    /** The first slot of the vanilla inventory is the saddle's. */
    private static final int FIRST_ITEM_SLOT = 1;
    private static final double REACH = 8;

    private final AbstractChestedHorse animal;

    AnimalStorage(AbstractChestedHorse animal, ChestTier tier) {
        super(animal.inventory, FIRST_ITEM_SLOT, vanillaSlots(animal), tier, dataOf(animal), animal.registryAccess());
        this.animal = animal;
    }

    private static int vanillaSlots(AbstractChestedHorse animal) {
        return animal.inventory.getContainerSize() - FIRST_ITEM_SLOT;
    }

    private static CraftPersistentDataContainer dataOf(AbstractChestedHorse animal) {
        return animal.getBukkitEntity().getPersistentDataContainer();
    }

    /** False once the animal was loaded again or got another inventory. */
    boolean isCurrent(AbstractChestedHorse current) {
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
