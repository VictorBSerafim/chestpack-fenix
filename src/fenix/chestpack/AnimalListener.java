package fenix.chestpack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.craftbukkit.entity.CraftAbstractHorse;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.ChestedHorse;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Llama;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.AbstractHorseInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Larger chests on donkeys, mules and llamas, and every chest on horses and camels. */
final class AnimalListener implements Listener {
    private final Plugin plugin;
    private final ChestpackItems items;
    private final AnimalChest chests;
    private final AnimalChestModels models;
    /** Only those someone is looking into. */
    private final Map<UUID, AnimalStorage> openStorages = new HashMap<>();
    /** Only set while we open the game's own screen for them. */
    private Player openingOwnScreen;

    AnimalListener(Plugin plugin, ChestpackItems items, AnimalChest chests, AnimalChestModels models) {
        this.plugin = plugin;
        this.items = items;
        this.chests = chests;
        this.models = models;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onUse(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof AbstractHorse animal) || !AnimalChest.isCarrier(animal)) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItem(event.getHand());
        if (chests.isPresent(animal) && animal.isTamed() && Upgrade.isPaying(player, held, chests.tierOf(animal))) {
            event.setCancelled(true);
            ChestTier next = ChestTier.after(chests.tierOf(animal)).orElseThrow();
            if (Upgrade.pay(player, held, next)) {
                closeStorage(animal);
                chests.put(animal, next);
                models.show(animal);
                Upgrade.announce(player, animal.getLocation(), StorageKind.CHEST, next);
            }
        } else if (isChestFor(animal, held) && mayEquip(animal)) {
            event.setCancelled(true);
            equip(player, animal, held);
        } else if (animal instanceof ChestedHorse && items.mustStayWhole(held)) {
            // Vanilla would turn it into a normal chest.
            event.setCancelled(true);
        }
    }

    /** Normal chests on donkeys, mules and llamas are left to vanilla. */
    private boolean isChestFor(AbstractHorse animal, ItemStack held) {
        return held.getType() == Material.CHEST && !items.isFull(held)
            && (items.tierOf(held).isPresent() || AnimalChest.isOnlyOurs(animal) && !items.isFromAnotherPlugin(held));
    }

    private boolean mayEquip(AbstractHorse animal) {
        return !chests.isPresent(animal) && animal.isTamed() && animal.isAdult() && animal.getPassengers().isEmpty();
    }

    private void equip(Player player, AbstractHorse animal, ItemStack chest) {
        chests.put(animal, items.tierOf(chest).orElse(null));
        models.show(animal);
        if (player.getGameMode() != GameMode.CREATIVE) {
            chest.subtract();
        }
        animal.getWorld().playSound(animal, animal instanceof Llama ? Sound.ENTITY_LLAMA_CHEST : Sound.ENTITY_DONKEY_CHEST,
            SoundCategory.NEUTRAL, 1, 1);
    }

    /** Sneaking next to the animal, or with the inventory key while riding it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getInventory() instanceof AbstractHorseInventory && event.getInventory().getHolder() instanceof AbstractHorse animal
            && event.getPlayer() instanceof Player player && chests.isOurs(animal) && !player.equals(openingOwnScreen)) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () -> open(player, animal));
        }
    }

    /** The game's own screen is the only one with the saddle or the carpet. A click outside the chest with nothing on the cursor opens it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClickOutside(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (event.getSlotType() == InventoryType.SlotType.OUTSIDE && event.getCursor().isEmpty()
            && top.getHolder(false) instanceof AbstractHorse animal
            && !(top instanceof AbstractHorseInventory) && event.getWhoClicked() instanceof Player player) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                // They may have closed the chest in the meantime.
                if (animal.isValid() && player.getOpenInventory().getTopInventory().getHolder(false) == animal) {
                    openOwnScreen(player, animal, null);
                }
            });
        }
    }

    private void openOwnScreen(Player player, AbstractHorse animal, AnimalStorage chest) {
        openingOwnScreen = player;
        try {
            AnimalScreen.open(handle(player), handle(animal), chest);
        } finally {
            openingOwnScreen = null;
        }
    }

    private void open(Player player, AbstractHorse animal) {
        if (!chests.isOurs(animal) || !player.isOnline() || player.isDead() || !animal.isValid()) {
            return;
        }
        ChestTier tier = chests.tierOf(animal);
        AnimalStorage storage = storageOf(animal, tier);
        if (tier == null) {
            openOwnScreen(player, animal, storage);
        } else {
            handle(player).openMenu(new SimpleMenuProvider(
                (syncId, inventory, viewer) -> tier.createMenu(syncId, inventory, storage),
                Component.literal(StorageKind.CHEST.nameOf(tier))));
        }
    }

    private AnimalStorage storageOf(AbstractHorse animal, ChestTier tier) {
        openStorages.values().removeIf(storage -> storage.getViewers().isEmpty());
        AnimalStorage storage = openStorages.get(animal.getUniqueId());
        if (storage == null || !storage.isCurrent(handle(animal))) {
            storage = new AnimalStorage(handle(animal), tier);
            openStorages.put(animal.getUniqueId(), storage);
        }
        return storage;
    }

    private void closeStorage(AbstractHorse animal) {
        AnimalStorage storage = openStorages.remove(animal.getUniqueId());
        if (storage != null) {
            List.copyOf(storage.getViewers()).forEach(HumanEntity::closeInventory);
        }
    }

    /** Vanilla drops what it knows about, which for donkeys, mules and llamas includes a normal chest. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof AbstractHorse animal) || !chests.isOurs(animal)) {
            return;
        }
        ChestTier tier = chests.tierOf(animal);
        closeStorage(animal);
        List<ItemStack> drops = event.getDrops();
        if (AnimalChest.isOnlyOurs(animal)) {
            drops.add(chests.createItem(tier));
        } else {
            int chest = drops.lastIndexOf(new ItemStack(Material.CHEST));
            if (chest >= 0) {
                drops.set(chest, chests.createItem(tier));
            }
        }
        new AnimalStorage(handle(animal), tier).extraItems().forEach(item -> drops.add(CraftItemStack.asBukkitCopy(item)));
    }

    private static net.minecraft.world.entity.animal.horse.AbstractHorse handle(AbstractHorse animal) {
        return ((CraftAbstractHorse) animal).getHandle();
    }

    private static ServerPlayer handle(Player player) {
        return ((CraftPlayer) player).getHandle();
    }
}
