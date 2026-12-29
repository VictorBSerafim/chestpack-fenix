package fenix.chestpack;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.ChestRaft;
import net.minecraft.world.item.Item;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.ChestBoat;
import org.bukkit.plugin.Plugin;

/**
 * Makes the server create every chest boat as a {@link TierChestBoat} or {@link TierChestRaft}, which behaves like a normal one until it gets a
 * tier. This has to happen before any world loads.
 */
final class TierBoats {
    private final Plugin plugin;
    private final ChestpackItems items;
    private final Map<EntityType<?>, Object> originalFactories = new HashMap<>();

    TierBoats(Plugin plugin, ChestpackItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    void install() throws ReflectiveOperationException {
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = EntityType.getKey(type);
            if (id.getPath().endsWith("_chest_boat") || id.getPath().endsWith("_chest_raft")) {
                Item item = BuiltInRegistries.ITEM.getValue(id);
                originalFactories.put(type, factoryField().get(type));
                factoryField().set(type, factoryFor(id, item));
            }
        }
    }

    private EntityType.EntityFactory<? extends AbstractChestBoat> factoryFor(ResourceLocation id, Item item) {
        if (id.getPath().endsWith("_raft")) {
            return (EntityType.EntityFactory<ChestRaft>) (type, level) -> new TierChestRaft(type, level, item, plugin, items);
        }
        return (EntityType.EntityFactory<net.minecraft.world.entity.vehicle.ChestBoat>)
            (type, level) -> new TierChestBoat(type, level, item, plugin, items);
    }

    /** The server still saves the boats after this plugin is off, when no more of its classes can be loaded. */
    void uninstall() throws ReflectiveOperationException {
        for (World world : Bukkit.getWorlds()) {
            for (ChestBoat boat : world.getEntitiesByClass(ChestBoat.class)) {
                BoatChest chest = of(boat);
                if (chest != null) {
                    chest.removeModel();
                    ((CraftEntity) boat).getHandle().saveWithoutId(new CompoundTag());
                }
            }
        }
        for (Map.Entry<EntityType<?>, Object> original : originalFactories.entrySet()) {
            factoryField().set(original.getKey(), original.getValue());
        }
        originalFactories.clear();
    }

    /** Null for a boat that is not ours. */
    static BoatChest of(ChestBoat boat) {
        return ((CraftEntity) boat).getHandle() instanceof BoatChest.Owner owner ? owner.chest() : null;
    }

    private static Field factoryField() throws NoSuchFieldException {
        Field field = EntityType.class.getDeclaredField("factory");
        field.setAccessible(true);
        return field;
    }
}
