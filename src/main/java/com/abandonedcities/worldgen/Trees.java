package com.abandonedcities.worldgen;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Small procedural trees anchored at (ax, az): oak, birch and spruce. */
final class Trees {
    private Trees() {}

    static int maxDy(long tk) {
        return trunk(tk) + 5;
    }

    private static int trunk(long tk) { return 4 + (int) (Rng.d(tk, 1, 0, 0) * 4); }

    static BlockState block(long tk, int x, int z, int ax, int az, int dy) {
        int h = trunk(tk);
        int type = (int) (Rng.d(tk, 3, 0, 0) * 3);
        int dx = x - ax, dz = z - az;
        if (dx == 0 && dz == 0 && dy >= 1 && dy <= h) {
            Block log = type == 1 ? Blocks.BIRCH_LOG : type == 2 ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG;
            return log.defaultBlockState();
        }
        double dd = dx * dx + dz * dz;
        if (type == 2) {                       // conifer: a cone
            if (dy < 3 || dy > h + 3) return null;
            double r = (h + 3 - dy) * 0.5 + 0.4;
            if (dd <= r * r && Rng.d(tk, dx * 31 + dz, dy, 7) < 0.9) return Util.leaves(false, true);
            return null;
        }
        double r = 2 + (Rng.d(tk, 2, 0, 0) < 0.4 ? 1 : 0);
        double ddy = (dy - h) * 1.3;
        if (dy >= h - 2 && dd + ddy * ddy <= r * r + 0.5 && Rng.d(tk, dx * 31 + dz, dy, 7) < 0.88) {
            return Util.leaves(type == 1, false);
        }
        return null;
    }
}
