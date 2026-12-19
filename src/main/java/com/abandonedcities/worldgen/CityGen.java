package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * One column of a city: roads (avenues with markings, crosswalks, medians), raised sidewalks with
 * lamps and trees, abandoned vehicles, the lake, and the parcels (delegated to Buildings).
 * Roadway surface = city level L, sidewalks and building plots = L + 1.
 */
final class CityGen {
    private CityGen() {}

    static double wild(Layout.City c, int x, int z) {
        double n = Noise.fbm2(c.seed() ^ 0x77L, x / 70.0, z / 70.0, 2);
        return Math.max(0, Math.min(1, (n - 0.42) * 2.5));
    }

    private static BlockState S(Block b) { return b.defaultBlockState(); }

    static int sw(int w) { return w <= 13 ? 3 : 4; }
    static int hr(int w) { return w / 2 - sw(w); }

    private static int crossDist(int[] pos, int[] wid, int u) {
        int best = 1 << 20;
        for (int i = 0; i < pos.length; i++) best = Math.min(best, Math.abs(u - pos[i]) - wid[i] / 2);
        return best;
    }

    static void column(WorldGenLevel lv, Layout lay, Layout.City c, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int L = c.level();
        int top = lv.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        Util.clear(lv, p, x, L + 1, top, z);
        double wild = wild(c, x, z);
        Layout.Lake lake = c.lake();
        int ri = c.roadX(x), rj = c.roadZ(z);
        boolean isRoad = ri >= 0 || rj >= 0;

        if (lake != null && lake.contains(x, z, 0)) {
            Util.set(lv, p, x, L - 6, z, S(Blocks.SAND));
            for (int y = L - 5; y < L; y++) Util.set(lv, p, x, y, z, S(Blocks.WATER));
            if (isRoad) road(lv, p, c, x, z, ri, rj, wild); else Util.set(lv, p, x, L, z, Util.AIR);
            return;
        }
        if (lake != null && !isRoad && lake.contains(x, z, 5)) {
            Util.set(lv, p, x, L, z, S(Blocks.SAND));
            return;
        }
        if (isRoad) {
            road(lv, p, c, x, z, ri, rj, wild);
            return;
        }
        Layout.Parcel pc = lay.parcelAt(c, x, z);
        if (pc == null) {
            Util.set(lv, p, x, L + 1, z, S(Blocks.GRASS_BLOCK));
            return;
        }
        Layout.Lot lot = lay.lotOf(c, pc);
        if (lake != null && touchesLake(lake, pc)) {
            lot = new Layout.Lot(Layout.K_PARK, lot.x0(), lot.z0(), lot.x1(), lot.z1(), lot.key(), lot.zone(), 0, 0, lot.dm());
        }
        Buildings.column(lv, p, c, lot, x, z, wild);
    }

    private static boolean touchesLake(Layout.Lake lake, Layout.Parcel pc) {
        int mx = (pc.x0() + pc.x1()) / 2, mz = (pc.z0() + pc.z1()) / 2;
        int[] xs = {pc.x0(), mx, pc.x1()}, zs = {pc.z0(), mz, pc.z1()};
        for (int xx : xs) for (int zz : zs) if (lake.contains(xx, zz, 8)) return true;
        return false;
    }

    // ------------------------------------------------------------------ roads

    private static void road(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.City c, int x, int z,
                             int ri, int rj, double wild) {
        int L = c.level(), G = L + 1;
        long cs = c.seed();
        double r = Rng.d(cs, x, z, 11);
        double dec = 0.03 + 0.28 * wild;

        if (ri >= 0 && rj >= 0) { // intersection
            int aX = x - c.xs()[ri], aZ = z - c.zs()[rj];
            int hX = hr(c.xw()[ri]), hZ = hr(c.zw()[rj]);
            if (Math.abs(aX) > hX && Math.abs(aZ) > hZ) {
                walkway(lv, p, c, x, z, wild);
                if (Math.abs(aX) == hX + 1 && Math.abs(aZ) == hZ + 1) { // traffic light
                    for (int dy = 1; dy <= 5; dy++) Util.set(lv, p, x, G + dy, z, S(Blocks.COBBLESTONE_WALL));
                    Util.set(lv, p, x, G + 6, z, S(Blocks.BLACK_CONCRETE));
                    Util.set(lv, p, x, G + 7, z, S(Rng.d(cs, x, z, 120) < 0.5 ? Blocks.RED_CONCRETE : Blocks.GRAY_CONCRETE));
                }
            } else {
                BlockState s = Util.asphalt(r, dec);
                Util.set(lv, p, x, L, z, s);
                if (s.is(Blocks.GRASS_BLOCK)) weeds(lv, p, cs, x, L + 1, z);
                debris(lv, p, cs, x, L + 1, z, wild);
            }
            return;
        }

        boolean alongZ = ri >= 0;
        int w = alongZ ? c.xw()[ri] : c.zw()[rj];
        int a = alongZ ? x - c.xs()[ri] : z - c.zs()[rj];
        int u = alongZ ? z : x;
        int[] cp = alongZ ? c.zs() : c.xs(), cw = alongZ ? c.zw() : c.xw();
        int roadId = alongZ ? ri : 100 + rj;
        int h = hr(w), aa = Math.abs(a);
        boolean median = w == 23;

        streetTrees(lv, p, c, a, u, x, z, h, median, roadId, G);

        if (aa > h) { // sidewalk
            walkway(lv, p, c, x, z, wild);
            int ps = aa - h;
            if (ps == 1 && Math.floorMod(u + (a > 0 ? 0 : 10), 20) == 0 && Rng.d(cs, u / 20, roadId * 2L + (a > 0 ? 1 : 0), 124) < 0.75) {
                for (int dy = 1; dy <= 5; dy++) Util.set(lv, p, x, G + dy, z, S(Blocks.COBBLESTONE_WALL));
                if (Rng.d(cs, x, z, 121) < 0.3) Util.set(lv, p, x, G + 6, z, S(Blocks.LANTERN));
            } else if (ps == 1 && Rng.d(cs, x, z, 125) < 0.008) {
                Util.set(lv, p, x, G + 1, z, S(Blocks.RED_CONCRETE)); // hydrant
            } else if (ps == sw(w) && Rng.d(cs, x, z, 128) < 0.01) {
                Util.set(lv, p, x, G + 1, z, S(Blocks.SPRUCE_STAIRS)); // bench / bin
            }
            return;
        }

        if (median && aa <= 1) { // planted median strip
            Util.set(lv, p, x, L, z, S(Blocks.DIRT));
            Util.set(lv, p, x, G, z, S(r < 0.1 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK));
            weeds(lv, p, cs, x, G + 1, z);
            return;
        }

        int pp = aa - (median ? 2 : 1);
        int m = Math.floorMod(pp, 3);
        int cd = crossDist(cp, cw, u);
        BlockState s;
        if (!median && aa == 0) {
            s = r > dec ? S(Blocks.YELLOW_CONCRETE) : Util.asphalt(r, dec);
        } else if (cd >= 1 && cd <= 3) {
            s = ((a & 1) == 0 && r > dec * 0.5) ? S(Blocks.WHITE_CONCRETE) : Util.asphalt(r, dec);
        } else if (m == 2) {
            boolean edge = aa == h;
            s = (r > dec && (edge || Math.floorMod(u, 6) < 3)) ? S(Blocks.WHITE_CONCRETE) : Util.asphalt(r, dec);
        } else {
            s = Util.asphalt(r, dec);
        }
        Util.set(lv, p, x, L, z, s);
        if (s.is(Blocks.GRASS_BLOCK)) weeds(lv, p, cs, x, L + 1, z);
        debris(lv, p, cs, x, L + 1, z, wild);

        if (m < 2) { // an abandoned vehicle in this lane
            int slot = Math.floorDiv(u, 14), off = Math.floorMod(u, 14);
            int laneId = (a > 0 ? 1 : 0) + 2 * Math.floorDiv(pp, 3);
            long vk = Rng.h(cs, roadId * 8L + laneId, slot, 126);
            int kind = Vehicles.kind(vk);
            int uu = off - 3;
            if (uu >= 0 && uu < Vehicles.length(kind) && Rng.d(vk, 2, 2, 2) < 0.12 + 0.25 * wild
                    && crossDist(cp, cw, slot * 14 + 7) >= 9) {
                for (int dy = 1; dy <= 3; dy++) {
                    BlockState st = Vehicles.block(vk, kind, uu, m, dy);
                    if (st != null) Util.set(lv, p, x, L + dy, z, st);
                }
            }
        }
    }

    /** Raised pavement: base block at L, surface at L + 1. */
    private static void walkway(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.City c, int x, int z, double wild) {
        long cs = c.seed();
        int L = c.level();
        double r = Rng.d(cs, x, z, 12);
        BlockState s = S(((x + z) & 7) == 0 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE);
        s = Util.wear(s, r, wild);
        Util.set(lv, p, x, L, z, S(Blocks.STONE));
        Util.set(lv, p, x, L + 1, z, s);
        if (s.is(Blocks.GRASS_BLOCK)) weeds(lv, p, cs, x, L + 2, z);
    }

    private static void weeds(WorldGenLevel lv, BlockPos.MutableBlockPos p, long cs, int x, int y, int z) {
        BlockState pl = Util.plant(Rng.d(cs, x, z, 14));
        if (pl != null) Util.set(lv, p, x, y, z, pl);
    }

    private static void debris(WorldGenLevel lv, BlockPos.MutableBlockPos p, long cs, int x, int y, int z, double wild) {
        if (Rng.d(cs, x, z, 127) < 0.004 + 0.01 * wild) {
            Util.set(lv, p, x, y, z, S(Rng.d(cs, x, z, 129) < 0.5 ? Blocks.COBBLESTONE : Blocks.GRAVEL));
        }
    }

    /** Street trees along the sidewalks (and in the median of giant avenues); canopies overhang the lanes. */
    private static void streetTrees(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.City c, int a, int u,
                                    int x, int z, int h, boolean median, int roadId, int G) {
        int[] lat = median ? new int[]{h + 2, -(h + 2), 0} : new int[]{h + 2, -(h + 2)};
        for (int side = 0; side < lat.length; side++) {
            int la = lat[side];
            if (Math.abs(a - la) > 3) continue;
            int period = la == 0 ? 12 : 14;
            int off = side * 5;
            int k = (int) Math.round((u - off - 7) / (double) period);
            int ut = off + 7 + k * period;
            if (Math.abs(u - ut) > 3) continue;
            long tk = Rng.h(c.seed(), roadId * 3L + side, k, 123);
            if (Rng.d(tk, 1, 1, 1) > 0.55) continue;
            boolean roadway = Math.abs(a) <= h && !(median && Math.abs(a) <= 1);
            for (int dy = 1; dy <= Trees.maxDy(tk); dy++) {
                BlockState st = Trees.block(tk, a, u, la, ut, dy);
                if (st == null) continue;
                if (roadway && dy < 4) continue;
                Util.set(lv, p, x, G + dy, z, st);
            }
        }
    }
}
