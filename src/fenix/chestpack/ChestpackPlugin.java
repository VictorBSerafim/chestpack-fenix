package fenix.chestpack;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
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
    private static final int MODEL_CHECK_TICKS = 20;
    private static final String SUPPORTED_VERSION = "1.21.4";

    private ChestpackItems items;
    private TierBoats tierBoats;
    private Burden burden;
    private NamespacedKey recipeKey;
    private TierChests tierChests;
    private AnimalChestModels animalModels;
    private final List<TexturePack> texturePacks = new ArrayList<>();

/** Worlds load between this and {@link #onEnable}, and their boats must already be ours. */
@Override
public void onLoad() {
    if (Bukkit.getMinecraftVersion().equals(SUPPORTED_VERSION)) {
        items = new ChestpackItems(this);
        tierBoats = new TierBoats(this, items);
        try {
            tierBoats.install();
        } catch (ReflectiveOperationException e) {
            getLogger().log(Level.SEVERE, "Larger chest boats are not available", e);
        }
    }
}

@Override
public void onEnable() {
        // The larger chests replace server internals. Running without them would lose what they hold when broken.
        if (!Bukkit.getMinecraftVersion().equals(SUPPORTED_VERSION)) {
            getLogger().severe("This plugin only works on Minecraft " + SUPPORTED_VERSION + ". Do not touch the larger chests until it is back.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        burden = new Burden(this, items);
        RegionAccess regions = Bukkit.getPluginManager().isPluginEnabled("vane-regions")
            ? new VaneRegionAccess() : RegionAccess.UNRESTRICTED;
        getLogger().info("vane-regions: " + (regions == RegionAccess.UNRESTRICTED ? "not found" : "connected"));

        saveDefaultConfig();
        addTexturePack(getConfig().getConfigurationSection("resource-pack"));
        TexturePack largerChestPack = addTexturePack(getConfig().getConfigurationSection("larger-chests-resource-pack"));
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

        TierRecipes.register(this, items);

        Bukkit.getPluginManager().registerEvents(new ChestpackListener(this, items, regions), this);
        Bukkit.getPluginManager().registerEvents(new ContentGuard(items), this);
        Bukkit.getPluginManager().registerEvents(new CarryLimit(items), this);
        Bukkit.getPluginManager().registerEvents(new BundleListener(this, items), this);
        Bukkit.getPluginManager().registerEvents(new VehicleListener(), this);
        AnimalChest animalChests = new AnimalChest(items);
        animalModels = new AnimalChestModels(animalChests, items, largerChestPack == null ? null : largerChestPack.id());
        Bukkit.getPluginManager().registerEvents(animalModels, this);
        Bukkit.getPluginManager().registerEvents(new AnimalListener(this, items, animalChests, animalModels), this);
        animalModels.showAll();
        Bukkit.getScheduler().runTaskTimer(this, burden::update, BURDEN_CHECK_TICKS, BURDEN_CHECK_TICKS);

        tierChests = new TierChests(items);
        Bukkit.getPluginManager().registerEvents(new TierListener(this, items, tierChests, regions), this);
        Bukkit.getPluginManager().registerEvents(new EnderChestListener(items), this);
        Bukkit.getPluginManager().registerEvents(new ShulkerListener(this, items, tierChests), this);
        Bukkit.getScheduler().runTaskTimer(this, tierChests::animateModels, 1, 1);
        Bukkit.getScheduler().runTaskTimer(this, tierChests::refreshModels, MODEL_CHECK_TICKS, MODEL_CHECK_TICKS);
        Bukkit.getWorlds().forEach(world -> List.of(world.getLoadedChunks()).forEach(tierChests::attachAll));
    }

    @Override
    public void onDisable() {
        if (tierChests == null) {
            return;
        }
        tierChests.detachAll();
        animalModels.removeAll();
        try {
            tierBoats.uninstall();
        } catch (ReflectiveOperationException e) {
            getLogger().log(Level.SEVERE, "The chest boats could not be handed back to the server", e);
        }
        TierRecipes.unregister(this);
        Bukkit.getOnlinePlayers().forEach(burden::clear);
        Bukkit.removeRecipe(recipeKey);
    }

    /** Null if it is turned off or not valid. */
    private TexturePack addTexturePack(ConfigurationSection config) {
        if (config == null || !config.getBoolean("enabled")) {
            return null;
        }
        try {
            TexturePack pack = TexturePack.from(config);
            texturePacks.add(pack);
            return pack;
        } catch (IllegalArgumentException e) {
            getLogger().severe(config.getCurrentPath() + " ignored, check config.yml: " + e.getMessage());
            return null;
        }
    }

    void welcome(Player player) {
        player.discoverRecipe(recipeKey);
        TierRecipes.discover(this, player);
        texturePacks.forEach(pack -> pack.offer(player));
    }
}
