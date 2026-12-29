package fenix.chestpack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.Plugin;

/** Each larger storage is the previous one surrounded by the material of the next. */
final class TierRecipes {
    static final String BUNDLE = "bundle";
    private static final String PREFIX = "larger_";
    private static final String FROM_CHEST = "_from_chest";

    private TierRecipes() {
    }

    static void register(Plugin plugin, ChestpackItems items) {
        for (StorageKind kind : StorageKind.values()) {
            register(plugin, items, kind);
        }
        Tag.ITEMS_CHEST_BOATS.getValues().forEach(boat -> registerBoat(plugin, items, boat));
        for (ChestTier tier : ChestTier.values()) {
            // Bundles differ by contents and colour, so BundleListener checks them.
            surround(key(plugin, BUNDLE, tier), tier, new RecipeChoice.MaterialChoice(Tag.ITEMS_BUNDLES),
                TierBundles.withTier(new ItemStack(Material.BUNDLE), tier));
        }
    }

    private static void registerBoat(Plugin plugin, ChestpackItems items, Material boat) {
        ItemStack previous = new ItemStack(boat);
        Material withoutChest = Material.valueOf(boat.name().replace("_CHEST_", "_"));
        for (ChestTier tier : ChestTier.values()) {
            ItemStack result = items.createTierBoat(boat, tier);
            NamespacedKey key = key(plugin, boat.getKey().getKey(), tier);
            surround(key, tier, new RecipeChoice.ExactChoice(previous), result);
            ShapelessRecipe withChest = new ShapelessRecipe(fromChest(key), result);
            withChest.addIngredient(withoutChest);
            withChest.addIngredient(new RecipeChoice.ExactChoice(items.createTierBlock(StorageKind.CHEST, tier)));
            Bukkit.addRecipe(withChest);
            previous = result;
        }
    }

    private static void register(Plugin plugin, ChestpackItems items, StorageKind kind) {
        ItemStack previous = new ItemStack(kind.material);
        for (ChestTier tier : ChestTier.values()) {
            ItemStack result = items.createTierBlock(kind, tier);
            // Exact, so that a full backpack or a block of another size is never consumed.
            // Shulker boxes differ by contents and colour, so ShulkerListener checks them instead.
            surround(key(plugin, kind.id, tier), tier, kind == StorageKind.SHULKER_BOX
                ? new RecipeChoice.MaterialChoice(Tag.SHULKER_BOXES) : new RecipeChoice.ExactChoice(previous), result);
            previous = result;
        }
    }

    private static void surround(NamespacedKey key, ChestTier tier, RecipeChoice center, ItemStack result) {
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape("MMM", "MCM", "MMM");
        recipe.setIngredient('M', tier.material);
        recipe.setIngredient('C', center);
        Bukkit.addRecipe(recipe);
    }

    static void unregister(Plugin plugin) {
        keys(plugin).forEach(Bukkit::removeRecipe);
    }

    static void discover(Plugin plugin, Player player) {
        player.discoverRecipes(keys(plugin));
    }

    static boolean isOurs(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getNamespace().equals("chestpackfenix")
            && keyed.getKey().getKey().startsWith(PREFIX);
    }

    /** The size this recipe makes, if it is one of ours for that kind of storage. */
    static Optional<ChestTier> tierMadeBy(NamespacedKey recipe, String kind) {
        String prefix = PREFIX + kind + "_";
        return recipe.getNamespace().equals("chestpackfenix") && recipe.getKey().startsWith(prefix)
            ? ChestTier.byId(recipe.getKey().substring(prefix.length())) : Optional.empty();
    }

    private static List<NamespacedKey> keys(Plugin plugin) {
        List<NamespacedKey> keys = new ArrayList<>();
        for (ChestTier tier : ChestTier.values()) {
            keys.add(key(plugin, BUNDLE, tier));
            for (StorageKind kind : StorageKind.values()) {
                keys.add(key(plugin, kind.id, tier));
            }
            for (Material boat : Tag.ITEMS_CHEST_BOATS.getValues()) {
                NamespacedKey key = key(plugin, boat.getKey().getKey(), tier);
                keys.add(key);
                keys.add(fromChest(key));
            }
        }
        return keys;
    }

    private static NamespacedKey fromChest(NamespacedKey key) {
        return new NamespacedKey(key.getNamespace(), key.getKey() + FROM_CHEST);
    }

    private static NamespacedKey key(Plugin plugin, String kind, ChestTier tier) {
        return new NamespacedKey(plugin, PREFIX + kind + "_" + tier.id);
    }
}
