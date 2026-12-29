package fenix.chestpack;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Crafter;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Recipe;
import org.bukkit.plugin.Plugin;

/** Crafting the larger bundles, and the clicks of a vanilla bundle with their own limit. */
final class BundleListener implements Listener {
    private static final int CENTER = 4;

    private final Plugin plugin;
    private final ChestpackItems items;

    BundleListener(Plugin plugin, ChestpackItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    /** After {@link CarryLimit}, which refuses full backpacks. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        boolean left = event.getClick() == ClickType.LEFT;
        if (!left && event.getClick() != ClickType.RIGHT || event.getClickedInventory() == null
            || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ServerPlayer handle = ((CraftPlayer) player).getHandle();
        Slot slot = handle.containerMenu.getSlot(event.getRawSlot());
        ItemStack cursor = handle.containerMenu.getCarried();
        ItemStack inSlot = slot.getItem();
        Optional<ChestTier> held = TierBundles.tierOf(cursor);
        Optional<ChestTier> clicked = TierBundles.tierOf(inSlot);
        if (held.isPresent() && left && !inSlot.isEmpty()) {
            collect(handle, cursor, held.get(), slot);
        } else if (held.isPresent() && !left && inSlot.isEmpty()) {
            place(handle, cursor, held.get(), slot);
        } else if (clicked.isPresent() && left && !cursor.isEmpty() && !(cursor.getItem() instanceof BundleItem)) {
            if (CarryLimit.isShulkerBox(event.getClickedInventory())) {
                ChestpackListener.refuse(player, CarryLimit.BUNDLE_MESSAGE);
            } else {
                putInside(handle, slot, clicked.get(), cursor);
            }
        } else if (clicked.isPresent() && !left && cursor.isEmpty()) {
            takeOut(handle, slot, clicked.get());
        } else {
            return;
        }
        event.setCancelled(true);
        // The client has already guessed another result, by the vanilla limit.
        Bukkit.getScheduler().runTask(plugin, player::updateInventory);
    }

    private static void collect(ServerPlayer player, ItemStack bundle, ChestTier tier, Slot slot) {
        int room = TierBundles.room(bundle, tier, slot.getItem());
        boolean guessed = isGuessedByClient(bundle, slot.getItem());
        ItemStack taken = room > 0 ? slot.safeTake(slot.getItem().getCount(), room, player) : ItemStack.EMPTY;
        if (!taken.isEmpty()) {
            TierBundles.insert(bundle, tier, taken);
        }
        playInsert(player, !taken.isEmpty(), guessed);
    }

    private static void putInside(ServerPlayer player, Slot slot, ChestTier tier, ItemStack cursor) {
        ItemStack bundle = slot.getItem();
        int room = slot.allowModification(player) ? TierBundles.room(bundle, tier, cursor) : 0;
        boolean guessed = isGuessedByClient(bundle, cursor);
        if (room > 0) {
            TierBundles.insert(bundle, tier, cursor.split(room));
            slot.setChanged();
        }
        playInsert(player, room > 0, guessed);
    }

    private static void place(ServerPlayer player, ItemStack bundle, ChestTier tier, Slot slot) {
        ItemStack taken = TierBundles.takeOne(bundle, tier);
        if (!taken.isEmpty()) {
            ItemStack rest = slot.safeInsert(taken);
            if (!rest.isEmpty()) {
                TierBundles.insert(bundle, tier, rest);
            }
        }
    }

    private static void takeOut(ServerPlayer player, Slot slot, ChestTier tier) {
        if (slot.allowModification(player)) {
            ItemStack taken = TierBundles.takeOne(slot.getItem(), tier);
            if (!taken.isEmpty()) {
                player.containerMenu.setCarried(taken);
                slot.setChanged();
            }
        }
    }

    /** Clients play the sounds of the vanilla rules by themselves. */
    private static boolean isGuessedByClient(ItemStack bundle, ItemStack item) {
        return TierBundles.contents(bundle).getMaxAmountToAdd(item) > 0;
    }

    private static void playInsert(ServerPlayer player, boolean inserted, boolean guessed) {
        if (inserted != guessed) {
            SoundEvent sound = inserted ? SoundEvents.BUNDLE_INSERT : SoundEvents.BUNDLE_INSERT_FAIL;
            player.playNotifySound(sound, SoundSource.PLAYERS, 0.8f, 1);
        }
    }

    /** Using a bundle throws its items out one by one without telling anyone, so its text is written again. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (TierBundles.tierOf(player.getActiveItem()).isPresent()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (EquipmentSlot hand : new EquipmentSlot[] {EquipmentSlot.HAND, EquipmentSlot.OFF_HAND}) {
                    ItemStack bundle = ((CraftPlayer) player).getHandle().getItemInHand(
                        hand == EquipmentSlot.HAND ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND);
                    TierBundles.tierOf(bundle).ifPresent(tier -> TierBundles.setContents(bundle, tier, TierBundles.contents(bundle)));
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent event) {
        org.bukkit.inventory.ItemStack[] matrix = event.getInventory().getMatrix();
        tierMadeBy(event.getRecipe()).ifPresent(tier ->
            event.getInventory().setResult(matrix.length > CENTER ? upgrade(matrix[CENTER], tier).orElse(null) : null));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        tierMadeBy(event.getRecipe()).ifPresent(tier -> {
            Optional<org.bukkit.inventory.ItemStack> result = event.getBlock().getState(false) instanceof Crafter crafter
                ? upgrade(crafter.getInventory().getItem(CENTER), tier) : Optional.empty();
            result.ifPresentOrElse(event::setResult, () -> event.setCancelled(true));
        });
    }

    private static Optional<ChestTier> tierMadeBy(Recipe recipe) {
        return recipe instanceof org.bukkit.Keyed keyed ? tierMadeBy(keyed.getKey()) : Optional.empty();
    }

    private static Optional<ChestTier> tierMadeBy(NamespacedKey recipe) {
        return TierRecipes.tierMadeBy(recipe, TierRecipes.BUNDLE);
    }

    private Optional<org.bukkit.inventory.ItemStack> upgrade(org.bukkit.inventory.ItemStack bundle, ChestTier tier) {
        boolean fits = TierBundles.isBundle(bundle) && !items.isFromAnotherPlugin(bundle)
            && ChestTier.after(TierBundles.tierOf(bundle).orElse(null)).equals(Optional.of(tier));
        return fits ? Optional.of(TierBundles.withTier(bundle, tier)) : Optional.empty();
    }
}
