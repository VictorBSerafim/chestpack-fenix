package fenix.chestpack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.ChestBoat;
import org.bukkit.entity.ChestedHorse;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Llama;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.AbstractHorseInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** Larger chests on boats, donkeys, mules and llamas. */
final class VehicleListener implements Listener {
    private final Plugin plugin;
    private final ChestpackItems items;
    /** Only those someone is looking into. */
    private final Map<UUID, AnimalStorage> openStorages = new HashMap<>();
    /** Only set while that screen is being opened. */
    private Player openingSaddleScreen;

    VehicleListener(Plugin plugin, ChestpackItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onUse(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItem(event.getHand());
        if (event.getRightClicked() instanceof ChestBoat boat) {
            BoatChest larger = TierBoats.of(boat);
            if (BoatChest.isLarger(larger) && event.getHand() == EquipmentSlot.OFF_HAND) {
                // Clients see a boat without a chest, where sneaking does nothing, so they also try the other hand.
                event.setCancelled(true);
            } else if (larger != null && isPaying(player, held, larger.tier())) {
                event.setCancelled(true);
                ChestTier next = ChestTier.after(larger.tier()).orElseThrow();
                if (Upgrade.pay(player, held, next)) {
                    larger.upgrade(next);
                    Upgrade.announce(player, boat.getLocation(), StorageKind.CHEST, next);
                }
            }
        } else if (event.getRightClicked() instanceof ChestedHorse animal) {
            if (items.mustStayWhole(held)) {
                // Vanilla would turn it into a normal chest.
                event.setCancelled(true);
                equip(player, animal, held);
            } else if (animal.isCarryingChest() && animal.isTamed() && isPaying(player, held, tierOf(animal))) {
                event.setCancelled(true);
                ChestTier next = ChestTier.after(tierOf(animal)).orElseThrow();
                if (Upgrade.pay(player, held, next)) {
                    closeStorage(animal);
                    setTier(animal, next);
                    Upgrade.announce(player, animal.getLocation(), StorageKind.CHEST, next);
                }
            }
        }
    }

    /** For the same reason they also use what they hold, such as food or another boat. */
    @EventHandler(priority = EventPriority.LOW)
    public void onUseItem(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_AIR
            && event.getPlayer().getOpenInventory().getTopInventory().getHolder(false) instanceof ChestBoat) {
            event.setCancelled(true);
        }
    }

    private static boolean isPaying(Player player, ItemStack held, ChestTier current) {
        return player.isSneaking() && ChestTier.after(current).filter(next -> next.material == held.getType()).isPresent();
    }

    private ChestTier tierOf(ChestedHorse animal) {
        return Optional.ofNullable(animal.getPersistentDataContainer().get(items.tierKey(), PersistentDataType.STRING))
            .flatMap(ChestTier::byId).orElse(null);
    }

    private void setTier(ChestedHorse animal, ChestTier tier) {
        animal.getPersistentDataContainer().set(items.tierKey(), PersistentDataType.STRING, tier.id);
    }

    private void equip(Player player, ChestedHorse animal, ItemStack chest) {
        Optional<ChestTier> tier = items.tierOf(chest);
        if (tier.isEmpty() || items.isFull(chest) || chest.getType() != Material.CHEST
            || animal.isCarryingChest() || !animal.isTamed() || !animal.isAdult() || !animal.getPassengers().isEmpty()) {
            return;
        }
        animal.setCarryingChest(true);
        setTier(animal, tier.get());
        if (player.getGameMode() != GameMode.CREATIVE) {
            chest.subtract();
        }
        animal.getWorld().playSound(animal, animal instanceof Llama ? Sound.ENTITY_LLAMA_CHEST : Sound.ENTITY_DONKEY_CHEST,
            SoundCategory.NEUTRAL, 1, 1);
    }

    /** Sneaking next to the animal, or with the inventory key while riding it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getInventory() instanceof AbstractHorseInventory && event.getInventory().getHolder() instanceof ChestedHorse animal
            && event.getPlayer() instanceof Player player && animal.isCarryingChest() && tierOf(animal) != null
            && !player.equals(openingSaddleScreen)) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () -> open(player, animal));
        }
    }

    /** The vanilla screen is the only one with the saddle or the carpet. A click outside the chest with nothing on the cursor opens it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClickOutside(InventoryClickEvent event) {
        if (event.getSlotType() == InventoryType.SlotType.OUTSIDE && event.getCursor().isEmpty()
            && event.getView().getTopInventory().getHolder(false) instanceof ChestedHorse animal
            && !(event.getView().getTopInventory() instanceof AbstractHorseInventory) && event.getWhoClicked() instanceof Player player) {
            Bukkit.getScheduler().runTask(plugin, () -> openSaddleScreen(player, animal));
        }
    }

    private void openSaddleScreen(Player player, ChestedHorse animal) {
        // They may have closed the chest in the meantime.
        if (!animal.isValid() || player.getOpenInventory().getTopInventory().getHolder(false) != animal) {
            return;
        }
        openingSaddleScreen = player;
        try {
            handle(animal).openCustomInventoryScreen(((CraftPlayer) player).getHandle());
        } finally {
            openingSaddleScreen = null;
        }
    }

    private void open(Player player, ChestedHorse animal) {
        ChestTier tier = tierOf(animal);
        if (tier == null || !player.isOnline() || player.isDead() || !animal.isValid()) {
            return;
        }
        openStorages.values().removeIf(storage -> storage.getViewers().isEmpty());
        AbstractChestedHorse handle = handle(animal);
        AnimalStorage storage = openStorages.get(animal.getUniqueId());
        if (storage == null || !storage.isCurrent(handle)) {
            storage = new AnimalStorage(handle, tier);
            openStorages.put(animal.getUniqueId(), storage);
        }
        AnimalStorage shown = storage;
        ((CraftPlayer) player).getHandle().openMenu(new SimpleMenuProvider(
            (syncId, inventory, viewer) -> tier.createMenu(syncId, inventory, shown),
            Component.literal(StorageKind.CHEST.nameOf(tier))));
    }

    private void closeStorage(ChestedHorse animal) {
        AnimalStorage storage = openStorages.remove(animal.getUniqueId());
        if (storage != null) {
            List.copyOf(storage.getViewers()).forEach(HumanEntity::closeInventory);
        }
    }

    /** Vanilla drops what it knows about and a normal chest. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof ChestedHorse animal) || tierOf(animal) == null) {
            return;
        }
        ChestTier tier = tierOf(animal);
        closeStorage(animal);
        List<ItemStack> drops = event.getDrops();
        ItemStack normalChest = new ItemStack(Material.CHEST);
        int chest = drops.lastIndexOf(normalChest);
        if (chest >= 0) {
            drops.set(chest, items.createTierBlock(StorageKind.CHEST, tier));
        }
        new AnimalStorage(handle(animal), tier).extraItems().forEach(item -> drops.add(CraftItemStack.asBukkitCopy(item)));
    }

    private static AbstractChestedHorse handle(ChestedHorse animal) {
        return (AbstractChestedHorse) ((CraftEntity) animal).getHandle();
    }
}
