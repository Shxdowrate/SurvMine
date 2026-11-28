package ru.survmine.core;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import ru.survmine.SurvMine;
import ru.survmine.world.SurvMineFlatGenerator;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

public final class WorldTypes {
	/** Настройки шума мира SurvMine (копия обычного верхнего мира под своим ключом — по нему узнаём тип мира). */
	public static final ResourceKey<NoiseGeneratorSettings> NOISE = ResourceKey.create(Registries.NOISE_SETTINGS, SurvMine.id("overworld"));

	public static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, SurvMine.id("flat"), SurvMineFlatGenerator.CODEC);
	}
}
