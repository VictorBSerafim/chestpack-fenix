package fenix.chestpack;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.PlayerInventory;

/** Opens the larger ender chests, since vanilla always shows 27 slots, and gives them back when broken. */
final class EnderChestListener implements Listener {
    private final ChestpackItems items;

    EnderChestListener(ChestpackItems items) {
        this.items = items;
    }

    /** After {@link TierListener}, which cancels the click when it is an upgrade. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onUse(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        Player player = event.getPlayer();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.useInteractedBlock() == Event.Result.DENY
            || player.getGameMode() == GameMode.SPECTATOR || usesItemInstead(player)
            || !(blockEntityAt(block) instanceof TierEnderChestEntity chest)) {
            return;
        }
        event.setCancelled(true);
        open(((CraftPlayer) player).getHandle(), chest);
    }

    /** As in vanilla, sneaking with something in either hand uses that instead of the block. */
    private static boolean usesItemInstead(Player player) {
        PlayerInventory inventory = player.getInventory();
        return player.isSneaking() && !(inventory.getItemInMainHand().isEmpty() && inventory.getItemInOffHand().isEmpty());
    }

    /** The same steps as the vanilla block, with a larger menu. */
    private static void open(ServerPlayer player, TierEnderChestEntity chest) {
        ServerLevel level = player.serverLevel();
        BlockPos above = chest.getBlockPos().above();
        if (level.getBlockState(above).isRedstoneConductor(level, above)) {
            return;
        }
        player.getEnderChestInventory().setActiveChest(chest);
        player.openMenu(new SimpleMenuProvider(
            (syncId, inventory, viewer) -> chest.tier().createMenu(syncId, inventory, new EnderStorage(player, chest.tier())),
            Component.literal(StorageKind.ENDER_CHEST.nameOf(chest.tier()))));
        player.awardStat(Stats.OPEN_ENDERCHEST);
        PiglinAi.angerNearbyPiglins(level, player, true);
    }

    /** Vanilla would leave eight obsidian, or nothing at all without a pickaxe. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (blockEntityAt(event.getBlock()) instanceof TierEnderChestEntity chest) {
            event.setDropItems(false);
            if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
                event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(),
                    items.createTierBlock(StorageKind.ENDER_CHEST, chest.tier()));
            }
        }
    }

    private static Object blockEntityAt(Block block) {
        return ((CraftWorld) block.getWorld()).getHandle().getBlockEntity(((CraftBlock) block).getPosition());
    }
}
