package fenix.chestpack;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Container;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.tag.DamageTypeTags;

/** Creates and recognises the two item states. Item models come from the original Chestpack resource pack ("rbp"). */
final class ChestpackItems {
    private static final String MODEL_NAMESPACE = "rbp";
    private static final TextColor LORE_COLOR = TextColor.color(0x999999);

    private final NamespacedKey fullKey;
    private final NamespacedKey modifierKey;

    ChestpackItems(Plugin plugin) {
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
            decorate(meta, "backpack_" + type.getKey().getKey(), true, "Mochila de baú",
                "- Use no chão para colocar", "   o baú de volta.");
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
        meta.lore(List.of(lore).stream()
            .<Component>map(line -> Component.text(line, LORE_COLOR).decoration(TextDecoration.ITALIC, false)).toList());
    }

    private void addOffhandModifier(ItemMeta meta, Attribute attribute, double amount, AttributeModifier.Operation operation) {
        meta.addAttributeModifier(attribute, new AttributeModifier(modifierKey, amount, operation, EquipmentSlotGroup.OFFHAND));
    }
}
