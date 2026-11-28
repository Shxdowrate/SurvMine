package ru.survmine.core;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.jetbrains.annotations.Nullable;
import ru.survmine.SurvMine;
import ru.survmine.world.SurvMineFlatGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** Определяет, активны ли механики мода (только в мирах типа SurvMine / SurvMine Flat). */
public final class SMWorld {
	private static Boolean cached;
	/** Значение, присланное сервером клиенту. */
	public static volatile boolean clientActive;

	public static void reset() {
		cached = null;
	}

	public static boolean isActive(@Nullable MinecraftServer server) {
		if (server == null) return false;
		if (cached == null) {
			ServerLevel ow = server.overworld();
			if (ow == null) return false;
			ChunkGenerator gen = ow.getChunkSource().getGenerator();
			cached = isSurvMineGenerator(gen);
			SurvMine.LOGGER.info("SurvMine: механики мода {}", cached ? "АКТИВНЫ" : "выключены (обычный мир)");
		}
		return cached;
	}

	public static boolean isSurvMineGenerator(ChunkGenerator gen) {
		return gen instanceof SurvMineFlatGenerator || gen instanceof NoiseBasedChunkGenerator n && n.generatorSettings().is(WorldTypes.NOISE);
	}

	public static boolean isActive(@Nullable Level level) {
		if (level == null) return false;
		if (level instanceof ServerLevel sl) return isActive(sl.getServer());
		return clientActive;
	}

	/** Механики поселения работают только в верхнем мире. */
	public static boolean isSettlementLevel(Level level) {
		return isActive(level) && level.dimension() == Level.OVERWORLD;
	}
}
