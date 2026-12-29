package fenix.chestpack;

import io.papermc.paper.adventure.PaperAdventure;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.apache.commons.lang3.math.Fraction;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Bundles that hold two, three or four packs. Vanilla reads and keeps such contents, but refuses to add to them and
 * draws them as full after the first pack, so the text of the item tells how much really fits.
 */
final class TierBundles {
    private static final int UNITS_PER_PACK = 64;

    private TierBundles() {
    }

    static boolean isBundle(org.bukkit.inventory.ItemStack item) {
        return item != null && Tag.ITEMS_BUNDLES.isTagged(item.getType());
    }

    static Optional<ChestTier> tierOf(org.bukkit.inventory.ItemStack item) {
        return isBundle(item) ? Optional.ofNullable(item.getPersistentDataContainer().get(key(), PersistentDataType.STRING))
            .flatMap(ChestTier::byId) : Optional.empty();
    }

    private static NamespacedKey key() {
        return NamespacedKey.fromString(TierBlock.TIER_KEY);
    }

    /** Larger ones with items are treated like shulker boxes with items. */
    static boolean isLargerWithItems(org.bukkit.inventory.ItemStack item) {
        return tierOf(item).isPresent() && !contents(CraftItemStack.asNMSCopy(item)).isEmpty();
    }

    /** The same bundle, with its colour, name and contents, in another size. */
    static org.bukkit.inventory.ItemStack withTier(org.bukkit.inventory.ItemStack bundle, ChestTier tier) {
        ItemStack larger = CraftItemStack.asNMSCopy(bundle);
        larger.setCount(1);
        org.bukkit.inventory.ItemStack mirror = CraftItemStack.asCraftMirror(larger);
        BundleContents contents = contents(larger);
        mirror.editMeta(meta -> {
            meta.getPersistentDataContainer().set(key(), PersistentDataType.STRING, tier.id);
            meta.itemName(Component.text("Trouxa de " + tier.displayName));
            CustomModelDataComponent model = meta.getCustomModelDataComponent();
            model.setStrings(List.of(tier.id));
            meta.setCustomModelDataComponent(model);
        });
        setContents(larger, tier, contents);
        return mirror;
    }

    static BundleContents contents(ItemStack bundle) {
        return bundle.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
    }

    static void setContents(ItemStack bundle, ChestTier tier, BundleContents contents) {
        bundle.set(DataComponents.BUNDLE_CONTENTS, contents);
        int used = contents.weight().multiplyBy(Fraction.getFraction(UNITS_PER_PACK, 1)).intValue();
        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
        ChestpackItems.grayLines(List.of("- Cabem " + tier.bundlePacks() + " packs",
                "- Uso: " + used + " de " + tier.bundlePacks() * UNITS_PER_PACK))
            .forEach(line -> lines.add(PaperAdventure.asVanilla(line)));
        bundle.set(DataComponents.LORE, new ItemLore(lines));
    }

    /** How many of the item still fit. */
    static int room(ItemStack bundle, ChestTier tier, ItemStack item) {
        if (item.isEmpty() || !BundleContents.canItemBeInBundle(item)) {
            return 0;
        }
        Fraction free = Fraction.getFraction(tier.bundlePacks(), 1).subtract(contents(bundle).weight());
        Fraction each = new BundleContents(List.of(item.copyWithCount(1))).weight();
        return Math.clamp(free.divideBy(each).intValue(), 0, item.getCount());
    }

    /** Vanilla would pile more than a full stack into one entry, which can't be saved. The item is left as it was. */
    static void insert(ItemStack bundle, ChestTier tier, ItemStack item) {
        List<ItemStack> stacks = new ArrayList<>();
        contents(bundle).itemsCopy().forEach(stacks::add);
        int left = item.getCount();
        for (int index = 0; index < stacks.size() && left > 0; index++) {
            ItemStack stack = stacks.get(index);
            int moved = Math.min(left, stack.getMaxStackSize() - stack.getCount());
            if (moved > 0 && ItemStack.isSameItemSameComponents(stack, item)) {
                stack.grow(moved);
                left -= moved;
                stacks.addFirst(stacks.remove(index));
            }
        }
        while (left > 0) {
            int moved = Math.min(left, item.getMaxStackSize());
            stacks.addFirst(item.copyWithCount(moved));
            left -= moved;
        }
        setContents(bundle, tier, new BundleContents(stacks));
    }

    /** The selected stack, or the one added last. Empty when there is none. */
    static ItemStack takeOne(ItemStack bundle, ChestTier tier) {
        BundleContents.Mutable contents = new BundleContents.Mutable(contents(bundle));
        ItemStack taken = contents.removeOne();
        if (taken == null) {
            return ItemStack.EMPTY;
        }
        setContents(bundle, tier, contents.toImmutable());
        return taken;
    }

    static Optional<ChestTier> tierOf(ItemStack item) {
        CustomData data = item.get(DataComponents.CUSTOM_DATA);
        return item.isEmpty() || data == null ? Optional.empty() : tierOf(CraftItemStack.asCraftMirror(item));
    }
}
