package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * One column of a highway (13 wide, curved, deck height eased between the two cities).
 * Valleys and water: embankments or bridges with pillars. Hills: trenches or lit tunnels.
 */
final class HighwayGen {
    private HighwayGen() {}

    static void column(WorldGenLevel lv, Layout.Highway hw, int x, int z, int d, double s, long seed) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int Y = hw.deck(s);
        int ad = Math.abs(d);
        int u = (int) s;
        int top = lv.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int floor = lv.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);

        int clearTo = top;
        boolean tunnel = false;
        if (top > Y + 6) {
            p.set(x, Y + 6, z);
            BlockState above = lv.getBlockState(p);
            tunnel = !above.isAir() && !above.is(BlockTags.LEAVES) && !above.is(BlockTags.LOGS);
            if (tunnel) clearTo = Y + 6;
        }
        Util.clear(lv, p, x, Y + 1, clearTo, z);

        int gap = Y - floor;
        if (gap > 0 && gap <= 4) {
            for (int y = floor; y < Y; y++) Util.set(lv, p, x, y, z, Blocks.DIRT.defaultBlockState());
        } else if (gap > 4) {
            Util.set(lv, p, x, Y - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
            if ((ad == 4 || d == 0) && Math.floorMod(u, 10) == 0) {
                for (int y = floor; y < Y - 1; y++) Util.set(lv, p, x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }

        double r = Rng.d(seed, x, z, 41);
        double decay = ad >= 5 ? 0.22 : 0.07;
        BlockState st;
        if (d == 0) st = Blocks.YELLOW_CONCRETE.defaultBlockState();
        else if (ad == 3 && Math.floorMod(u, 6) < 3) st = Blocks.WHITE_CONCRETE.defaultBlockState();
        else if (ad == 6) st = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        else st = Blocks.GRAY_CONCRETE.defaultBlockState();
        if (r < decay) st = Util.asphalt(r, decay);
        Util.set(lv, p, x, Y, z, st);
        if (st.is(Blocks.GRASS_BLOCK)) {
            BlockState pl = Util.plant(Rng.d(seed, x, z, 45));
            if (pl != null) Util.set(lv, p, x, Y + 1, z, pl);
        }
        if (ad == 6 && Rng.d(seed, x, z, 42) < 0.75) {
            Util.set(lv, p, x, Y + 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
        }

        // wrecked vehicles
        int lane = -1, vv = 0;
        if (d >= 1 && d <= 2) { lane = 0; vv = d - 1; }
        else if (d >= 4 && d <= 5) { lane = 1; vv = d - 4; }
        else if (d <= -1 && d >= -2) { lane = 2; vv = d + 2; }
        else if (d <= -4 && d >= -5) { lane = 3; vv = d + 5; }
        if (lane >= 0) {
            int slot = Math.floorDiv(u, 16), off = Math.floorMod(u, 16);
            long vk = Rng.h(seed, hw.a.cx() * 31L + hw.b.cz(), slot * 4L + lane, 44);
            int kind = Vehicles.kind(vk);
            int uu = off - 4;
            if (uu >= 0 && uu < Vehicles.length(kind) && Rng.d(vk, 2, 2, 2) < 0.10) {
                for (int dy = 1; dy <= 3; dy++) {
                    BlockState vs = Vehicles.block(vk, kind, uu, vv, dy);
                    if (vs != null) Util.set(lv, p, x, Y + dy, z, vs);
                }
            }
        }

        // overhead sign gantries
        if (!tunnel) {
            int seg = Math.floorDiv(u, 400), off = Math.floorMod(u, 400);
            if (off == 100 && Rng.d(seed, seg, hw.a.cx() + hw.b.cz(), 131) < 0.6) {
                if (ad == 6) for (int dy = 1; dy <= 7; dy++) Util.set(lv, p, x, Y + dy, z, Blocks.GRAY_CONCRETE.defaultBlockState());
                if (ad <= 6) Util.set(lv, p, x, Y + 8, z, Blocks.GRAY_CONCRETE.defaultBlockState());
                if (ad <= 4) {
                    Util.set(lv, p, x, Y + 6, z, Blocks.GREEN_CONCRETE.defaultBlockState());
                    Util.set(lv, p, x, Y + 7, z, ((d & 1) == 0 && ad <= 3 ? Blocks.WHITE_CONCRETE : Blocks.GREEN_CONCRETE).defaultBlockState());
                }
            }
        }

        if (tunnel && ad == 3 && Math.floorMod(u, 8) == 0 && Rng.d(seed, x, z, 46) < 0.5) {
            Util.set(lv, p, x, Y + 5, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }
}
