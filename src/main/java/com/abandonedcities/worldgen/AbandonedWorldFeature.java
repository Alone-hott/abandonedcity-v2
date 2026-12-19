package com.abandonedcities.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Runs once per chunk in the last decoration step and builds the part of the abandoned world that
 * lies in that chunk: city > highway > village. Only the chunk's own columns are touched.
 * Does nothing unless the world uses our generator ("Abandoned City" world type).
 */
public class AbandonedWorldFeature extends Feature<NoneFeatureConfiguration> {
    public AbandonedWorldFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.chunkGenerator() instanceof AbandonedGenerator gen)) return false;
        WorldGenLevel level = ctx.level();
        RandomState rs = level.getLevel().getChunkSource().randomState();
        Layout lay = gen.layout(rs);
        BlockPos o = ctx.origin();
        int minX = o.getX(), minZ = o.getZ();
        Layout.ChunkData cd = lay.chunkData(minX >> 4, minZ >> 4);
        double[] hit = new double[2];

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = minX + dx, z = minZ + dz;
                Layout.City c = cd.city();
                if (c != null && c.inside(x, z)) {
                    CityGen.column(level, lay, c, x, z);
                    continue;
                }
                boolean done = false;
                for (Layout.Highway h : cd.highways()) {
                    if (h.hit(x, z, Layout.HW_HALF, hit)) {
                        HighwayGen.column(level, h, x, z, (int) Math.round(hit[0]), hit[1], lay.seed);
                        done = true;
                        break;
                    }
                }
                if (done) continue;
                for (Layout.Village v : cd.villages()) {
                    if (VillageGen.column(level, v, x, z)) break;
                }
            }
        }
        return true;
    }
}
