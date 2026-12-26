package fenix.chestpack;

import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Carrying more than one full backpack slows the player down, with the original data pack's values. */
final class Burden {
    private static final int MAX_WITHOUT_BURDEN = 1;
    private static final Map<Attribute, Double> PENALTIES = Map.of(
        Attribute.ATTACK_DAMAGE, -0.9,
        Attribute.ATTACK_SPEED, -0.7,
        Attribute.JUMP_STRENGTH, -0.5,
        Attribute.MOVEMENT_SPEED, -0.5,
        Attribute.GRAVITY, 0.5);

    private final ChestpackItems items;
    private final NamespacedKey key;

    Burden(Plugin plugin, ChestpackItems items) {
        this.items = items;
        this.key = new NamespacedKey(plugin, "burden");
    }

    void update() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (countFull(player) > MAX_WITHOUT_BURDEN) {
                apply(player);
                player.sendActionBar(Component.text("Mochilas demais! Você está sobrecarregado.", NamedTextColor.RED));
            } else {
                clear(player);
            }
        }
    }

    private int countFull(Player player) {
        int count = items.isFull(player.getItemOnCursor()) ? 1 : 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (items.isFull(stack)) {
                count++;
            }
        }
        return count;
    }

    private void apply(Player player) {
        PENALTIES.forEach((attribute, amount) -> {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null && instance.getModifier(key) == null) {
                instance.addTransientModifier(new AttributeModifier(
                    key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
            }
        });
    }

    void clear(Player player) {
        PENALTIES.keySet().forEach(attribute -> {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                instance.removeModifier(key);
            }
        });
    }
}
