package com.abandonedcities;

import com.abandonedcities.worldgen.AbandonedGenerator;
import com.abandonedcities.worldgen.AbandonedWorldFeature;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(AbandonedCities.MODID)
public class AbandonedCities {
    public static final String MODID = "abandoned_cities";

    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, MODID);
    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, MODID);

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> ABANDONED_WORLD =
            FEATURES.register("abandoned_world", () -> new AbandonedWorldFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<Codec<AbandonedGenerator>> GENERATOR =
            CHUNK_GENERATORS.register("abandoned", () -> AbandonedGenerator.CODEC);

    public AbandonedCities() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        FEATURES.register(bus);
        CHUNK_GENERATORS.register(bus);
    }
}
