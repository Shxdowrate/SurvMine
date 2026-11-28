package ru.survmine.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import ru.survmine.task.Task;

/** Запись о жителе (или кандидате). Тело жителя — сущность SettlerEntity с тем же UUID. */
public class Resident {
	public final UUID id;
	public String name;
	public int skin;
	public final EnumMap<Skill, Integer> xp = new EnumMap<>(Skill.class);
	public float hunger = 100, energy = 100, cold = 0;
	public final List<Task> personal = new ArrayList<>();
	/** id глобальной задачи, которую сейчас выполняет житель (-1 — нет). */
	public int globalTask = -1;
	public BlockPos bed;
	public String status = "Ожидает";
	public BlockPos lastPos = BlockPos.ZERO;
	/** Требуемая плата в медных монетах в день (0 — работает за еду и кров). */
	public int wage;
	public final Set<BuildingType> dislikes = EnumSet.noneOf(BuildingType.class);
	public String story = "";
	public int starvingTicks, freezingTicks, unpaidDays, noBedNights;
	public long arrivedDay;
	public boolean loaded;

	public Resident(UUID id, String name) {
		this.id = id;
		this.name = name;
	}

	public int level(Skill s) {
		return Skill.levelFromXp(xp.getOrDefault(s, 0));
	}

	public void addXp(Skill s, int amount) {
		if (s != null) xp.merge(s, amount, Integer::sum);
	}

	/** Множитель эффективности по навыку: 1.0 на нуле, до 2.0 на 10 уровне. */
	public float skillMul(Skill s) {
		return s == null ? 1f : 1f + level(s) * 0.1f;
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putString("id", id.toString());
		t.putString("name", name);
		t.putInt("skin", skin);
		CompoundTag x = new CompoundTag();
		xp.forEach((k, v) -> x.putInt(k.name(), v));
		t.put("xp", x);
		t.putFloat("hunger", hunger);
		t.putFloat("energy", energy);
		t.putFloat("cold", cold);
		ListTag p = new ListTag();
		for (Task k : personal) p.add(k.save());
		t.put("personal", p);
		t.putInt("global", globalTask);
		if (bed != null) t.putLong("bed", bed.asLong());
		t.putString("status", status);
		t.putLong("pos", lastPos.asLong());
		t.putInt("wage", wage);
		ListTag d = new ListTag();
		for (BuildingType b : dislikes) d.add(StringTag.valueOf(b.name()));
		t.put("dislikes", d);
		t.putString("story", story);
		t.putInt("starving", starvingTicks);
		t.putInt("freezing", freezingTicks);
		t.putInt("unpaid", unpaidDays);
		t.putInt("nobed", noBedNights);
		t.putLong("arrived", arrivedDay);
		return t;
	}

	public static Resident load(CompoundTag t) {
		Resident r = new Resident(UUID.fromString(t.getStringOr("id", UUID.randomUUID().toString())), t.getStringOr("name", "Житель"));
		r.skin = t.getIntOr("skin", 0);
		CompoundTag x = t.getCompoundOrEmpty("xp");
		for (Skill s : Skill.values()) {
			int v = x.getIntOr(s.name(), 0);
			if (v > 0) r.xp.put(s, v);
		}
		r.hunger = t.getFloatOr("hunger", 100);
		r.energy = t.getFloatOr("energy", 100);
		r.cold = t.getFloatOr("cold", 0);
		ListTag p = t.getListOrEmpty("personal");
		for (int i = 0; i < p.size(); i++) r.personal.add(Task.load(p.getCompoundOrEmpty(i)));
		r.globalTask = t.getIntOr("global", -1);
		if (t.contains("bed")) r.bed = BlockPos.of(t.getLongOr("bed", 0));
		r.status = t.getStringOr("status", "");
		r.lastPos = BlockPos.of(t.getLongOr("pos", 0));
		r.wage = t.getIntOr("wage", 0);
		ListTag d = t.getListOrEmpty("dislikes");
		for (int i = 0; i < d.size(); i++) r.dislikes.add(BuildingType.byName(d.getStringOr(i, "")));
		r.story = t.getStringOr("story", "");
		r.starvingTicks = t.getIntOr("starving", 0);
		r.freezingTicks = t.getIntOr("freezing", 0);
		r.unpaidDays = t.getIntOr("unpaid", 0);
		r.noBedNights = t.getIntOr("nobed", 0);
		r.arrivedDay = t.getLongOr("arrived", 0);
		return r;
	}
}
