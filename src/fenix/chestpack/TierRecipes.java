package fenix.chestpack;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

/** Each larger block is the previous one surrounded by the material of the next. */
final class TierRecipes {
    private static final String PREFIX = "larger_";

    private TierRecipes() {
    }

    static void register(Plugin plugin, ChestpackItems items) {
        for (StorageKind kind : StorageKind.values()) {
            register(plugin, items, kind);
        }
    }

    private static void register(Plugin plugin, ChestpackItems items, StorageKind kind) {
        ItemStack previous = new ItemStack(kind.material);
        for (ChestTier tier : ChestTier.values()) {
            ItemStack result = items.createTierBlock(kind, tier);
            ShapedRecipe recipe = new ShapedRecipe(key(plugin, kind, tier), result);
            recipe.shape("MMM", "MCM", "MMM");
            recipe.setIngredient('M', tier.material);
            // Exact, so that a full backpack or a block of another size is never consumed.
            // Shulker boxes differ by contents and colour, so ShulkerListener checks them instead.
            recipe.setIngredient('C', kind == StorageKind.SHULKER_BOX
                ? new RecipeChoice.MaterialChoice(Tag.SHULKER_BOXES) : new RecipeChoice.ExactChoice(previous));
            Bukkit.addRecipe(recipe);
            previous = result;
        }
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

    /** The size of the shulker box this recipe makes, if it is one of ours. */
    static Optional<ChestTier> shulkerTier(NamespacedKey recipe) {
        String prefix = PREFIX + StorageKind.SHULKER_BOX.id + "_";
        return recipe.getNamespace().equals("chestpackfenix") && recipe.getKey().startsWith(prefix)
            ? ChestTier.byId(recipe.getKey().substring(prefix.length())) : Optional.empty();
    }

    private static List<NamespacedKey> keys(Plugin plugin) {
        return Arrays.stream(StorageKind.values())
            .flatMap(kind -> Arrays.stream(ChestTier.values()).map(tier -> key(plugin, kind, tier))).toList();
    }

    private static NamespacedKey key(Plugin plugin, StorageKind kind, ChestTier tier) {
        return new NamespacedKey(plugin, PREFIX + kind.id + "_" + tier.id);
    }
}
