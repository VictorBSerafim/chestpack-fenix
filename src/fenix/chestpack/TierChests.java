package fenix.chestpack;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.ItemStack;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Chest;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.entity.HumanEntity;

/** Swaps vanilla block entities for larger ones and keeps the textured model over each of them. Main thread only. */
final class TierChests {
    private final ChestpackItems items;
    private final Set<TierBlock> loaded = new HashSet<>();

    TierChests(ChestpackItems items) {
        this.items = items;
    }

    static Optional<ChestTier> tierAt(Block block) {
        return Optional.ofNullable(storageAt(block)).flatMap(TierChests::savedTier);
    }

    /** Null when the block is not one of ours to enlarge. */
    private static BlockEntity storageAt(Block block) {
        return isStorage(block) ? levelOf(block).getBlockEntity(positionOf(block)) : null;
    }

    private static boolean isStorage(Block block) {
        return StorageKind.of(block.getType()).isPresent();
    }

    private static Optional<ChestTier> savedTier(BlockEntity storage) {
        return storage.persistentDataContainer.getTag(TierBlock.TIER_KEY) instanceof StringTag id
            ? ChestTier.byId(id.getAsString()) : Optional.empty();
    }

    /** Restores the size of a block that was just placed or loaded from disk. The model follows in {@link #refreshModels}. */
    void attach(Block block) {
        BlockEntity storage = storageAt(block);
        if (storage == null) {
            return;
        }
        // The server may keep an unloaded chunk in memory and bring it back with its larger blocks in place.
        if (storage instanceof TierBlock larger) {
            loaded.add(larger);
            return;
        }
        savedTier(storage).ifPresent(tier -> {
            separate(block);
            loaded.add((TierBlock) replace(levelOf(block), storage, tier));
        });
    }

    void attachAll(Chunk chunk) {
        List.copyOf(chunk.getTileEntities(TierChests::isStorage, false)).stream()
            .map(BlockState::getBlock).forEach(this::attach);
    }

    void upgrade(Block block, ChestTier tier) {
        BlockEntity storage = storageAt(block);
        if (storage != null) {
            storage.persistentDataContainer.put(TierBlock.TIER_KEY, StringTag.valueOf(tier.id));
            loaded.add((TierBlock) replace(levelOf(block), storage, tier));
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

    /** Forgets blocks that no longer exist and replaces models that are missing. */
    void refreshModels() {
        loaded.removeIf(larger -> larger.entity().isRemoved());
        loaded.forEach(this::showModel);
    }

    void animateModels() {
        for (TierBlock larger : loaded) {
            if (larger.model() != null) {
                larger.model().animate(larger.isOpen());
            }
        }
    }

    /** The shulker box that this item, just dropped, came from. Comparing contents rules out items that merely land there. */
    Optional<TierShulkerEntity> brokenShulker(Location location, ItemStack item) {
        ServerLevel level = ((CraftWorld) location.getWorld()).getHandle();
        BlockPos pos = new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        net.minecraft.world.item.ItemStack dropped = CraftItemStack.asNMSCopy(item);
        ItemContainerContents contents = dropped.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        for (TierBlock larger : loaded) {
            if (larger instanceof TierShulkerEntity shulker && shulker.isBeingBroken() && shulker.getLevel() == level
                && shulker.getBlockPos().equals(pos) && dropped.is(shulker.getBlockState().getBlock().asItem())
                && contents.equals(ItemContainerContents.fromItems(shulker.items()))) {
                return Optional.of(shulker);
            }
        }
        return Optional.empty();
    }

    void forgetAll(Chunk chunk) {
        loaded.removeIf(larger -> {
            BlockPos pos = larger.entity().getBlockPos();
            boolean inChunk = larger.entity().getLevel() == ((CraftWorld) chunk.getWorld()).getHandle()
                && pos.getX() >> 4 == chunk.getX() && pos.getZ() >> 4 == chunk.getZ();
            if (inChunk) {
                larger.removeModel();
            }
            return inChunk;
        });
    }

    /** Leaves plain vanilla blocks behind, because the server saves the world after plugins are gone. */
    void detachAll() {
        loaded.forEach(larger -> {
            BlockEntity storage = larger.entity();
            if (!storage.isRemoved()) {
                replace((ServerLevel) storage.getLevel(), storage, null);
            }
        });
        loaded.clear();
    }

    private static BlockEntity replace(ServerLevel level, BlockEntity old, ChestTier tier) {
        closeViewers(level, old);
        BlockEntity storage = create(old.getBlockPos(), old.getBlockState(), tier);
        storage.loadWithComponents(old.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        level.setBlockEntity(storage);
        storage.setChanged();
        return storage;
    }

    /** Anyone still looking inside would otherwise keep using the old block. */
    private static void closeViewers(ServerLevel level, BlockEntity storage) {
        if (storage instanceof Container container) {
            List.copyOf(container.getViewers()).forEach(HumanEntity::closeInventory);
        } else if (storage instanceof EnderChestBlockEntity enderChest) {
            List.copyOf(level.players()).stream().filter(player -> player.getEnderChestInventory().isActiveChest(enderChest))
                .forEach(player -> player.getBukkitEntity().closeInventory());
        }
    }

    private static BlockEntity create(BlockPos pos, net.minecraft.world.level.block.state.BlockState state, ChestTier tier) {
        if (state.is(Blocks.BARREL)) {
            return tier == null ? new BarrelBlockEntity(pos, state) : new TierBarrelEntity(pos, state, tier);
        }
        if (state.is(Blocks.ENDER_CHEST)) {
            return tier == null ? new EnderChestBlockEntity(pos, state) : new TierEnderChestEntity(pos, state, tier);
        }
        if (state.is(Blocks.TRAPPED_CHEST)) {
            return tier == null ? new TrappedChestBlockEntity(pos, state) : new TierTrappedChestEntity(pos, state, tier);
        }
        if (state.getBlock() instanceof ShulkerBoxBlock) {
            return tier == null ? new ShulkerBoxBlockEntity(pos, state) : new TierShulkerEntity(pos, state, tier);
        }
        return tier == null ? new ChestBlockEntity(pos, state) : new TierChestEntity(pos, state, tier);
    }

    private void showModel(TierBlock larger) {
        World world = larger.entity().getLevel().getWorld();
        BlockPos pos = larger.entity().getBlockPos();
        Block block = world.getBlockAt(pos.getX(), pos.getY(), pos.getZ());
        if (larger.model() != null && larger.model().isUsable() || !block.getChunk().isEntitiesLoaded()) {
            return;
        }
        larger.removeModel();
        StorageKind kind = StorageKind.of(block.getType()).orElseThrow();
        Location center = block.getLocation().toCenterLocation();
        larger.setModel(switch (kind) {
            case BARREL -> new BarrelModel(block, larger.tier(), items, larger.isOpen());
            case SHULKER_BOX -> new ShulkerModel(center, larger.entity().getBlockState().getValue(ShulkerBoxBlock.FACING), larger.tier(), items);
            case CHEST, TRAPPED_CHEST, ENDER_CHEST -> new ChestModel(center, ((Directional) block.getBlockData()).getFacing(), kind, larger.tier(), items);
        });
    }

    private static ServerLevel levelOf(Block block) {
        return ((CraftWorld) block.getWorld()).getHandle();
    }

    private static BlockPos positionOf(Block block) {
        return ((CraftBlock) block).getPosition();
    }
}
