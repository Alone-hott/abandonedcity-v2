package com.abandonedcities.worldgen;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Abandoned vehicles: cars (5x2x2), vans (6x2x3) and box trucks (8x2x3). u = along, v = across (0..1), dy from 1. */
final class Vehicles {
    private Vehicles() {}

    private static final Block[] PAINT = {
            Blocks.RED_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA,
            Blocks.BLUE_TERRACOTTA, Blocks.WHITE_TERRACOTTA, Blocks.GREEN_TERRACOTTA, Blocks.GRAY_TERRACOTTA,
            Blocks.YELLOW_TERRACOTTA, Blocks.BLACK_TERRACOTTA, Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE,
            Blocks.WHITE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.RAW_IRON_BLOCK, Blocks.WEATHERED_COPPER,
            Blocks.OXIDIZED_COPPER, Blocks.BLACK_CONCRETE
    };
    private static final Block[] BOX = {Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.RED_CONCRETE,
            Blocks.BLUE_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.GREEN_CONCRETE};

    static final int CAR = 0, VAN = 1, TRUCK = 2;

    /** Picks a vehicle kind from a key: mostly cars. */
    static int kind(long key) {
        double r = Rng.d(key, 11, 12, 13);
        return r < 0.72 ? CAR : r < 0.87 ? VAN : TRUCK;
    }

    static int length(int kind) { return kind == CAR ? 5 : kind == VAN ? 6 : 8; }

    static BlockState block(long key, int kind, int u, int v, int dy) {
        int len = length(kind);
        if (u < 0 || u >= len || v < 0 || v > 1 || dy < 1) return null;
        BlockState body = PAINT[(int) (Rng.d(key, 1, 2, 3) * PAINT.length)].defaultBlockState();
        BlockState glass = Blocks.GRAY_STAINED_GLASS.defaultBlockState();
        BlockState wheel = Blocks.BLACK_CONCRETE.defaultBlockState();
        // a few wrecks lost their windows / hood
        boolean broken = Rng.d(key, 4, 5, 6) < 0.35;
        if (kind == CAR) {
            if (dy == 1) return (u == 1 || u == 3) ? wheel : (u == 0 && broken && v == 1) ? null : body;
            if (dy == 2) {
                if (u == 1) return broken ? null : glass;
                if (u == 2) return body;
                if (u == 3) return broken ? null : glass;
            }
            return null;
        }
        if (kind == VAN) {
            if (dy == 1) return (u == 1 || u == 4) ? wheel : body;
            if (dy == 2) return u == 1 ? (broken ? null : glass) : (u >= 2 ? body : null);
            if (dy == 3) return u >= 2 ? body : null;
            return null;
        }
        // truck: cab (u 0..2) + box (u 3..7)
        BlockState box = BOX[(int) (Rng.d(key, 7, 8, 9) * BOX.length)].defaultBlockState();
        if (dy == 1) return (u == 1 || u == 6) ? wheel : (u <= 2 ? body : box);
        if (dy == 2) return u == 1 ? (broken ? null : glass) : (u == 2 ? body : (u >= 3 ? box : null));
        if (dy == 3) return u >= 3 ? box : null;
        return null;
    }
}
