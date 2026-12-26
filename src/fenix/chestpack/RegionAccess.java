package fenix.chestpack;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;

@FunctionalInterface
interface RegionAccess {
    RegionAccess UNRESTRICTED = (player, block) -> true;

    boolean mayTake(Player player, Block block);
}
