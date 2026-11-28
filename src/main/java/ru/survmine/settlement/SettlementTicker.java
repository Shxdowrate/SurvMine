package ru.survmine.settlement;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import ru.survmine.core.ModEntities;
import ru.survmine.core.ModItems;
import ru.survmine.core.SMWorld;
import ru.survmine.entity.Dossier;
import ru.survmine.entity.SettlerEntity;

/** Ежедневные события поселения: новые люди, торговцы, жалованье, сбежавшие. */
public final class SettlementTicker {
	private SettlementTicker() {
	}

	private static final String[] TOWNS = {"Северный Острог", "Ржавый Причал", "Каменка", "Озёрск", "Последний Рубеж", "Тихая Падь", "Красный Бор", "Новая Надежда"};

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SettlementTicker::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0 || !SMWorld.isActive(server)) return;
		ServerLevel level = server.overworld();
		Settlement s = SettlementData.of(level);
		if (!s.founded) return;
		long time = level.getOverworldClockTime();
		long day = time / 24000L, tod = time % 24000L;
		if (s.lastDay < 0) s.lastDay = day;
		if (day != s.lastDay) {
			s.lastDay = day;
			newDay(level, s);
		}
		if (tod >= 1000 && tod < 9000 && s.lastApplicantDay != day && s.tavern() != null && server.getTickCount() % 100 == 0) {
			int n = 1;
			Building t = s.tavern();
			if (t != null && s.workersAt(t.id) > 0 && level.getRandom().nextFloat() < 0.4f) n++;
			boolean ok = false;
			for (int i = 0; i < n; i++) ok |= spawnApplicant(level, s, null);
			if (!ok && tod < 8800) return; // место за воротами не прогружено — попробуем позже
			s.lastApplicantDay = day;
			// вернувшиеся беглецы
			Iterator<Resident> it = s.escaped.iterator();
			while (it.hasNext()) {
				Resident r = it.next();
				if (level.getRandom().nextFloat() < 0.2f) {
					it.remove();
					r.story = "Вернулся(лась) после побега. " + r.story;
					r.hunger = 35;
					r.cold = 0;
					r.starvingTicks = r.freezingTicks = r.unpaidDays = r.noBedNights = 0;
					spawnApplicant(level, s, r);
				}
			}
			while (s.escaped.size() > 20) s.escaped.remove(0);
			SettlementData.dirty(server);
		}
		if (tod >= 4000 && tod < 9000 && s.lastTraderDay != day && day >= s.nextTraderDay && server.getTickCount() % 100 == 0) {
			if (!spawnTrader(level, s) && tod < 8800) return;
			s.lastTraderDay = day;
			s.nextTraderDay = day + 2 + level.getRandom().nextInt(3);
			SettlementData.dirty(server);
		}
		// по одному зданию пересканируем раз в 5 секунд
		if (server.getTickCount() % 100 == 0 && !s.buildings.isEmpty()) {
			List<Building> list = new ArrayList<>(s.buildings.values());
			s.rescanCursor = (s.rescanCursor + 1) % list.size();
			Building b = list.get(s.rescanCursor);
			if (level.isLoaded(b.flag)) b.rescan(level);
		}
		for (Resident r : s.residents.values()) r.loaded = false;
	}

	private static void newDay(ServerLevel level, Settlement s) {
		s.dayCount++;
		s.log("Наступил день " + s.dayCount);
		RandomSource rnd = level.getRandom();
		List<Resident> list = new ArrayList<>(s.residents.values());
		for (Resident r : list) {
			// жалованье
			if (r.wage > 0) {
				int paid = Warehouse.extractCount(level, s, ModItems.COPPER_COIN, r.wage);
				if (paid < r.wage) {
					Warehouse.insert(level, s, new net.minecraft.world.item.ItemStack(ModItems.COPPER_COIN, paid));
					r.unpaidDays++;
					s.log(r.name + " не получил(а) жалованье (" + r.wage + " медн.)");
					if (r.unpaidDays >= 2 && rnd.nextFloat() < 0.5f) {
						SettlementService.escape(level, s, r, "не платили жалованье");
						continue;
					}
				} else r.unpaidDays = 0;
			}
			// кровать
			SettlementService.assignBed(level, s, r);
			if (r.bed == null) {
				r.noBedNights++;
				if (r.noBedNights >= 3 && rnd.nextFloat() < 0.4f) {
					SettlementService.escape(level, s, r, "негде спать");
				}
			} else r.noBedNights = 0;
		}
		// кандидаты, которых не приняли — уходят
		List<UUID> old = new ArrayList<>();
		for (Resident a : s.applicants.values()) if (a.arrivedDay < s.dayCount - 1) old.add(a.id);
		for (UUID id : old) {
			Resident a = s.applicants.remove(id);
			SettlerEntity e = SettlementService.findEntity(level, id);
			if (e != null) e.setRole(SettlerEntity.Role.LEAVING);
			if (a != null) s.log(a.name + " не дождался(лась) решения и ушёл(ла)");
		}
		SettlementData.dirty(level.getServer());
	}

	@Nullable
	private static BlockPos edgePos(ServerLevel level, Settlement s, int extra) {
		RandomSource rnd = level.getRandom();
		int radius = 20;
		if (s.territory != null) radius = Math.max(s.territory.w, s.territory.h) / 2 + extra;
		// предпочитаем сторону с воротами
		BlockPos base = s.center;
		if (!s.gates.isEmpty()) {
			List<Long> g = new ArrayList<>(s.gates);
			base = BlockPos.of(g.get(rnd.nextInt(g.size())));
		}
		for (int i = 0; i < 12; i++) {
			double a = rnd.nextDouble() * Math.PI * 2;
			BlockPos dir = s.gates.isEmpty() ? s.center : base;
			int dx = (int)((dir.getX() - s.center.getX()) * 0.0 + Math.cos(a) * 8), dz = (int)(Math.sin(a) * 8);
			BlockPos p = base.offset(dx, 0, dz);
			if (!s.gates.isEmpty()) {
				// чуть дальше за воротами
				double vx = base.getX() - s.center.getX(), vz = base.getZ() - s.center.getZ();
				double len = Math.max(1, Math.sqrt(vx * vx + vz * vz));
				p = base.offset((int)(vx / len * 10) + dx / 2, 0, (int)(vz / len * 10) + dz / 2);
			} else {
				p = s.center.offset((int)(Math.cos(a) * radius), 0, (int)(Math.sin(a) * radius));
			}
			if (!level.isLoaded(p)) continue;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
			BlockPos pos = new BlockPos(p.getX(), y, p.getZ());
			if (!level.getBlockState(pos.below()).getFluidState().isEmpty()) continue;
			if (s.inTerritory(pos) && !s.gates.isEmpty()) continue;
			return pos;
		}
		return null;
	}

	public static boolean spawnApplicant(ServerLevel level, Settlement s, @Nullable Resident existing) {
		BlockPos pos = edgePos(level, s, 12);
		if (pos == null) return false;
		SettlerEntity e = ModEntities.SETTLER.create(level, EntitySpawnReason.EVENT);
		if (e == null) return false;
		Resident r;
		if (existing != null) {
			r = new Resident(e.getUUID(), existing.name);
			r.skin = existing.skin;
			r.xp.putAll(existing.xp);
			r.wage = existing.wage;
			r.dislikes.addAll(existing.dislikes);
			r.story = existing.story;
		} else {
			r = Dossier.generate(level.getRandom(), e.getUUID(), s.dayCount);
		}
		r.arrivedDay = s.dayCount;
		r.status = "Идёт к поселению";
		e.setSkin(r.skin);
		e.setCustomName(Component.literal(r.name));
		e.setCustomNameVisible(true);
		e.setRole(SettlerEntity.Role.APPLICANT);
		e.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(e);
		s.applicants.put(r.id, r);
		s.announce(level, (existing != null ? "Вернулся(лась) " : "К поселению идёт ") + r.name + " — просит принять. Досье — в таверне.", ChatFormatting.AQUA);
		return true;
	}

	public static boolean spawnTrader(ServerLevel level, Settlement s) {
		BlockPos pos = edgePos(level, s, 10);
		if (pos == null) return false;
		SettlerEntity e = ModEntities.SETTLER.create(level, EntitySpawnReason.EVENT);
		if (e == null) return false;
		RandomSource rnd = level.getRandom();
		e.goldOnly = rnd.nextFloat() < 0.3f;
		String town = TOWNS[rnd.nextInt(TOWNS.length)];
		e.setCustomName(Component.literal("Торговец из «" + town + "»"));
		e.setCustomNameVisible(true);
		e.setSkin(10);
		e.setRole(SettlerEntity.Role.TRADER);
		e.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
		level.addFreshEntity(e);
		s.announce(level, "Пришёл торговец из поселения «" + town + "»" + (e.goldOnly ? " — принимает только золото" : " — принимает медь и золото") + ". Он ждёт у таверны.", ChatFormatting.GOLD);
		return true;
	}
}
