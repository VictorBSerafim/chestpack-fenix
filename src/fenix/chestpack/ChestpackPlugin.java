package fenix.chestpack;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public final class ChestpackPlugin extends JavaPlugin {
    private static final int BURDEN_CHECK_TICKS = 10;

    private ChestpackItems items;
    private Burden burden;
    private NamespacedKey recipeKey;
    private TexturePack texturePack;

    @Override
    public void onEnable() {
        items = new ChestpackItems(this);
        burden = new Burden(this, items);
        RegionAccess regions = Bukkit.getPluginManager().isPluginEnabled("vane-regions")
            ? new VaneRegionAccess() : RegionAccess.UNRESTRICTED;
        getLogger().info("vane-regions: " + (regions == RegionAccess.UNRESTRICTED ? "not found" : "connected"));

        saveDefaultConfig();
        ConfigurationSection packConfig = getConfig().getConfigurationSection("resource-pack");
        if (packConfig != null && packConfig.getBoolean("enabled")) {
            try {
                texturePack = TexturePack.from(packConfig);
            } catch (IllegalArgumentException e) {
                getLogger().severe("resource-pack disabled, check config.yml: " + e.getMessage());
            }
        }

        recipeKey = new NamespacedKey(this, "chestpack");
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, items.createEmpty());
        recipe.shape("LS", "AP");
        recipe.setIngredient('L', Material.LEATHER);
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('A', Material.SADDLE);
        recipe.setIngredient('P', new RecipeChoice.MaterialChoice(Tag.PLANKS));
        Bukkit.addRecipe(recipe);

        Bukkit.getPluginManager().registerEvents(new ChestpackListener(this, items, regions), this);
        Bukkit.getPluginManager().registerEvents(new ContentGuard(items), this);
        Bukkit.getScheduler().runTaskTimer(this, burden::update, BURDEN_CHECK_TICKS, BURDEN_CHECK_TICKS);
    }

    @Override
    public void onDisable() {
        Bukkit.getOnlinePlayers().forEach(burden::clear);
        Bukkit.removeRecipe(recipeKey);
    }

    void welcome(Player player) {
        player.discoverRecipe(recipeKey);
        if (texturePack != null) {
            texturePack.offer(player);
        }
    }
}
