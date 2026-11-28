package ru.survmine.zombie;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import ru.survmine.core.SMWorld;
import ru.survmine.settlement.Settlement;
import ru.survmine.settlement.SettlementData;

/** Ночные орды и дневные «бродяги». */
public final class HordeManager {
	private HordeManager() {
	}

	public static final String HORDE_TAG = "survmine_horde";
	private static int remaining;
	private static int waveTimer;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(HordeManager::tick);
	}

	public static int hordeSize(Settlement s) {
		return Math.min(40, 4 + s.dayCount / 2 + s.residents.size() / 2);
	}

	private static void tick(MinecraftServer server) {
		if (!SMWorld.isActive(server)) return;
		ServerLevel level = server.overworld();
		Settlement s = SettlementData.of(level);
		long time = level.getOverworldClockTime();
		long day = time / 24000L, tod = time % 24000L;
		if (s.founded && tod >= 13000 && tod < 13100 && s.lastHordeDay != day && server.getTickCount() % 20 == 0) {
			s.lastHordeDay = day;
			remaining = hordeSize(s);
			waveTimer = 0;
			s.announce(level, "Наступает ночь… Орда из ~" + remaining + " зомби идёт к поселению! Закройте ворота.", ChatFormatting.DARK_RED);
			SettlementData.dirty(server);
		}
		if (remaining > 0 && --waveTimer <= 0) {
			waveTimer = 200;
			int n = Math.min(remaining, 5);
			int spawned = spawnGroup(level, s, n);
			remaining -= Math.max(spawned, 1);
		}
		if (s.founded && tod == 23500 && s.lastHordeDay == day) {
			s.hordesSurvived++;
			s.log("Ночь пережита. Пережито орд: " + s.hordesSurvived);
		}
		// дневные бродяги возле игроков вне поселения
		if (server.getTickCount() % 600 == 0) {
			RandomSource rnd = level.getRandom();
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (p.level() != level || p.isCreative() || p.isSpectator()) continue;
				if (s.inTerritory(p.blockPosition())) continue;
				if (rnd.nextFloat() > 0.3f) continue;
				int near = level.getEntitiesOfClass(Zombie.class, new AABB(p.blockPosition()).inflate(48)).size();
				if (near >= 8) continue;
				int count = 1 + rnd.nextInt(2);
				for (int i = 0; i < count; i++) {
					double a = rnd.nextDouble() * Math.PI * 2;
					int dist = 24 + rnd.nextInt(16);
					BlockPos pos = surface(level, p.blockPosition().offset((int)(Math.cos(a) * dist), 0, (int)(Math.sin(a) * dist)));
					if (pos != null && !s.inTerritory(pos)) EntityType.ZOMBIE.spawn(level, pos, EntitySpawnReason.EVENT);
				}
			}
		}
	}

	private static BlockPos surface(ServerLevel level, BlockPos p) {
		if (!level.isLoaded(p)) return null;
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
		BlockPos pos = new BlockPos(p.getX(), y, p.getZ());
		if (!level.getBlockState(pos.below()).getFluidState().isEmpty()) return null;
		return pos;
	}

	public static int spawnGroup(ServerLevel level, Settlement s, int n) {
		RandomSource rnd = level.getRandom();
		int radius = 24;
		if (s.territory != null) radius = Math.max(s.territory.w, s.territory.h) / 2 + 28;
		double a = rnd.nextDouble() * Math.PI * 2;
		int spawned = 0;
		for (int i = 0; i < n * 3 && spawned < n; i++) {
			double aa = a + (rnd.nextDouble() - 0.5) * 0.6;
			int dist = radius + rnd.nextInt(12);
			BlockPos pos = surface(level, s.center.offset((int)(Math.cos(aa) * dist), 0, (int)(Math.sin(aa) * dist)));
			if (pos == null || s.inTerritory(pos)) continue;
			Zombie z = EntityType.ZOMBIE.spawn(level, pos, EntitySpawnReason.EVENT);
			if (z != null) {
				z.addTag(HORDE_TAG);
				z.setPersistenceRequired();
				spawned++;
			}
		}
		return spawned;
	}
}
