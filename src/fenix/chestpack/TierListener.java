package fenix.chestpack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Placing, upgrading and breaking the larger chests. */
final class TierListener implements Listener {
    private final Plugin plugin;
    private final ChestpackItems items;
    private final TierChests chests;
    private final RegionAccess regions;

    TierListener(Plugin plugin, ChestpackItems items, TierChests chests, RegionAccess regions) {
        this.plugin = plugin;
        this.items = items;
        this.chests = chests;
        this.regions = regions;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        chests.attachAll(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        chests.forgetAll(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (!event.canBuild() || !(block.getBlockData() instanceof Chest data)) {
            return;
        }
        boolean larger = items.tierOf(event.getItemInHand()).isPresent();
        if (data.getType() != Chest.Type.SINGLE
            && (larger || TierChests.tierAt(TierChests.partnerOf(block, data)).isPresent())) {
            TierChests.separate(block);
        }
        if (larger) {
            // During the event the block is still provisional.
            Bukkit.getScheduler().runTask(plugin, () -> {
                chests.attach(block);
                chests.refreshModels();
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUpgrade(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        Player player = event.getPlayer();
        ItemStack payment = event.getItem();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || !player.isSneaking()
            || block == null || block.getType() != Material.CHEST || payment == null
            || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Optional<ChestTier> next = ChestTier.after(TierChests.tierAt(block).orElse(null));
        if (next.isEmpty() || payment.getType() != next.get().material) {
            return;
        }
        ChestTier tier = next.get();
        event.setCancelled(true);
        if (((Chest) block.getBlockData()).getType() != Chest.Type.SINGLE) {
            ChestpackListener.refuse(player, "Separe o baú duplo antes de melhorar.");
        } else if (ChestpackListener.isWorldLoot((Container) block.getState(false))) {
            ChestpackListener.refuse(player, "Este baú é de todos: baús de tesouro não podem ser melhorados.");
        } else if (!regions.mayTake(player, block)) {
            ChestpackListener.refuse(player, "Terreno protegido: você não pode melhorar este baú.");
        } else if (player.getGameMode() != GameMode.CREATIVE && payment.getAmount() < ChestTier.UPGRADE_COST) {
            ChestpackListener.refuse(player, "Você precisa de " + ChestTier.UPGRADE_COST + " " + tier.materialName + " na mão.");
        } else {
            if (player.getGameMode() != GameMode.CREATIVE) {
                payment.subtract(ChestTier.UPGRADE_COST);
            }
            chests.upgrade(block, tier);
            block.getWorld().playSound(block.getLocation().toCenterLocation(),
                Sound.BLOCK_SMITHING_TABLE_USE, SoundCategory.BLOCKS, 1, 1);
            player.sendActionBar(Component.text(tier.displayName + ": " + tier.slots() + " espaços", NamedTextColor.GREEN));
        }
    }

    /** Vanilla drops a normal chest item, which comes after the contents. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        if (!(event.getBlockState() instanceof org.bukkit.block.Chest chest)) {
            return;
        }
        items.tierOf(chest).ifPresent(tier -> {
            for (Item drop : event.getItems().reversed()) {
                if (drop.getItemStack().getType() == Material.CHEST) {
                    drop.setItemStack(items.createTierChest(tier, chest.customName()));
                    return;
                }
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        blowUp(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        blowUp(event.blockList());
    }

    /** Explosions have no drop event, so the larger chests are broken here instead. */
    private void blowUp(List<Block> blocks) {
        for (Block block : new ArrayList<>(blocks)) {
            TierChests.tierAt(block).ifPresent(tier -> {
                blocks.remove(block);
                org.bukkit.block.Chest chest = (org.bukkit.block.Chest) block.getState(false);
                Inventory inventory = chest.getBlockInventory();
                List<ItemStack> drops = new ArrayList<>();
                inventory.forEach(stack -> {
                    if (stack != null) {
                        drops.add(stack.clone());
                    }
                });
                drops.add(items.createTierChest(tier, chest.customName()));
                List.copyOf(inventory.getViewers()).forEach(HumanEntity::closeInventory);
                inventory.clear();
                block.setType(Material.AIR);
                drops.forEach(drop -> block.getWorld().dropItemNaturally(block.getLocation().toCenterLocation(), drop));
            });
        }
    }
}
