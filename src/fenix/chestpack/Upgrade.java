package fenix.chestpack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Paying for a larger size with the material in the hand. */
final class Upgrade {
    private Upgrade() {
    }

    /** Sneaking with the material of the next size in the hand. The current tier is null for a normal chest. */
    static boolean isPaying(Player player, ItemStack held, ChestTier current) {
        return player.isSneaking() && ChestTier.after(current).filter(next -> next.material == held.getType()).isPresent();
    }

    /** Takes the material, or tells the player how much is missing. */
    static boolean pay(Player player, ItemStack payment, ChestTier tier) {
        if (player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        if (payment.getAmount() < ChestTier.UPGRADE_COST) {
            ChestpackListener.refuse(player, "Você precisa de " + ChestTier.UPGRADE_COST + " " + tier.materialName + " na mão.");
            return false;
        }
        payment.subtract(ChestTier.UPGRADE_COST);
        return true;
    }

    static void announce(Player player, Location location, StorageKind kind, ChestTier tier) {
        location.getWorld().playSound(location, Sound.BLOCK_SMITHING_TABLE_USE, SoundCategory.BLOCKS, 1, 1);
        player.sendActionBar(Component.text(kind.nameOf(tier) + ": " + tier.slots() + " espaços", NamedTextColor.GREEN));
    }
}
