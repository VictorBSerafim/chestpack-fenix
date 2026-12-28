package fenix.chestpack;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

/** Each larger chest is the previous one surrounded by the material of the next. */
final class TierRecipes {
    private static final String PREFIX = "larger_chest_";

    private TierRecipes() {
    }

    static void register(Plugin plugin, ChestpackItems items) {
        ItemStack previous = new ItemStack(Material.CHEST);
        for (ChestTier tier : ChestTier.values()) {
            ItemStack result = items.createTierChest(tier);
            ShapedRecipe recipe = new ShapedRecipe(key(plugin, tier), result);
            recipe.shape("MMM", "MCM", "MMM");
            recipe.setIngredient('M', tier.material);
            // Exact, so that a full backpack or a chest of another size is never consumed.
            recipe.setIngredient('C', new RecipeChoice.ExactChoice(previous));
            Bukkit.addRecipe(recipe);
            previous = result;
        }
    }

    static void unregister(Plugin plugin) {
        for (ChestTier tier : ChestTier.values()) {
            Bukkit.removeRecipe(key(plugin, tier));
        }
    }

    static void discover(Plugin plugin, Player player) {
        for (ChestTier tier : ChestTier.values()) {
            player.discoverRecipe(key(plugin, tier));
        }
    }

    static boolean isOurs(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getNamespace().equals("chestpackfenix")
            && keyed.getKey().getKey().startsWith(PREFIX);
    }

    private static NamespacedKey key(Plugin plugin, ChestTier tier) {
        return new NamespacedKey(plugin, PREFIX + tier.id);
    }
}
