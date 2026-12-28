package fenix.chestpack;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.type.Chest;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.entity.HumanEntity;

/** Swaps vanilla chest block entities for larger ones and keeps the textured model over each of them. Main thread only. */
final class TierChests {
    private final ChestpackItems items;
    private final Set<TierChestEntity> loaded = new HashSet<>();

    TierChests(ChestpackItems items) {
        this.items = items;
    }

    static Optional<ChestTier> tierAt(Block block) {
        return block.getType() == Material.CHEST
            && levelOf(block).getBlockEntity(positionOf(block)) instanceof ChestBlockEntity chest
            ? savedTier(chest) : Optional.empty();
    }

    private static Optional<ChestTier> savedTier(ChestBlockEntity chest) {
        return chest.persistentDataContainer.getTag(TierChestEntity.TIER_KEY) instanceof StringTag id
            ? ChestTier.byId(id.getAsString()) : Optional.empty();
    }

    /** Restores the size of a chest that was just placed or loaded from disk. The model follows in {@link #refreshModels}. */
    void attach(Block block) {
        ServerLevel level = levelOf(block);
        if (block.getType() != Material.CHEST
            || !(level.getBlockEntity(positionOf(block)) instanceof ChestBlockEntity chest)) {
            return;
        }
        // The server may keep an unloaded chunk in memory and bring it back with its larger chests in place.
        if (chest instanceof TierChestEntity larger) {
            loaded.add(larger);
            return;
        }
        savedTier(chest).ifPresent(tier -> {
            separate(block);
            loaded.add((TierChestEntity) replace(level, chest, tier));
        });
    }

    void attachAll(Chunk chunk) {
        List.copyOf(chunk.getTileEntities(block -> block.getType() == Material.CHEST, false)).stream()
            .map(BlockState::getBlock).forEach(this::attach);
    }

    void upgrade(Block block, ChestTier tier) {
        ServerLevel level = levelOf(block);
        if (level.getBlockEntity(positionOf(block)) instanceof ChestBlockEntity chest) {
            chest.persistentDataContainer.put(TierChestEntity.TIER_KEY, StringTag.valueOf(tier.id));
            loaded.add((TierChestEntity) replace(level, chest, tier));
            refreshModels();
        }
    }

    /** Larger chests never form a double chest: undoes the connection a placement has just made. */
    static void separate(Block block) {
        if (block.getBlockData() instanceof Chest data && data.getType() != Chest.Type.SINGLE) {
            Block partner = partnerOf(block, data);
            makeSingle(block);
            if (partner.getBlockData() instanceof Chest partnerData && partnerData.getType() != Chest.Type.SINGLE
                && partnerOf(partner, partnerData).equals(block)) {
                makeSingle(partner);
            }
        }
    }

    static Block partnerOf(Block block, Chest data) {
        // The left half, seen from the front, has its partner clockwise.
        org.bukkit.util.Vector facing = data.getFacing().getDirection();
        int side = data.getType() == Chest.Type.LEFT ? 1 : -1;
        return block.getRelative(-facing.getBlockZ() * side, 0, facing.getBlockX() * side);
    }

    private static void makeSingle(Block block) {
        Chest data = (Chest) block.getBlockData();
        data.setType(Chest.Type.SINGLE);
        block.setBlockData(data, false);
    }

    /** Forgets chests that no longer exist and replaces models that are missing. */
    void refreshModels() {
        loaded.removeIf(TierChestEntity::isRemoved);
        loaded.forEach(this::showModel);
    }

    void moveLids() {
        for (TierChestEntity chest : loaded) {
            if (chest.model != null) {
                chest.model.moveLid(chest.open);
            }
        }
    }

    void forgetAll(Chunk chunk) {
        loaded.removeIf(chest -> {
            BlockPos pos = chest.getBlockPos();
            boolean inChunk = chest.getLevel() == ((CraftWorld) chunk.getWorld()).getHandle()
                && pos.getX() >> 4 == chunk.getX() && pos.getZ() >> 4 == chunk.getZ();
            if (inChunk) {
                chest.removeModel();
            }
            return inChunk;
        });
    }

    /** Leaves plain vanilla chests behind, because the server saves the world after plugins are gone. */
    void detachAll() {
        loaded.forEach(chest -> {
            if (!chest.isRemoved()) {
                replace((ServerLevel) chest.getLevel(), chest, null);
            }
        });
        loaded.clear();
    }

    private static ChestBlockEntity replace(ServerLevel level, ChestBlockEntity old, ChestTier tier) {
        // Anyone still looking inside would otherwise keep editing the old contents.
        List.copyOf(old.getViewers()).forEach(HumanEntity::closeInventory);
        ChestBlockEntity chest = tier == null
            ? new ChestBlockEntity(old.getBlockPos(), old.getBlockState())
            : new TierChestEntity(old.getBlockPos(), old.getBlockState(), tier);
        chest.loadWithComponents(old.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        level.setBlockEntity(chest);
        chest.setChanged();
        return chest;
    }

    private void showModel(TierChestEntity chest) {
        World world = chest.getLevel().getWorld();
        BlockPos pos = chest.getBlockPos();
        Block block = world.getBlockAt(pos.getX(), pos.getY(), pos.getZ());
        if (chest.model != null && chest.model.exists() || !block.getChunk().isEntitiesLoaded()) {
            return;
        }
        chest.removeModel();
        chest.model = new ChestModel(block.getLocation().toCenterLocation(), (Chest) block.getBlockData(), chest.tier, items);
    }

    private static ServerLevel levelOf(Block block) {
        return ((CraftWorld) block.getWorld()).getHandle();
    }

    private static BlockPos positionOf(Block block) {
        return ((CraftBlock) block).getPosition();
    }
}
