package ru.survmine.net;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import ru.survmine.core.ModItems;
import ru.survmine.entity.SettlerEntity;
import ru.survmine.settlement.*;
import ru.survmine.task.Task;
import ru.survmine.zombie.HordeManager;

/** Снимок поселения для клиентских экранов. */
public final class SnapshotBuilder {
	private SnapshotBuilder() {
	}

	public static CompoundTag build(ServerPlayer p, ServerLevel level) {
		CompoundTag t = new CompoundTag();
		Settlement s = SettlementData.of(level);
		t.putBoolean("founded", s.founded);
		t.putString("name", s.name);
		t.putInt("day", s.dayCount);
		t.putLong("center", s.center.asLong());
		t.putInt("area", s.territory == null ? 0 : s.territory.count);
		t.putInt("gates", s.gates.size());
		t.putInt("horde", HordeManager.hordeSize(s));
		t.putInt("hordes", s.hordesSurvived);
		t.putInt("beds", s.bedsTotal());
		long time = level.getOverworldClockTime() % 24000L;
		t.putLong("tod", time);
		t.putBoolean("tavern", s.tavern() != null);
		t.putInt("damaged", s.damage.size());

		ListTag bl = new ListTag();
		for (Building b : s.buildings.values()) {
			CompoundTag x = b.save();
			x.putString("title", b.displayName());
			x.putInt("workers", s.workersAt(b.id));
			x.putInt("maxWorkers", b.maxWorkers());
			x.putBoolean("workplace", b.type.isWorkplace());
			bl.add(x);
		}
		t.put("buildings", bl);

		ListTag rl = new ListTag();
		for (Resident r : s.residents.values()) rl.add(resident(level, s, r));
		t.put("residents", rl);
		ListTag al = new ListTag();
		for (Resident r : s.applicants.values()) al.add(resident(level, s, r));
		t.put("applicants", al);

		ListTag gl = new ListTag();
		for (Task k : s.globalTasks) gl.add(task(s, k));
		t.put("tasks", gl);

		ListTag bp = new ListTag();
		for (Blueprint b : s.blueprints.values()) {
			CompoundTag x = new CompoundTag();
			x.putString("name", b.name);
			x.putString("author", b.author);
			x.putIntArray("size", new int[]{b.sx, b.sy, b.sz});
			x.putInt("blocks", b.solidCount());
			bp.add(x);
		}
		t.put("blueprints", bp);

		ListTag log = new ListTag();
		int i = 0;
		for (String line : s.log) {
			if (i++ >= 40) break;
			log.add(net.minecraft.nbt.StringTag.valueOf(line));
		}
		t.put("log", log);

		Map<Item, Integer> sum = Warehouse.summary(level, s);
		t.putInt("copper", sum.getOrDefault(ModItems.COPPER_COIN, 0));
		t.putInt("gold", sum.getOrDefault(ModItems.GOLD_COIN, 0));
		List<Map.Entry<Item, Integer>> items = new ArrayList<>(sum.entrySet());
		items.sort((a, b) -> b.getValue() - a.getValue());
		ListTag st = new ListTag();
		for (int k = 0; k < Math.min(60, items.size()); k++) {
			CompoundTag x = new CompoundTag();
			x.putString("id", BuiltInRegistries.ITEM.getKey(items.get(k).getKey()).toString());
			x.putInt("n", items.get(k).getValue());
			st.add(x);
		}
		t.put("storage", st);
		t.putInt("freeSlots", Warehouse.freeSlots(level, s));
		return t;
	}

	private static CompoundTag resident(ServerLevel level, Settlement s, Resident r) {
		CompoundTag x = r.save();
		Task cur = s.currentTask(r);
		x.putString("task", cur == null ? "" : cur.describe(s));
		ListTag pl = new ListTag();
		for (Task k : r.personal) pl.add(task(s, k));
		x.put("personalTasks", pl);
		CompoundTag lv = new CompoundTag();
		for (Skill sk : Skill.values()) {
			int l = r.level(sk);
			if (l > 0) lv.putInt(sk.name(), l);
		}
		x.put("levels", lv);
		SettlerEntity e = SettlementService.findEntity(level, r.id);
		if (e != null) {
			x.putInt("entity", e.getId());
			x.putFloat("health", e.getHealth());
			x.putFloat("maxHealth", e.getMaxHealth());
			x.putBoolean("armed", e.isArmed());
		}
		return x;
	}

	private static CompoundTag task(Settlement s, Task k) {
		CompoundTag x = k.save();
		x.putString("desc", k.describe(s));
		ListTag names = new ListTag();
		for (UUID u : k.assigned) {
			Resident r = s.residents.get(u);
			if (r != null) names.add(net.minecraft.nbt.StringTag.valueOf(r.name));
		}
		x.put("names", names);
		return x;
	}
}
