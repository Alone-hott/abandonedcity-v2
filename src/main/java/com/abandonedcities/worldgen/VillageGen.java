package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Small ruined village on a flat platform: unpaved paths, wooden houses, a well, a dirt road to the highway. */
final class VillageGen {
    private VillageGen() {}

    private static final int R = Layout.VILLAGE_R;
    private static final ResourceLocation HOUSE_LOOT = Util.loot("chests/village/village_plains_house");

    static boolean column(WorldGenLevel lv, Layout.Village v, int x, int z) {
        int dx = x - v.cx(), dz = z - v.cz();
        if (Math.abs(dx) <= R && Math.abs(dz) <= R) {
            platform(lv, v, x, z, dx, dz);
            return true;
        }
        if (pathDist(v, x, z) <= 1.6) {
            path(lv, v, x, z);
            return true;
        }
        return false;
    }

    private static double pathDist(Layout.Village v, int x, int z) {
        double ax = v.px0(), az = v.pz0(), bx = v.px1(), bz = v.pz1();
        double dx = bx - ax, dz = bz - az;
        double len2 = dx * dx + dz * dz;
        double t = len2 == 0 ? 0 : ((x - ax) * dx + (z - az) * dz) / len2;
        t = t < 0 ? 0 : (t > 1 ? 1 : t);
        return Math.hypot(x - (ax + dx * t), z - (az + dz * t));
    }

    private static BlockState pathBlock(double r) {
        if (r < 0.5) return Blocks.DIRT_PATH.defaultBlockState();
        if (r < 0.8) return Blocks.COARSE_DIRT.defaultBlockState();
        return Blocks.GRAVEL.defaultBlockState();
    }

    private static void platform(WorldGenLevel lv, Layout.Village v, int x, int z, int dx, int dz) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        long vs = v.seed();
        int G = v.level();
        int top = lv.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        Util.clear(lv, p, x, G + 1, top, z);
        double r = Rng.d(vs, x, z, 51);
        boolean pathCell = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;

        // well in the middle
        double dc = Math.hypot(dx, dz);
        if (dc < 3.6) {
            if (dc >= 2.2) {
                Util.set(lv, p, x, G, z, Blocks.COBBLESTONE.defaultBlockState());
                Util.set(lv, p, x, G + 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
            } else {
                Util.set(lv, p, x, G - 1, z, Blocks.WATER.defaultBlockState());
                Util.set(lv, p, x, G, z, Blocks.WATER.defaultBlockState());
            }
            return;
        }

        int sxs = dx < 0 ? -1 : 1, szs = dz < 0 ? -1 : 1;
        int slot = (sxs > 0 ? 1 : 0) + (szs > 0 ? 2 : 0);
        int fx = dx - sxs * 12, fz = dz - szs * 12;
        boolean inHouse = !pathCell && Math.abs(fx) <= 3 && Math.abs(fz) <= 3 && Rng.d(vs, slot, 7, 52) < 0.8;
        if (inHouse) {
            Util.set(lv, p, x, G, z, Blocks.COBBLESTONE.defaultBlockState());
            int doorSide = -szs;
            int ri = (int) (Rng.d(vs, slot, 8, 53) * 3);
            for (int dy = 1; dy <= 8; dy++) {
                BlockState s = house(vs, fx, fz, dy, x, z, doorSide, ri);
                if (s != null) Util.put(lv, p, x, G + dy, z, s, HOUSE_LOOT);
            }
            return;
        }
        BlockState surf = pathCell ? pathBlock(r)
                : (r < 0.05 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
        Util.set(lv, p, x, G, z, surf);
        if (surf.is(Blocks.GRASS_BLOCK)) {
            BlockState pl = Util.plant(Rng.d(vs, x, z, 53));
            if (pl != null) Util.set(lv, p, x, G + 1, z, pl);
        }
    }

    private static BlockState house(long vs, int fx, int fz, int dy, int x, int z, int doorSide, int ri) {
        int ax = Math.abs(fx), az = Math.abs(fz);
        double r = Rng.d(vs, x, dy * 977L + 13, z);
        if (dy <= 3) {
            boolean wallX = ax == 3, wallZ = az == 3;
            if (!wallX && !wallZ) {
                if (dy == 1 && fx == -2 && fz == -2 && r < 0.5) return Blocks.CHEST.defaultBlockState();
                return null;
            }
            boolean corner = wallX && wallZ;
            if (wallZ && fz == 3 * doorSide && fx == 0 && dy <= 2) return null;
            if (!corner && dy == 2 && ((wallZ && ax == 1) || (wallX && az == 1))) {
                return r < 0.6 ? null : Blocks.GLASS.defaultBlockState();
            }
            if (r < 0.12) return null;
            if (corner) return Blocks.OAK_LOG.defaultBlockState();
            if (r < 0.30) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            return Blocks.OAK_PLANKS.defaultBlockState();
        }
        // gable roof, ridge along x
        int c = fz + 3, a = fx + 3;
        BlockState s = Buildings.gable(c, a, 6, 6, dy - 4,
                new net.minecraft.world.level.block.Block[]{Blocks.OAK_STAIRS, Blocks.SPRUCE_STAIRS, Blocks.COBBLESTONE_STAIRS}[ri],
                new net.minecraft.world.level.block.Block[]{Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.COBBLESTONE}[ri],
                new net.minecraft.world.level.block.Block[]{Blocks.OAK_SLAB, Blocks.SPRUCE_SLAB, Blocks.COBBLESTONE_SLAB}[ri],
                Direction.SOUTH);
        if (s != null && r < 0.15) return null;
        return s;
    }

    /** Unpaved road to the highway: follows the terrain, strips trees, no asphalt. */
    private static void path(WorldGenLevel lv, Layout.Village v, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int y = lv.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        while (y > 40) {
            p.set(x, y, z);
            BlockState s = lv.getBlockState(p);
            if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) {
                lv.setBlock(p, Util.AIR, 2);
                y--;
            } else {
                break;
            }
        }
        p.set(x, y, z);
        BlockState ground = lv.getBlockState(p);
        if (!ground.getFluidState().isEmpty()) return;
        if (ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND)) {
            Util.set(lv, p, x, y, z, pathBlock(Rng.d(v.seed(), x, z, 54)));
            p.set(x, y + 1, z);
            BlockState up = lv.getBlockState(p);
            if (up.is(Blocks.GRASS) || up.is(Blocks.FERN) || up.is(Blocks.TALL_GRASS) || up.is(BlockTags.FLOWERS)) {
                lv.setBlock(p, Util.AIR, 2);
            }
        }
    }
}
