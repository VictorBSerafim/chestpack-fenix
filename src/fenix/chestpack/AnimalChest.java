package fenix.chestpack;

import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Camel;
import org.bukkit.entity.ChestedHorse;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Llama;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * The chest on an animal. Donkeys, mules and llamas have one in vanilla, and only its size is ours. Horses and camels
 * have none, so for them the whole chest is ours, normal ones included.
 */
final class AnimalChest {
    /** Saved instead of a tier. */
    private static final String NORMAL = "normal";
    /** What a donkey with a normal chest has. */
    static final int NORMAL_COLUMNS = 5;
    static final int NORMAL_SLOTS = NORMAL_COLUMNS * 3;

    private final ChestpackItems items;

    AnimalChest(ChestpackItems items) {
        this.items = items;
    }

    static boolean isCarrier(Entity entity) {
        return entity instanceof ChestedHorse || isOnlyOurs(entity);
    }

    static boolean isOnlyOurs(Entity entity) {
        return entity instanceof Horse || entity instanceof Camel;
    }

    /** On llamas, clients always draw a normal one. */
    boolean hasModel(AbstractHorse animal) {
        return isOurs(animal) && !(animal instanceof Llama);
    }

    boolean isPresent(AbstractHorse animal) {
        return animal instanceof ChestedHorse vanilla ? vanilla.isCarryingChest() : isOnlyOurs(animal) && saved(animal) != null;
    }

    /** False for a donkey with a normal chest, which is left to vanilla. */
    boolean isOurs(AbstractHorse animal) {
        return isPresent(animal) && (isOnlyOurs(animal) || tierOf(animal) != null);
    }

    /** Null for a normal chest. */
    ChestTier tierOf(AbstractHorse animal) {
        return Optional.ofNullable(saved(animal)).flatMap(ChestTier::byId).orElse(null);
    }

    void put(AbstractHorse animal, ChestTier tier) {
        if (animal instanceof ChestedHorse vanilla && !vanilla.isCarryingChest()) {
            vanilla.setCarryingChest(true);
        }
        animal.getPersistentDataContainer().set(items.tierKey(), PersistentDataType.STRING, tier == null ? NORMAL : tier.id);
    }

    ItemStack createItem(ChestTier tier) {
        return tier == null ? new ItemStack(Material.CHEST) : items.createTierBlock(StorageKind.CHEST, tier);
    }

    private String saved(AbstractHorse animal) {
        return animal.getPersistentDataContainer().get(items.tierKey(), PersistentDataType.STRING);
    }
}
