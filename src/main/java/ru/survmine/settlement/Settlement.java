package ru.survmine.settlement;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import ru.survmine.task.Task;
import ru.survmine.task.TaskType;

/** Всё состояние поселения (одно на мир, общее для всех игроков). */
public class Settlement {
	public boolean founded;
	public BlockPos center = BlockPos.ZERO;
	public String name = "Поселение";
	@Nullable
	public Territory territory;
	public int nextBuildingId = 1;
	public int nextTaskId = 1;
	public final Map<Integer, Building> buildings = new LinkedHashMap<>();
	public final Map<UUID, Resident> residents = new LinkedHashMap<>();
	public final Map<UUID, Resident> applicants = new LinkedHashMap<>();
	public final List<Resident> escaped = new ArrayList<>();
	public final List<Task> globalTasks = new ArrayList<>();
	public final Map<String, Blueprint> blueprints = new LinkedHashMap<>();
	/** Урон блоков ворот/дверей: позиция → накопленный урон. */
	public final Map<Long, Integer> damage = new HashMap<>();
	public final Set<Long> gates = new HashSet<>();
	public final LinkedList<String> log = new LinkedList<>();
	public long lastDay = -1;
	public int dayCount;
	public long nextTraderDay = 2;
	public int hordesSurvived;
	public long lastHordeDay = -1, lastApplicantDay = -1, lastTraderDay = -1;
	public int rescanCursor;

	// ---------- журнал ----------
	public void log(String msg) {
		log.addFirst("[День " + dayCount + "] " + msg);
		while (log.size() > 60) log.removeLast();
	}

	public void announce(ServerLevel level, String msg, ChatFormatting color) {
		log(msg);
		Component c = Component.literal("[" + name + "] ").withStyle(ChatFormatting.GOLD).append(ru.survmine.core.Names.toComponent(msg).withStyle(color));
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.sendSystemMessage(c);
	}

	// ---------- здания ----------
	@Nullable
	public Building buildingAtFlag(BlockPos flag) {
		for (Building b : buildings.values()) if (b.flag.equals(flag)) return b;
		return null;
	}

	@Nullable
	public Building buildingContaining(BlockPos pos) {
		for (Building b : buildings.values()) if (b.contains(pos)) return b;
		return null;
	}

	public List<Building> ofType(BuildingType t) {
		List<Building> l = new ArrayList<>();
		for (Building b : buildings.values()) if (b.type == t) l.add(b);
		return l;
	}

	@Nullable
	public Building tavern() {
		for (Building b : buildings.values()) if (b.type == BuildingType.TAVERN) return b;
		return null;
	}

	public boolean inTerritory(BlockPos pos) {
		return founded && territory != null && territory.contains(pos);
	}

	public int bedsTotal() {
		int c = 0;
		for (Building b : ofType(BuildingType.DWELLING)) c += b.beds;
		return c;
	}

	public int workersAt(int buildingId) {
		int c = 0;
		for (Resident r : residents.values()) {
			Task t = currentTask(r);
			if (t != null && t.type == TaskType.WORK && t.p.getIntOr("building", -1) == buildingId) c++;
		}
		return c;
	}

	// ---------- задачи ----------
	public Task newTask(TaskType type) {
		return new Task(nextTaskId++, type);
	}

	@Nullable
	public Task globalTask(int id) {
		for (Task t : globalTasks) if (t.id == id) return t;
		return null;
	}

	/** Текущая задача жителя: сначала личная очередь, затем назначенная глобальная. */
	@Nullable
	public Task currentTask(Resident r) {
		if (!r.personal.isEmpty()) return r.personal.get(0);
		if (r.globalTask >= 0) {
			Task t = globalTask(r.globalTask);
			if (t != null && !t.done) return t;
			r.globalTask = -1;
		}
		return null;
	}

	/** Взять из глобальной очереди первую задачу, где ещё нужны работники. */
	@Nullable
	public Task claimGlobal(Resident r) {
		for (Task t : globalTasks) {
			if (t.done) continue;
			if (t.assigned.contains(r.id)) {
				r.globalTask = t.id;
				return t;
			}
			if (t.assigned.size() < t.workers) {
				if (t.type == TaskType.CRAFT && ofType(BuildingType.WORKSHOP).isEmpty()) continue;
				if (t.type == TaskType.WORK) {
					Building b = buildings.get(t.p.getIntOr("building", -1));
					if (b != null && r.dislikes.contains(b.type)) continue;
				}
				t.assigned.add(r.id);
				r.globalTask = t.id;
				return t;
			}
		}
		return null;
	}

	/** Завершить задачу для жителя. */
	public void finishTask(Resident r, Task t) {
		if (!r.personal.isEmpty() && r.personal.get(0) == t) {
			r.personal.remove(0);
		} else {
			t.assigned.remove(r.id);
			r.globalTask = -1;
			if (t.goal <= 0 || t.progress >= t.goal || t.done) {
				t.done = true;
			}
			if (t.done) {
				globalTasks.remove(t);
				for (Resident o : residents.values()) if (o.globalTask == t.id) o.globalTask = -1;
			}
		}
	}

	/** Отказаться от глобальной задачи (например, из-за голода/сна) — вернуть её в очередь. */
	public void releaseGlobal(Resident r) {
		if (r.globalTask >= 0) {
			Task t = globalTask(r.globalTask);
			if (t != null) t.assigned.remove(r.id);
			r.globalTask = -1;
		}
	}

	public void removeResident(UUID id) {
		Resident r = residents.remove(id);
		if (r != null) {
			releaseGlobal(r);
			for (Task t : globalTasks) t.assigned.remove(id);
		}
	}

	// ---------- сериализация ----------
	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putBoolean("founded", founded);
		t.putLong("center", center.asLong());
		t.putString("name", name);
		if (territory != null) t.put("territory", territory.save());
		t.putInt("nextB", nextBuildingId);
		t.putInt("nextT", nextTaskId);
		ListTag b = new ListTag();
		for (Building x : buildings.values()) b.add(x.save());
		t.put("buildings", b);
		ListTag r = new ListTag();
		for (Resident x : residents.values()) r.add(x.save());
		t.put("residents", r);
		ListTag a = new ListTag();
		for (Resident x : applicants.values()) a.add(x.save());
		t.put("applicants", a);
		ListTag e = new ListTag();
		for (Resident x : escaped) e.add(x.save());
		t.put("escaped", e);
		ListTag g = new ListTag();
		for (Task x : globalTasks) g.add(x.save());
		t.put("tasks", g);
		ListTag bp = new ListTag();
		for (Blueprint x : blueprints.values()) bp.add(x.save());
		t.put("blueprints", bp);
		long[] dk = new long[damage.size()];
		int[] dv = new int[damage.size()];
		int i = 0;
		for (Map.Entry<Long, Integer> en : damage.entrySet()) {
			dk[i] = en.getKey();
			dv[i++] = en.getValue();
		}
		t.putLongArray("dmgK", dk);
		t.putIntArray("dmgV", dv);
		t.putLongArray("gates", gates.stream().mapToLong(Long::longValue).toArray());
		ListTag l = new ListTag();
		for (String s : log) l.add(StringTag.valueOf(s));
		t.put("log", l);
		t.putLong("lastDay", lastDay);
		t.putInt("dayCount", dayCount);
		t.putLong("nextTrader", nextTraderDay);
		t.putInt("hordes", hordesSurvived);
		t.putLong("lastHorde", lastHordeDay);
		t.putLong("lastApplicant", lastApplicantDay);
		t.putLong("lastTrader", lastTraderDay);
		return t;
	}

	public void load(CompoundTag t, HolderGetter<Block> blocks) {
		founded = t.getBooleanOr("founded", false);
		center = BlockPos.of(t.getLongOr("center", 0));
		name = t.getStringOr("name", "Поселение");
		territory = t.getCompound("territory").map(Territory::load).orElse(null);
		nextBuildingId = t.getIntOr("nextB", 1);
		nextTaskId = t.getIntOr("nextT", 1);
		ListTag b = t.getListOrEmpty("buildings");
		for (int i = 0; i < b.size(); i++) {
			Building x = Building.load(b.getCompoundOrEmpty(i));
			buildings.put(x.id, x);
		}
		ListTag r = t.getListOrEmpty("residents");
		for (int i = 0; i < r.size(); i++) {
			Resident x = Resident.load(r.getCompoundOrEmpty(i));
			residents.put(x.id, x);
		}
		ListTag a = t.getListOrEmpty("applicants");
		for (int i = 0; i < a.size(); i++) {
			Resident x = Resident.load(a.getCompoundOrEmpty(i));
			applicants.put(x.id, x);
		}
		ListTag e = t.getListOrEmpty("escaped");
		for (int i = 0; i < e.size(); i++) escaped.add(Resident.load(e.getCompoundOrEmpty(i)));
		ListTag g = t.getListOrEmpty("tasks");
		for (int i = 0; i < g.size(); i++) globalTasks.add(Task.load(g.getCompoundOrEmpty(i)));
		ListTag bp = t.getListOrEmpty("blueprints");
		if (blocks != null) {
			for (int i = 0; i < bp.size(); i++) {
				try {
					Blueprint x = Blueprint.load(bp.getCompoundOrEmpty(i), blocks);
					blueprints.put(x.name, x);
				} catch (Exception ignored) {
				}
			}
		}
		long[] dk = t.getLongArray("dmgK").orElse(new long[0]);
		int[] dv = t.getIntArray("dmgV").orElse(new int[0]);
		for (int i = 0; i < Math.min(dk.length, dv.length); i++) damage.put(dk[i], dv[i]);
		for (long l : t.getLongArray("gates").orElse(new long[0])) gates.add(l);
		ListTag l = t.getListOrEmpty("log");
		for (int i = 0; i < l.size(); i++) log.add(l.getStringOr(i, ""));
		lastDay = t.getLongOr("lastDay", -1);
		dayCount = t.getIntOr("dayCount", 0);
		nextTraderDay = t.getLongOr("nextTrader", 2);
		hordesSurvived = t.getIntOr("hordes", 0);
		lastHordeDay = t.getLongOr("lastHorde", -1);
		lastApplicantDay = t.getLongOr("lastApplicant", -1);
		lastTraderDay = t.getLongOr("lastTrader", -1);
	}
}
