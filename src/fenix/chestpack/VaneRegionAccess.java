package fenix.chestpack;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.oddlama.vane.regions.Regions;
import org.oddlama.vane.regions.region.Region;
import org.oddlama.vane.regions.region.Role;
import org.oddlama.vane.regions.region.RoleSetting;

/** Taking a container means both breaking it and reaching its contents, so vane must allow the two. */
final class VaneRegionAccess implements RegionAccess {
    private final Regions regions = (Regions) Bukkit.getPluginManager().getPlugin("vane-regions");

    @Override
    public boolean mayTake(Player player, Block block) {
        Region region = regions.region_at(block);
        if (region == null) {
            return true;
        }
        Role role = region.region_group(regions).get_role(player.getUniqueId());
        return role.get_setting(RoleSetting.BUILD) && role.get_setting(RoleSetting.CONTAINER);
    }
}
