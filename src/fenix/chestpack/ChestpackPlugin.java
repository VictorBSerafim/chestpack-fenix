package fenix.chestpack;

import java.util.ArrayList;
import java.util.List;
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
    private final List<TexturePack> texturePacks = new ArrayList<>();

    @Override
    public void onEnable() {
        items = new ChestpackItems(this);
        burden = new Burden(this, items);
        RegionAccess regions = Bukkit.getPluginManager().isPluginEnabled("vane-regions")
            ? new VaneRegionAccess() : RegionAccess.UNRESTRICTED;
        getLogger().info("vane-regions: " + (regions == RegionAccess.UNRESTRICTED ? "not found" : "connected"));

        saveDefaultConfig();
        addTexturePack(getConfig().getConfigurationSection("resource-pack"));
        ConfigurationSection extraPacks = getConfig().getConfigurationSection("extra-resource-packs");
        if (extraPacks != null) {
            extraPacks.getKeys(false).forEach(name -> addTexturePack(extraPacks.getConfigurationSection(name)));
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

    private void addTexturePack(ConfigurationSection config) {
        if (config == null || !config.getBoolean("enabled")) {
            return;
        }
        try {
            texturePacks.add(TexturePack.from(config));
        } catch (IllegalArgumentException e) {
            getLogger().severe(config.getCurrentPath() + " ignored, check config.yml: " + e.getMessage());
        }
    }

    void welcome(Player player) {
        player.discoverRecipe(recipeKey);
        texturePacks.forEach(pack -> pack.offer(player));
    }
}
