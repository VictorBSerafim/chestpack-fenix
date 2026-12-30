package fenix.chestpack;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftAbstractHorse;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** The visible chests of every loaded horse and camel. Clients draw the ones on donkeys, mules and llamas by themselves. */
final class AnimalChestModels implements Listener {
    private final AnimalChest chests;
    private final ChestpackItems items;
    private final Map<Entity, AnimalChestModel> models = new HashMap<>();

    AnimalChestModels(AnimalChest chests, ChestpackItems items) {
        this.chests = chests;
        this.items = items;
    }

    void showAll() {
        Bukkit.getWorlds().forEach(world -> world.getEntitiesByClass(AbstractHorse.class).forEach(this::show));
    }

    void removeAll() {
        models.values().forEach(AnimalChestModel::remove);
        models.clear();
    }

    /** Also after its size changed. */
    void show(AbstractHorse animal) {
        if (AnimalChest.isOnlyOurs(animal) && chests.isPresent(animal)) {
            models.computeIfAbsent(animal, added -> new AnimalChestModel(((CraftAbstractHorse) animal).getHandle()))
                .setItem(items.createAnimalChest(animal.getType(), chests.tierOf(animal)));
        }
    }

    @EventHandler
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof AbstractHorse animal) {
            show(animal);
        }
    }

    @EventHandler
    public void onRemove(EntityRemoveFromWorldEvent event) {
        AnimalChestModel model = models.remove(event.getEntity());
        if (model != null) {
            model.remove();
        }
    }

    /** Someone who comes back within one tick, such as after dying, no longer has the model. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrack(PlayerTrackEntityEvent event) {
        AnimalChestModel model = models.get(event.getEntity());
        if (model != null) {
            model.forget(((CraftPlayer) event.getPlayer()).getHandle().connection);
        }
    }

    /** After the server has sent the movement of this tick. */
    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        models.values().forEach(AnimalChestModel::update);
    }
}
