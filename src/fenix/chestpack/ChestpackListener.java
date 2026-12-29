package fenix.chestpack;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.loot.Lootable;

/** Picks containers up with a left click and swaps the full backpack for an empty one once a placement succeeds. */
final class ChestpackListener implements Listener {
    private static final int OFFHAND_SLOT = 40;
    private static final int COOLDOWN_AFTER_EATING_TICKS = 10;
    private static final String LOOTIN_NAMESPACE = "lootin";
    private static final String LOOTIN_PLACED_BY_PLAYER = "survival-placed";

    private final ChestpackPlugin plugin;
    private final ChestpackItems items;
    private final RegionAccess regions;

    ChestpackListener(ChestpackPlugin plugin, ChestpackItems items, RegionAccess regions) {
        this.plugin = plugin;
        this.items = items;
        this.regions = regions;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.welcome(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHit(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.LEFT_CLICK_BLOCK || event.useInteractedBlock() == Event.Result.DENY
            || block == null || !ChestpackItems.isSupported(block.getType()) || !items.isEmpty(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (block.getState(false) instanceof Container container && isWorldLoot(container)) {
            refuse(player, "Este baú é de todos: a mochila não pode levar baús de tesouro.");
        } else if (!regions.mayTake(player, block)) {
            refuse(player, "Terreno protegido: você não pode levar este baú.");
        } else if (items.countFull(player) >= CarryLimit.MAX_CARRIED) {
            refuse(player, CarryLimit.LIMIT_MESSAGE);
        } else if (block.getState(false) instanceof Container container && holds(container, items::isFull)) {
            refuse(player, "Tire primeiro a mochila cheia que está aí dentro.");
        } else if (block.getState(false) instanceof Container container && holds(container, ChestpackItems::holdsItems)) {
            refuse(player, "Tire primeiro as shulkers e as trouxas maiores com itens. Vazias podem ir.");
        } else {
            pickUp(player, block);
        }
    }

    /** A backpack full of full shulker boxes or larger bundles would be endless room, like the backpacks in {@link CarryLimit}. */
    private static boolean holds(Container container, Predicate<ItemStack> unwanted) {
        Inventory inventory = container instanceof org.bukkit.block.Chest chest ? chest.getBlockInventory() : container.getInventory();
        return Arrays.stream(inventory.getContents()).anyMatch(unwanted);
    }

    private void pickUp(Player player, Block block) {
        // Ender chests hold nothing themselves.
        Container container = block.getState(false) instanceof Container found ? found : null;
        if (container != null) {
            // Anyone still looking inside could otherwise take items that are already in the backpack.
            List.copyOf(container.getInventory().getViewers()).forEach(HumanEntity::closeInventory);
        }
        ItemStack full = items.createFull((TileState) block.getState());
        if (container instanceof org.bukkit.block.Chest chest) {
            chest.getBlockInventory().clear();
        } else if (container != null) {
            container.getInventory().clear();
        }
        block.setType(Material.AIR);
        // Straight to the back. Whatever was in the off hand takes the place of the empty backpack.
        PlayerInventory inventory = player.getInventory();
        inventory.setItemInMainHand(inventory.getItemInOffHand());
        inventory.setItemInOffHand(full);

        Location center = block.getLocation().toCenterLocation();
        World world = block.getWorld();
        world.spawnParticle(Particle.POOF, center, 2, 0.2, 0.1, 0.2, 0);
        world.playSound(center, Sound.BLOCK_BARREL_CLOSE, SoundCategory.BLOCKS, 1, 1);
        world.playSound(center, Sound.BLOCK_VAULT_INSERT_ITEM, SoundCategory.BLOCKS, 0.5f, 1);
    }

    /** Unopened world containers still have a loot table; Lootin leaves its own keys once one has been opened. */
    static boolean isWorldLoot(Container container) {
        return container instanceof Lootable lootable && lootable.hasLootTable()
            || container.getPersistentDataContainer().getKeys().stream().anyMatch(key ->
                key.getNamespace().equals(LOOTIN_NAMESPACE) && !key.getKey().equals(LOOTIN_PLACED_BY_PLAYER));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!event.canBuild() || !items.isFull(event.getItemInHand())) {
            return;
        }
        Player player = event.getPlayer();
        PlayerInventory inventory = player.getInventory();
        int slot = event.getHand() == EquipmentSlot.OFF_HAND ? OFFHAND_SLOT : inventory.getHeldItemSlot();
        // The server takes the placed item out of the hand only after this event.
        Bukkit.getScheduler().runTask(plugin, () -> returnEmpty(player, slot));

        Location center = event.getBlockPlaced().getLocation().toCenterLocation();
        World world = center.getWorld();
        world.spawnParticle(Particle.DUST_PLUME, center, 100, 0.3, 0.1, 0.3, 0);
        world.spawnParticle(Particle.BLOCK_CRUMBLE, center, 50, 0.3, 0.1, 0.3, 0, Material.OAK_PLANKS.createBlockData());
        world.playSound(center, Sound.BLOCK_BONE_BLOCK_PLACE, SoundCategory.BLOCKS, 1, 0.5f);
        world.playSound(center, Sound.BLOCK_VAULT_INSERT_ITEM_FAIL, SoundCategory.BLOCKS, 0.5f, 1);
    }

    private void returnEmpty(Player player, int slot) {
        PlayerInventory inventory = player.getInventory();
        ItemStack current = inventory.getItem(slot);
        // In creative mode the full backpack is still in the hand and would duplicate the contents.
        if (current == null || current.isEmpty() || items.isFull(current)) {
            inventory.setItem(slot, items.createEmpty());
            return;
        }
        inventory.addItem(items.createEmpty()).values()
            .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
    }

    /** Holding the use button a moment too long after eating would put the backpack down. */
    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        ItemStack offhand = event.getPlayer().getInventory().getItemInOffHand();
        if (items.isFull(offhand)) {
            event.getPlayer().setCooldown(offhand.getType(), COOLDOWN_AFTER_EATING_TICKS);
        }
    }

    static void refuse(Player player, String message) {
        player.sendActionBar(Component.text(message, NamedTextColor.RED));
        player.playSound(player, Sound.BLOCK_CHEST_LOCKED, SoundCategory.BLOCKS, 1, 1);
    }
}
