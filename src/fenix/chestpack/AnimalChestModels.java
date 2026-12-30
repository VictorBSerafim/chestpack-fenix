package fenix.chestpack;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.entity.CraftAbstractHorse;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/** The visible chests of every loaded horse and camel, and the larger ones on donkeys and mules. */
final class AnimalChestModels implements Listener {
    private final AnimalChest chests;
    private final ChestpackItems items;
    /** Null when the server doesn't offer the textures of the larger chests. */
    private final UUID texturePack;
    private final Map<Entity, AnimalChestModel> models = new HashMap<>();
    /** Everyone else sees nothing of our models, so they keep the wooden chest. */
    private final Set<UUID> playersWithTextures = new HashSet<>();

    AnimalChestModels(AnimalChest chests, ChestpackItems items, UUID texturePack) {
        this.chests = chests;
        this.items = items;
        this.texturePack = texturePack;
    }

    void showAll() {
        Bukkit.getWorlds().forEach(world -> world.getEntitiesByClass(AbstractHorse.class).forEach(this::show));
    }

    void removeAll() {
        models.values().forEach(AnimalChestModel::restore);
        models.clear();
    }

    /** Also after its size changed. */
    void show(AbstractHorse animal) {
        if (chests.hasModel(animal)) {
            models.computeIfAbsent(animal, added -> new AnimalChestModel(((CraftAbstractHorse) animal).getHandle(), playersWithTextures))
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

    @EventHandler
    public void onTexturePack(PlayerResourcePackStatusEvent event) {
        if (event.getID().equals(texturePack) && event.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            playersWithTextures.add(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        playersWithTextures.remove(event.getPlayer().getUniqueId());
    }

    /** Also when cancelled, because the server then sends everything about the animal again. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onUse(PlayerInteractEntityEvent event) {
        AnimalChestModel model = models.get(event.getRightClicked());
        if (model == null || !model.showWoodenChestAgain(((CraftPlayer) event.getPlayer()).getHandle().connection)) {
            return;
        }
        if (event.getPlayer().getInventory().getItem(event.getHand()).getType() == Material.CHEST) {
            // Their client believes there is no chest yet, and that this one was just put on.
            event.getPlayer().updateInventory();
        }
    }

    /** After the server has sent the movement of this tick. */
    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        models.values().forEach(AnimalChestModel::update);
    }
}
