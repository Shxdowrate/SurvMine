package ru.survmine.entity;

import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import ru.survmine.cold.ColdSystem;
import ru.survmine.core.SMWorld;
import ru.survmine.settlement.*;
import ru.survmine.task.Task;

/** «Мозг» жителя: потребности, очереди задач, роли. */
public final class SettlerBrain {
	private SettlerBrain() {
	}

	public static void tick(SettlerEntity e, ServerLevel level) {
		if (!SMWorld.isSettlementLevel(level)) {
			e.setStatus("");
			return;
		}
		Settlement s = SettlementData.of(level);
		switch (e.role()) {
			case WANDERER -> wanderer(e, level, s);
			case APPLICANT -> applicant(e, level, s);
			case RESIDENT -> resident(e, level, s);
			case LEAVING -> leaving(e, level, s);
			case TRADER -> trader(e, level, s);
		}
	}

	private static void wanderer(SettlerEntity e, ServerLevel level, Settlement s) {
		if (!s.founded || e.tickCount % 40 != 0) return;
		Resident r = Dossier.generate(e.getRandom(), e.getUUID(), s.dayCount);
		e.setSkin(r.skin);
		e.setCustomName(Component.literal(r.name));
		e.setCustomNameVisible(true);
		s.applicants.put(r.id, r);
		e.setRole(SettlerEntity.Role.APPLICANT);
		s.announce(level, r.name + " хочет присоединиться к поселению — изучите досье в таверне.", ChatFormatting.AQUA);
		SettlementData.dirty(level.getServer());
	}

	private static BlockPos waitingPoint(Settlement s) {
		var v = s.ofType(BuildingType.VESTIBULE);
		if (!v.isEmpty()) return v.get(0).center();
		Building t = s.tavern();
		return t != null ? t.flag : s.center;
	}

	private static void applicant(SettlerEntity e, ServerLevel level, Settlement s) {
		Resident r = s.applicants.get(e.getUUID());
		if (r == null) {
			e.setRole(s.residents.containsKey(e.getUUID()) ? SettlerEntity.Role.RESIDENT : SettlerEntity.Role.LEAVING);
			return;
		}
		r.lastPos = e.blockPosition();
		r.loaded = true;
		if (e.combatActive) {
			e.setStatus("Спасается от зомби!");
			return;
		}
		BlockPos p = waitingPoint(s);
		if (e.walkTo(p, 3.0, 0.9)) {
			e.setStatus("Ждёт решения");
			r.status = s.ofType(BuildingType.VESTIBULE).isEmpty() ? "Ждёт у таверны" : "Ждёт в тамбуре";
		} else {
			e.setStatus("Идёт к поселению");
			r.status = "Идёт к поселению";
		}
	}

	private static void leaving(SettlerEntity e, ServerLevel level, Settlement s) {
		e.leavingTicks++;
		e.setStatus("Уходит");
		Vec3 c = Vec3.atCenterOf(s.center);
		Vec3 away = e.position().subtract(c);
		if (away.lengthSqr() < 1) away = new Vec3(1, 0, 0);
		Vec3 target = c.add(away.normalize().scale(80));
		if (e.tickCount % 60 == 0) e.getNavigation().moveTo(target.x, e.getY(), target.z, 0.9);
		if (e.leavingTicks > 1200 || e.distanceToSqr(c) > 70 * 70) {
			e.dropInventory();
			e.discard();
		}
	}

	private static void trader(SettlerEntity e, ServerLevel level, Settlement s) {
		e.traderTicks++;
		e.setStatus(e.goldOnly ? "Торговец (только золото)" : "Торговец");
		if (e.combatActive) return;
		Building t = s.tavern();
		BlockPos p = t != null ? t.flag : s.center;
		e.walkTo(p, 4.0, 0.8);
		if (e.traderTicks > 2400 && level.isDarkOutside() || e.traderTicks > 24000) {
			if (e.getTradingPlayer() == null) {
				s.log("Торговец " + e.getName().getString() + " ушёл");
				e.setRole(SettlerEntity.Role.LEAVING);
			}
		}
	}

	private static void run(SettlerEntity e, String key, Supplier<Exec> f, Resident r, Settlement s, Task t) {
		if (!key.equals(e.execKey) || e.exec == null) {
			if (e.exec != null) e.exec.stop();
			e.exec = f.get();
			e.execKey = key;
		}
		boolean done = e.exec.tick();
		String st = e.exec.status();
		r.status = st;
		e.setStatus(st);
		if (done) {
			e.exec.stop();
			e.exec = null;
			e.execKey = "";
			if (t != null) {
				s.finishTask(r, t);
				SettlementData.dirty(e.serverLevel().getServer());
			}
		}
	}

	private static long foodCheckTime;
	private static boolean foodCached;

	private static boolean foodAvailable(SettlerEntity e, ServerLevel level, Settlement s) {
		if (e.countItem(Execs::isFood) > 0) return true;
		if (level.getGameTime() - foodCheckTime > 100) {
			foodCheckTime = level.getGameTime();
			foodCached = Warehouse.count(level, s, Execs::isFood) > 0;
		}
		return foodCached;
	}

	private static void resident(SettlerEntity e, ServerLevel level, Settlement s) {
		Resident r = s.residents.get(e.getUUID());
		if (r == null) {
			e.setRole(SettlerEntity.Role.LEAVING);
			return;
		}
		r.loaded = true;
		if (e.tickCount % 20 == 0) needs(e, level, s, r);
		if (e.combatActive) {
			r.status = "В бою!";
			e.setStatus(r.status);
			return;
		}
		boolean night = level.isDarkOutside();
		Task t = s.currentTask(r);
		if (e.isSleeping()) {
			if (!night && r.energy > 30 || e.tickCount % 20 == 0 && Execs.nightOk(s, t)) {
				e.stopSleeping();
			} else {
				r.status = "Спит";
				e.setStatus(r.status);
				return;
			}
		}
		if (r.hunger < 30 && foodAvailable(e, level, s)) {
			run(e, "eat", () -> new Execs.Eat(e, r), r, s, null);
			return;
		}
		if (t == null && !night && e.tickCount % 20 == 0) t = s.claimGlobal(r);
		if (night && !Execs.nightOk(s, t) && s.founded) {
			run(e, "sleep", () -> new Execs.Sleep(e, r), r, s, null);
			return;
		}
		if (t != null) {
			final Task task = t;
			run(e, "task:" + t.id, () -> Execs.forTask(e, r, task), r, s, task);
			return;
		}
		run(e, "idle", () -> new Execs.Idle(e, r), r, s, null);
	}

	/** Раз в секунду: голод, усталость, холод, побег. */
	private static void needs(SettlerEntity e, ServerLevel level, Settlement s, Resident r) {
		r.lastPos = e.blockPosition();
		boolean working = e.exec != null && e.execKey.startsWith("task:");
		r.hunger = Math.max(0, r.hunger - (working ? 0.09f : 0.055f));
		if (e.isSleeping()) r.energy = Math.min(100, r.energy + 0.45f);
		else r.energy = Math.max(0, r.energy - 0.08f);
		boolean inside = s.inTerritory(e.blockPosition());
		float warm = 0;
		for (EquipmentSlot sl : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack st = e.getItemBySlot(sl);
			warm += ru.survmine.core.ModItems.warmth(st);
		}
		r.cold = Math.max(0, Math.min(100, r.cold + ColdSystem.coldDelta(level, e.blockPosition(), inside, warm)));
		if (r.cold >= 100) {
			r.freezingTicks += 20;
			if (e.tickCount % 80 == 0) e.hurtServer(level, level.damageSources().freeze(), 1f);
		} else r.freezingTicks = Math.max(0, r.freezingTicks - 40);
		if (r.hunger <= 0) r.starvingTicks += 20;
		else r.starvingTicks = Math.max(0, r.starvingTicks - 40);

		// побег вместо смерти от голода/холода
		if (r.starvingTicks > 12000 && e.getRandom().nextInt(30) == 0) {
			SettlementService.escape(level, s, r, "голод");
			return;
		}
		if (r.freezingTicks > 2400 && e.getRandom().nextInt(20) == 0) {
			SettlementService.escape(level, s, r, "невыносимый холод");
			return;
		}
		if (e.getHealth() < e.getMaxHealth() && r.hunger > 50 && e.tickCount % 100 == 0) e.heal(1f);
		if (e.tickCount % 200 == 0) SettlementData.dirty(level.getServer());
	}
}
