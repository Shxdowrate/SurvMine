package ru.survmine.task;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import ru.survmine.settlement.Building;
import ru.survmine.settlement.Settlement;

/** Задача. Хранится в данных поселения (глобальная очередь или личная очередь жителя). */
public class Task {
	public int id;
	public TaskType type;
	public CompoundTag p = new CompoundTag();
	/** Сколько жителей нужно (для глобальных задач). */
	public int workers = 1;
	public final Set<UUID> assigned = new LinkedHashSet<>();
	public String state = "В очереди";
	public int progress;
	public int goal;
	public boolean done;

	public Task(int id, TaskType type) {
		this.id = id;
		this.type = type;
	}

	public String describe(Settlement s) {
		return switch (type) {
			case WORK -> {
				Building b = s.buildings.get(p.getIntOr("building", -1));
				int dur = p.getIntOr("duration", 0);
				yield "Работать: " + (b == null ? "?" : b.displayName()) + (dur > 0 ? " (" + dur / 1200 + " мин)" : "");
			}
			case GATHER -> "Добыть: " + Resource.byName(p.getStringOr("res", "WOOD")).title + " ×" + goal + (p.getBooleanOr("convoy", false) ? " (рядом с игроком)" : "");
			case DELIVER -> "Принести: " + itemName(p.getStringOr("item", "")) + " ×" + goal + (p.getStringOr("to", "player").equals("player") ? " игроку" : " в здание");
			case BUILD -> "Построить: «" + p.getStringOr("bp", "?") + "»";
			case CRAFT -> "Скрафтить: " + itemName(p.getStringOr("item", "")) + " ×" + goal;
			case GUARD -> "Охранять " + fmt(BlockPos.of(p.getLongOr("pos", 0)));
			case FOLLOW -> "Конвой: следовать за " + p.getStringOr("name", "игроком");
			case LOOT -> "Собрать лут в радиусе " + p.getIntOr("radius", 12);
			case MOVE -> "Идти к " + fmt(BlockPos.of(p.getLongOr("pos", 0)));
			case REPAIR -> "Чинить ворота и двери";
			case DEPOSIT -> "Сдать вещи на склад";
			case REST -> "Отдыхать дома";
		};
	}

	public static String itemName(String id) {
		Identifier rl = Identifier.tryParse(id);
		if (rl == null) return id;
		return BuiltInRegistries.ITEM.getOptional(rl).map(ru.survmine.core.Names::item).orElse(id);
	}

	private static String fmt(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("id", id);
		t.putString("type", type.name());
		t.put("p", p.copy());
		t.putInt("workers", workers);
		ListTag a = new ListTag();
		for (UUID u : assigned) a.add(StringTag.valueOf(u.toString()));
		t.put("assigned", a);
		t.putString("state", state);
		t.putInt("progress", progress);
		t.putInt("goal", goal);
		t.putBoolean("done", done);
		return t;
	}

	public static Task load(CompoundTag t) {
		Task k = new Task(t.getIntOr("id", 0), TaskType.byName(t.getStringOr("type", "REST")));
		k.p = t.getCompoundOrEmpty("p").copy();
		k.workers = t.getIntOr("workers", 1);
		ListTag a = t.getListOrEmpty("assigned");
		for (int i = 0; i < a.size(); i++) {
			try {
				k.assigned.add(UUID.fromString(a.getStringOr(i, "")));
			} catch (Exception ignored) {
			}
		}
		k.state = t.getStringOr("state", "");
		k.progress = t.getIntOr("progress", 0);
		k.goal = t.getIntOr("goal", 0);
		k.done = t.getBooleanOr("done", false);
		return k;
	}
}
