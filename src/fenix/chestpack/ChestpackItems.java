package fenix.chestpack;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.tag.DamageTypeTags;

/** Creates and recognises the two item states. Item models come from the original Chestpack resource pack ("rbp"). */
final class ChestpackItems {
    private static final String MODEL_NAMESPACE = "rbp";
    private static final TextColor LORE_COLOR = TextColor.color(0x999999);

    private final Plugin plugin;
    private final NamespacedKey fullKey;
    private final NamespacedKey tierKey;
    private final NamespacedKey modifierKey;

    ChestpackItems(Plugin plugin) {
        this.plugin = plugin;
        tierKey = NamespacedKey.fromString(TierChestEntity.TIER_KEY);
        fullKey = new NamespacedKey(plugin, "full");
        modifierKey = new NamespacedKey(plugin, "carried");
    }

    static boolean isSupported(Material material) {
        return material == Material.CHEST || material == Material.TRAPPED_CHEST || material == Material.BARREL;
    }

    ItemStack createEmpty() {
        ItemStack item = new ItemStack(Material.MUSIC_DISC_11);
        item.editMeta(meta -> {
            decorate(meta, "backpack_empty", false, "Mochila de baú (vazia)",
                "- Bata em um baú ou barril", "   para colocá-lo nas costas.");
            meta.setRarity(ItemRarity.COMMON);
        });
        item.unsetData(DataComponentTypes.JUKEBOX_PLAYABLE);
        return item;
    }

    /** The whole block entity goes into the item, so vanilla placement restores contents, custom name and lock. */
    ItemStack createFull(Container container) {
        Material type = container.getType();
        ItemStack item = new ItemStack(type);
        item.editMeta(BlockStateMeta.class, meta -> {
            meta.setBlockState(container);
            // A container that was carried before still holds the old item data, modifiers included.
            meta.setAttributeModifiers(null);
            Optional<ChestTier> tier = container instanceof Chest chest ? tierOf(chest) : Optional.empty();
            decorate(meta, "backpack_" + type.getKey().getKey(), true,
                tier.map(larger -> "Mochila com " + larger.displayName.toLowerCase(Locale.ROOT)).orElse("Mochila de baú"),
                "- Use no chão para colocar", "   o baú de volta.");
            tier.ifPresent(larger -> {
                meta.setItemModel(new NamespacedKey(plugin, "backpack_" + larger.id + "_chest"));
                meta.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, larger.id);
            });
            EquippableComponent equippable = meta.getEquippable();
            equippable.setSlot(EquipmentSlot.OFF_HAND);
            equippable.setEquipSound(Sound.ITEM_ARMOR_EQUIP_TURTLE);
            equippable.setDispensable(false);
            equippable.setSwappable(true);
            equippable.setDamageOnHurt(false);
            meta.setEquippable(equippable);
            addOffhandModifier(meta, Attribute.ARMOR, 5, AttributeModifier.Operation.ADD_NUMBER);
            addOffhandModifier(meta, Attribute.KNOCKBACK_RESISTANCE, 0.1, AttributeModifier.Operation.ADD_NUMBER);
            addOffhandModifier(meta, Attribute.MOVEMENT_SPEED, 0.03, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        });
        return item;
    }

    ItemStack createTierChest(ChestTier tier) {
        return createTierChest(tier, null);
    }

    /** The placed chest gets its tier from the block data stored here; the item's own copy is for recognising it. */
    ItemStack createTierChest(ChestTier tier, Component customName) {
        ItemStack item = new ItemStack(Material.CHEST);
        item.editMeta(BlockStateMeta.class, meta -> {
            Chest chest = (Chest) meta.getBlockState();
            chest.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tier.id);
            meta.setBlockState(chest);
            meta.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tier.id);
            meta.itemName(Component.text(tier.displayName));
            meta.customName(customName);
            meta.lore(grayLines(lore(tier)));
            // Without the resource pack the item still looks like a normal chest.
            setCustomModel(meta, tier.id);
        });
        return item;
    }

    /** Shown by the model over a placed chest. Without the resource pack it is invisible, which leaves the normal chest. */
    ItemStack createModelPart(ChestTier tier, String part) {
        ItemStack item = new ItemStack(Material.CHEST);
        item.editMeta(meta -> {
            meta.setItemModel(NamespacedKey.minecraft("air"));
            setCustomModel(meta, tier.id + "_" + part);
        });
        return item;
    }

    private static void setCustomModel(ItemMeta meta, String id) {
        CustomModelDataComponent model = meta.getCustomModelDataComponent();
        model.setStrings(List.of(id));
        meta.setCustomModelDataComponent(model);
    }

    private static List<String> lore(ChestTier tier) {
        String size = "- " + tier.slots() + " espaços";
        return ChestTier.after(tier).map(next -> List.of(size,
            "- Agachado, use " + ChestTier.UPGRADE_COST + " " + next.materialName, "   no baú para melhorá-lo.")).orElse(List.of(size));
    }

    Optional<ChestTier> tierOf(ItemStack item) {
        return item == null || item.getType() != Material.CHEST ? Optional.empty()
            : Optional.ofNullable(item.getPersistentDataContainer().get(tierKey, PersistentDataType.STRING)).flatMap(ChestTier::byId);
    }

    Optional<ChestTier> tierOf(Chest chest) {
        return Optional.ofNullable(chest.getPersistentDataContainer().get(tierKey, PersistentDataType.STRING)).flatMap(ChestTier::byId);
    }

    /** Vanilla would treat these as ordinary chests and lose their contents or their size. */
    boolean mustStayWhole(ItemStack item) {
        return isFull(item) || tierOf(item).isPresent();
    }

    boolean isEmpty(ItemStack item) {
        return item != null && item.getType() == Material.MUSIC_DISC_11 && Boolean.FALSE.equals(readState(item));
    }

    boolean isFull(ItemStack item) {
        return item != null && isSupported(item.getType()) && Boolean.TRUE.equals(readState(item));
    }

    private Boolean readState(ItemStack item) {
        return item.getPersistentDataContainer().get(fullKey, PersistentDataType.BOOLEAN);
    }

    private void decorate(ItemMeta meta, String model, boolean full, String name, String... lore) {
        meta.getPersistentDataContainer().set(fullKey, PersistentDataType.BOOLEAN, full);
        meta.setItemModel(new NamespacedKey(MODEL_NAMESPACE, model));
        meta.setMaxStackSize(1);
        meta.setDamageResistant(DamageTypeTags.IS_FIRE);
        meta.itemName(Component.text(name, NamedTextColor.YELLOW));
        meta.lore(grayLines(List.of(lore)));
    }

    private static List<Component> grayLines(List<String> lines) {
        return lines.stream()
            .<Component>map(line -> Component.text(line, LORE_COLOR).decoration(TextDecoration.ITALIC, false)).toList();
    }

    private void addOffhandModifier(ItemMeta meta, Attribute attribute, double amount, AttributeModifier.Operation operation) {
        meta.addAttributeModifier(attribute, new AttributeModifier(modifierKey, amount, operation, EquipmentSlotGroup.OFFHAND));
    }
}
