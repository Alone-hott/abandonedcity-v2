package com.abandonedcities.worldgen;

import com.abandonedcities.AbandonedCities;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Our own world generator. It keeps the vanilla biome source (so biomes, grass colours and
 * decoration still work) but replaces the terrain: relief comes from {@link Terrain}, shaped from
 * the vanilla climate noises, with perfectly flat ground under cities and villages.
 * No caves/carvers, no vanilla structures: cities, highways and villages are built by
 * {@link AbandonedWorldFeature}.
 */
public class AbandonedGenerator extends NoiseBasedChunkGenerator {
    public static final Codec<AbandonedGenerator> CODEC = RecordCodecBuilder.create(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.getBiomeSource()),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(g -> g.generatorSettings())
    ).apply(i, i.stable(AbandonedGenerator::new)));

    private volatile Layout layout;
    private volatile RandomState layoutState;

    public AbandonedGenerator(BiomeSource source, Holder<NoiseGeneratorSettings> settings) {
        super(source, settings);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** The world plan for this world (built lazily from the world's random state). */
    Layout layout(RandomState rs) {
        Layout l = layout;
        if (l != null && layoutState == rs) return l;
        synchronized (this) {
            if (layout != null && layoutState == rs) return layout;
            long seed = rs.getOrCreateRandomFactory(new ResourceLocation(AbandonedCities.MODID, "layout"))
                    .at(0, 0, 0).nextLong();
            NoiseRouter r = rs.router();
            Terrain.Climate cl = new Terrain.Climate() {
                @Override public double continents(int x, int z) { return r.continents().compute(new DensityFunction.SinglePointContext(x, 64, z)); }
                @Override public double erosion(int x, int z) { return r.erosion().compute(new DensityFunction.SinglePointContext(x, 64, z)); }
                @Override public double weirdness(int x, int z) { return r.ridges().compute(new DensityFunction.SinglePointContext(x, 64, z)); }
            };
            layout = new Layout(seed, new Terrain(seed, cl));
            layoutState = rs;
            return layout;
        }
    }

    // ------------------------------------------------------------------ terrain

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState rs,
                                                        StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> {
            fill(chunk, rs);
            return chunk;
        }, net.minecraft.Util.backgroundExecutor());
    }

    private static final int SNOWY = 1, DESERT = 2, BEACH = 3;

    private int category(Holder<Biome> b) {
        if (b.is(Biomes.DESERT)) return DESERT;
        if (b.is(Biomes.BEACH) || b.is(Biomes.SNOWY_BEACH)) return BEACH;
        if (b.value().getBaseTemperature() < 0.15F) return SNOWY;
        return 0;
    }

    private void fill(ChunkAccess chunk, RandomState rs) {
        Layout lay = layout(rs);
        Terrain terrain = lay.terrain;
        ChunkPos cp = chunk.getPos();
        Layout.ChunkData cd = lay.chunkData(cp.x, cp.z);
        int minY = chunk.getMinBuildHeight();
        Heightmap hmFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap hmSurf = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);

        BlockState stone = Blocks.STONE.defaultBlockState(), deep = Blocks.DEEPSLATE.defaultBlockState();
        BlockState bedrock = Blocks.BEDROCK.defaultBlockState(), water = Blocks.WATER.defaultBlockState();
        BlockState sand = Blocks.SAND.defaultBlockState(), gravel = Blocks.GRAVEL.defaultBlockState();
        BlockState clay = Blocks.CLAY.defaultBlockState(), grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState(), snowBlock = Blocks.SNOW_BLOCK.defaultBlockState();
        BlockState snowLayer = Blocks.SNOW.defaultBlockState();

        int[] cat = new int[16];
        int qx0 = QuartPos.fromBlock(cp.getMinBlockX()), qz0 = QuartPos.fromBlock(cp.getMinBlockZ());
        for (int qz = 0; qz < 4; qz++) {
            for (int qx = 0; qx < 4; qx++) {
                cat[qz * 4 + qx] = category(getBiomeSource().getNoiseBiome(qx0 + qx, QuartPos.fromBlock(72), qz0 + qz, rs.sampler()));
            }
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int x = cp.getMinBlockX() + lx, z = cp.getMinBlockZ() + lz;
                int h = terrain.height(x, z, cd);
                int c = cat[(lz >> 2) * 4 + (lx >> 2)];
                BlockState top, soil;
                boolean snow = false;
                if (c == DESERT || c == BEACH) {
                    top = sand; soil = sand;
                } else if (h < Terrain.SEA - 1) {
                    double n = Noise.value2(lay.seed, x / 9.0, z / 9.0);
                    top = n < 0.35 ? gravel : (n < 0.5 && h > 50 ? clay : sand);
                    soil = top == clay ? clay : sand;
                } else if (h <= Terrain.SEA + 1) {
                    top = sand; soil = sand;
                } else if (h >= 120) {
                    top = h >= 135 ? snowBlock : stone; soil = stone;
                } else {
                    top = grass; soil = dirt;
                    snow = c == SNOWY;
                }
                for (int y = minY; y <= h; y++) {
                    BlockState s;
                    if (y == minY) s = bedrock;
                    else if (y < minY + 5 && Rng.d(lay.seed, x, y, z) < (minY + 5 - y) / 5.0) s = bedrock;
                    else if (y == h) s = top;
                    else if (y > h - 4) s = soil;
                    else if (y < -8) s = deep;
                    else if (y < 0) s = Rng.d(lay.seed, x, y, z) < (-y) / 8.0 ? deep : stone;
                    else s = stone;
                    pos.set(x, y, z);
                    chunk.setBlockState(pos, s, false);
                }
                hmFloor.update(lx, h, lz, top);
                hmSurf.update(lx, h, lz, top);
                for (int y = h + 1; y < Terrain.SEA; y++) {
                    pos.set(x, y, z);
                    chunk.setBlockState(pos, water, false);
                }
                if (h + 1 < Terrain.SEA) {
                    hmSurf.update(lx, Terrain.SEA - 1, lz, water);
                } else if (snow && h >= Terrain.SEA) {
                    pos.set(x, h + 1, z);
                    chunk.setBlockState(pos, snowLayer, false);
                    hmSurf.update(lx, h + 1, lz, snowLayer);
                }
            }
        }
    }

    // ------------------------------------------------------------------ everything vanilla we switch off

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState rs, ChunkAccess chunk) {
        // surface is laid down in fillFromNoise
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState rs, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
        // no caves
    }

    @Override
    public void createStructures(RegistryAccess access, ChunkGeneratorStructureState state, StructureManager structures,
                                 ChunkAccess chunk, StructureTemplateManager templates) {
        // no vanilla structures
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState rs) {
        Layout lay = layout(rs);
        int h = lay.terrain.height(x, z, lay.chunkData(x >> 4, z >> 4));
        boolean wet = type == Heightmap.Types.WORLD_SURFACE_WG || type == Heightmap.Types.WORLD_SURFACE
                || type == Heightmap.Types.MOTION_BLOCKING || type == Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        return (wet ? Math.max(h, Terrain.SEA - 1) : h) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState rs) {
        Layout lay = layout(rs);
        int h = lay.terrain.height(x, z, lay.chunkData(x >> 4, z >> 4));
        int min = level.getMinBuildHeight();
        BlockState[] col = new BlockState[level.getHeight()];
        for (int i = 0; i < col.length; i++) {
            int y = min + i;
            col[i] = y <= h ? Blocks.STONE.defaultBlockState()
                    : (y < Terrain.SEA ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        return new NoiseColumn(min, col);
    }
}
