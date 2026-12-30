package fenix.chestpack;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Container;
import org.bukkit.block.ShulkerBox;
import org.bukkit.block.TileState;
import org.bukkit.craftbukkit.CraftRegistry;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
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
        tierKey = NamespacedKey.fromString(TierBlock.TIER_KEY);
        fullKey = new NamespacedKey(plugin, "full");
        modifierKey = new NamespacedKey(plugin, "carried");
    }

    static boolean isSupported(Material material) {
        return material == Material.CHEST || material == Material.TRAPPED_CHEST || material == Material.BARREL
            || material == Material.ENDER_CHEST || Tag.SHULKER_BOXES.isTagged(material);
    }

    ItemStack createEmpty() {
        ItemStack item = new ItemStack(Material.MUSIC_DISC_11);
        item.editMeta(meta -> {
            decorate(meta, "backpack_empty", false, "Mochila de baú (vazia)",
                "- Bata em um baú, barril ou", "   shulker para pôr nas costas.");
            meta.setRarity(ItemRarity.COMMON);
        });
        item.unsetData(DataComponentTypes.JUKEBOX_PLAYABLE);
        return item;
    }

    /** The whole block entity goes into the item, so vanilla placement restores contents, custom name and lock. */
    ItemStack createFull(TileState container) {
        Material type = container.getType();
        StorageKind kind = StorageKind.of(type).orElse(StorageKind.CHEST);
        ItemStack item = new ItemStack(type);
        item.editMeta(BlockStateMeta.class, meta -> {
            meta.setBlockState(container);
            // A container that was carried before still holds the old item data, modifiers included.
            meta.setAttributeModifiers(null);
            Optional<ChestTier> tier = tierOf(container);
            decorate(meta, "backpack_" + type.getKey().getKey(), true,
                tier.map(larger -> "Mochila com " + kind.nameOf(larger).toLowerCase(Locale.ROOT))
                    .orElse(kind == StorageKind.ENDER_CHEST || kind == StorageKind.SHULKER_BOX
                        ? "Mochila com " + kind.displayName.toLowerCase(Locale.ROOT) : "Mochila de baú"),
                "- Use no chão para colocar", "   " + kind.theNoun() + " de volta.");
            if (kind == StorageKind.ENDER_CHEST || kind == StorageKind.SHULKER_BOX) {
                // The original texture pack has neither.
                meta.setItemModel(new NamespacedKey(plugin, "backpack_" + kind.id));
            }
            tier.ifPresent(larger -> {
                if (kind != StorageKind.SHULKER_BOX) {
                    meta.setItemModel(new NamespacedKey(plugin, "backpack_" + larger.id + "_" + kind.id));
                }
                meta.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, larger.id);
            });
            if (kind == StorageKind.SHULKER_BOX) {
                // One model for all: the first text picks the colour, the second the metal.
                setCustomModel(meta, type.getKey().getKey(), tier.map(larger -> larger.id).orElse("normal"));
            }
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

    ItemStack createTierBlock(StorageKind kind, ChestTier tier) {
        return createTierBlock(kind, tier, null);
    }

    /** The placed block gets its tier from the block data stored here; the item's own copy is for recognising it. */
    ItemStack createTierBlock(StorageKind kind, ChestTier tier, Component customName) {
        ItemStack item = new ItemStack(kind.material);
        item.editMeta(BlockStateMeta.class, meta -> {
            TileState block = (TileState) meta.getBlockState();
            block.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tier.id);
            meta.setBlockState(block);
            describeTier(meta, kind, tier, customName);
            if (kind == StorageKind.SHULKER_BOX) {
                setShulkerModel(meta, item.getType(), tier);
            }
        });
        return item;
    }

    private void describeTier(ItemMeta meta, StorageKind kind, ChestTier tier, Component customName) {
        meta.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tier.id);
        meta.itemName(Component.text(kind.nameOf(tier)));
        meta.customName(customName);
        meta.lore(grayLines(lore(kind, tier)));
        // Without the resource pack the item still looks like a normal block.
        setCustomModel(meta, tier.id);
    }

    /** Vane replaces the model file of the undyed shulker box, so that one borrows the file of the white one. */
    private static void setShulkerModel(ItemMeta meta, Material type, ChestTier tier) {
        if (type == Material.SHULKER_BOX) {
            meta.setItemModel(Material.WHITE_SHULKER_BOX.getKey());
            setCustomModel(meta, "undyed_" + tier.id);
        }
    }

    /** Built from scratch, because a box that was once on someone's back still remembers the backpack's item data. */
    ItemStack createShulker(Material type, ChestTier tier, Component customName, NonNullList<net.minecraft.world.item.ItemStack> contents) {
        ItemStack item = new ItemStack(type);
        item.editMeta(BlockStateMeta.class, meta -> {
            ShulkerBox box = (ShulkerBox) meta.getBlockState();
            for (int slot = 0; slot < ExtraItems.VANILLA_SLOTS; slot++) {
                box.getSnapshotInventory().setItem(slot, CraftItemStack.asBukkitCopy(contents.get(slot)));
            }
            box.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tier.id);
            ExtraItems.saveBeyondVanilla(dataOf(box), contents, CraftRegistry.getMinecraftRegistry());
            meta.setBlockState(box);
            describeTier(meta, StorageKind.SHULKER_BOX, tier, customName);
            setShulkerModel(meta, type, tier);
        });
        return item;
    }

    /** The same box, with its contents and name, in another colour or size. */
    ItemStack convertShulker(ItemStack shulker, Material type, ChestTier tier) {
        BlockStateMeta meta = (BlockStateMeta) shulker.getItemMeta();
        ShulkerBox box = (ShulkerBox) meta.getBlockState();
        NonNullList<net.minecraft.world.item.ItemStack> contents =
            NonNullList.withSize(ChestTier.DIAMOND.slots(), net.minecraft.world.item.ItemStack.EMPTY);
        for (int slot = 0; slot < ExtraItems.VANILLA_SLOTS; slot++) {
            contents.set(slot, CraftItemStack.asNMSCopy(box.getSnapshotInventory().getItem(slot)));
        }
        ExtraItems.load(dataOf(box), contents, CraftRegistry.getMinecraftRegistry());
        return createShulker(type, tier, meta.customName(), contents);
    }

    private static CraftPersistentDataContainer dataOf(TileState block) {
        return (CraftPersistentDataContainer) block.getPersistentDataContainer();
    }

    /** Shulker boxes, larger bundles and other items that hold items themselves. A normal bundle never holds more than its slot could. */
    static boolean holdsItems(ItemStack item) {
        return TierBundles.isLargerWithItems(item) || item != null && item.getItemMeta() instanceof BlockStateMeta meta && meta.hasBlockState()
            && meta.getBlockState() instanceof Container box
            && (!box.getSnapshotInventory().isEmpty() || ExtraItems.isPresent(dataOf(box)));
    }

    /** Such as vane's backpacks, which are shulker boxes too. */
    boolean isFromAnotherPlugin(ItemStack item) {
        return item.getPersistentDataContainer().getKeys().stream().anyMatch(key -> !key.getNamespace().equals(tierKey.getNamespace()));
    }

    /** Shown by the model over a placed block. Without the resource pack it is invisible, which leaves the normal block. */
    ItemStack createModelPart(StorageKind kind, ChestTier tier, String part) {
        return createModel(kind.partId(tier, part));
    }

    /** Looks like the item. Without the resource pack it is a normal chest, because the boat itself has none. */
    ItemStack createBoatChest(ChestTier tier) {
        ItemStack item = new ItemStack(Material.CHEST);
        item.editMeta(meta -> setCustomModel(meta, tier.id));
        return item;
    }

    /** Hangs on both sides of a horse or camel. The tier is null for a normal chest. */
    ItemStack createAnimalChest(EntityType animal, ChestTier tier) {
        return createModel(animal.getKey().getKey() + "_" + (tier == null ? "normal" : tier.id));
    }

    private static ItemStack createModel(String id) {
        ItemStack item = new ItemStack(Material.CHEST);
        item.editMeta(meta -> {
            meta.setItemModel(NamespacedKey.minecraft("air"));
            setCustomModel(meta, id);
        });
        return item;
    }

    private static void setCustomModel(ItemMeta meta, String... ids) {
        CustomModelDataComponent model = meta.getCustomModelDataComponent();
        model.setStrings(List.of(ids));
        meta.setCustomModelDataComponent(model);
    }

    /** Recipes compare whole items, so changing these texts would make the ones players already have useless in them. */
    private static List<String> lore(StorageKind kind, ChestTier tier) {
        String size = "- " + tier.slots() + " espaços";
        return ChestTier.after(tier).map(next -> List.of(size,
            "- Agachado, use " + ChestTier.UPGRADE_COST + " " + next.materialName, "   " + kind.inNoun() + (kind == StorageKind.SHULKER_BOX ? " para melhorá-la." : " para melhorá-lo."))).orElse(List.of(size));
    }

    Optional<ChestTier> tierOf(ItemStack item) {
        return item == null || StorageKind.of(item.getType()).isEmpty() ? Optional.empty()
            : Optional.ofNullable(item.getPersistentDataContainer().get(tierKey, PersistentDataType.STRING)).flatMap(ChestTier::byId);
    }

    Optional<ChestTier> tierOf(TileState block) {
        return Optional.ofNullable(block.getPersistentDataContainer().get(tierKey, PersistentDataType.STRING)).flatMap(ChestTier::byId);
    }

NamespacedKey tierKey() {
    return tierKey;
}

/** The boat reads its tier from the saved data the item carries. */
ItemStack createTierBoat(Material boat, ChestTier tier) {
    net.minecraft.world.item.ItemStack item = CraftItemStack.asNMSCopy(new ItemStack(boat));
    CompoundTag values = new CompoundTag();
    values.putString(TierBlock.TIER_KEY, tier.id);
    CompoundTag entity = new CompoundTag();
    entity.putString("id", boat.getKey().toString());
    entity.put("BukkitValues", values);
    item.set(DataComponents.ENTITY_DATA, CustomData.of(entity));
    ItemStack result = CraftItemStack.asBukkitCopy(item);
    result.editMeta(meta -> {
        meta.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tier.id);
        meta.itemName(Component.translatable(boat.translationKey()).append(Component.text(" (" + tier.displayName + ")")));
        List<String> lines = new ArrayList<>(List.of("- " + tier.slots() + " espaços"));
        ChestTier.after(tier).ifPresent(next -> lines.addAll(List.of(
            "- Agachado, use " + ChestTier.UPGRADE_COST + " " + next.materialName, "   no bote para melhorá-lo.")));
        meta.lore(grayLines(lines));
        setCustomModel(meta, tier.id);
    });
    return result;
}

boolean isTierBoat(ItemStack item) {
    return item != null && Tag.ITEMS_CHEST_BOATS.isTagged(item.getType())
        && item.getPersistentDataContainer().has(tierKey, PersistentDataType.STRING);
}

/** Vanilla would treat these as ordinary blocks and lose their contents or their size. */
    boolean mustStayWhole(ItemStack item) {
        return isFull(item) || tierOf(item).isPresent();
    }

    boolean isEmpty(ItemStack item) {
        return item != null && item.getType() == Material.MUSIC_DISC_11 && Boolean.FALSE.equals(readState(item));
    }

    boolean isFull(ItemStack item) {
        return item != null && isSupported(item.getType()) && Boolean.TRUE.equals(readState(item));
    }

    /** Includes the item held by the mouse and the player's own crafting grid. */
    int countFull(Player player) {
        Inventory top = player.getOpenInventory().getTopInventory();
        Stream<ItemStack> grid = top instanceof CraftingInventory own && top.getType() == InventoryType.CRAFTING
            ? Arrays.stream(own.getMatrix()) : Stream.empty();
        Stream<ItemStack> carried = Stream.concat(Stream.of(player.getItemOnCursor()), Arrays.stream(player.getInventory().getContents()));
        return (int) Stream.concat(carried, grid).filter(this::isFull).count();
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

    static List<Component> grayLines(List<String> lines) {
        return lines.stream()
            .<Component>map(line -> Component.text(line, LORE_COLOR).decoration(TextDecoration.ITALIC, false)).toList();
    }

    private void addOffhandModifier(ItemMeta meta, Attribute attribute, double amount, AttributeModifier.Operation operation) {
        meta.addAttributeModifier(attribute, new AttributeModifier(modifierKey, amount, operation, EquipmentSlotGroup.OFFHAND));
    }
}
