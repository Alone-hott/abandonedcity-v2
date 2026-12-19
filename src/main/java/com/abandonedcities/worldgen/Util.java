package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class Util {
    private Util() {}

    static final BlockState AIR = Blocks.AIR.defaultBlockState();

    static void set(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState s) {
        p.set(x, y, z);
        level.setBlock(p, s, 2);
    }

    /** Places the state; a chest gets a loot table. */
    static void put(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState s, ResourceLocation loot) {
        p.set(x, y, z);
        level.setBlock(p, s, 2);
        if (loot != null && s.is(Blocks.CHEST)) {
            RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), p, loot);
        }
    }

    static void clear(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int fromY, int toYExclusive, int z) {
        for (int y = fromY; y < toYExclusive; y++) set(level, p, x, y, z, AIR);
    }

    static ResourceLocation loot(String path) {
        return new ResourceLocation("minecraft", path);
    }

    static BlockState leaves(boolean birch, boolean spruce) {
        return (spruce ? Blocks.SPRUCE_LEAVES : birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES)
                .defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Asphalt that is sometimes cracked, overgrown or washed out (decay = chance of damage). */
    static BlockState asphalt(double r, double decay) {
        if (r >= decay) return (r > 0.93 ? Blocks.BLACK_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState();
        double q = r / decay;
        if (q < 0.4) return Blocks.GRASS_BLOCK.defaultBlockState();
        if (q < 0.6) return Blocks.COARSE_DIRT.defaultBlockState();
        if (q < 0.85) return Blocks.COBBLESTONE.defaultBlockState();
        return Blocks.GRAVEL.defaultBlockState();
    }

    /** Wear for any paving: the more "wild", the more grass and dirt breaks through. */
    static BlockState wear(BlockState base, double r, double wild) {
        double p = 0.03 + 0.45 * wild;
        if (r >= p) return base;
        double q = r / p;
        if (q < 0.5) return Blocks.GRASS_BLOCK.defaultBlockState();
        if (q < 0.75) return Blocks.COARSE_DIRT.defaultBlockState();
        return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    }

    /** Weeds on top of grass; may return null (nothing). */
    static BlockState plant(double r) {
        if (r < 0.34) return Blocks.GRASS.defaultBlockState();
        if (r < 0.44) return Blocks.FERN.defaultBlockState();
        if (r < 0.47) return Blocks.DANDELION.defaultBlockState();
        if (r < 0.50) return Blocks.POPPY.defaultBlockState();
        if (r < 0.52) return Blocks.CORNFLOWER.defaultBlockState();
        return null;
    }
}
