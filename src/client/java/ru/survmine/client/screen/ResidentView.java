package ru.survmine.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.nbt.CompoundTag;
import ru.survmine.client.ClientState;
import ru.survmine.task.TaskType;

/** Карточка жителя: потребности, навыки, текущая задача, личная очередь и кнопки приказов. */
public final class ResidentView {
	private ResidentView() {
	}

	public static int draw(SmScreen s, GuiGraphicsExtractor g, CompoundTag r, int x, int y, int w, int h, boolean withButtons, double scroll) {
		String id = r.getStringOr("id", "");
		int yy = y;
		s.textS(g, r.getStringOr("name", "?"), x, yy, Ui.ACCENT);
		float hp = r.getFloatOr("health", -1), mhp = r.getFloatOr("maxHealth", 24);
		if (hp >= 0) s.text(g, "♥ " + Math.round(hp) + "/" + Math.round(mhp), x + w - 60, yy, Ui.RED);
		yy += 12;
		s.text(g, Ui.trim(s.font(), r.getStringOr("status", ""), w), x, yy, Ui.DIM);
		yy += 12;
		int bw = (w - 8) / 3;
		bar(s, g, x, yy, bw, "Сытость", r.getFloatOr("hunger", 100) / 100f, 0xFFD89A3A);
		bar(s, g, x + bw + 4, yy, bw, "Бодрость", r.getFloatOr("energy", 100) / 100f, 0xFF6FB7E0);
		bar(s, g, x + (bw + 4) * 2, yy, bw, "Холод", r.getFloatOr("cold", 0) / 100f, 0xFFAEE6FF);
		yy += 22;
		yy += s.wrap(g, "Навыки: " + TavernScreen.skillLine(r), x, yy, w, Ui.TEXT);
		int wage = r.getIntOr("wage", 0);
		String dis = TavernScreen.dislikes(r);
		String extra = (wage > 0 ? "Жалованье: " + wage + " медн./день" : "Работает за еду и кров") + (dis.isEmpty() ? "" : " • Не любит: " + dis)
			+ (r.contains("bed") ? " • Есть кровать" : " • §cНет кровати");
		yy += s.wrap(g, extra, x, yy, w, Ui.DIM) + 2;
		String task = r.getStringOr("task", "");
		s.text(g, "Сейчас: " + (task.isEmpty() ? "свободен (берёт задачи из общей очереди)" : Ui.trim(s.font(), task, w - 50)), x, yy, Ui.YELLOW);
		yy += 12;
		List<CompoundTag> personal = new java.util.ArrayList<>();
		var pl = r.getListOrEmpty("personalTasks");
		for (int i = 0; i < pl.size(); i++) personal.add(pl.getCompoundOrEmpty(i));
		s.text(g, "Личная очередь (" + personal.size() + "):", x, yy, Ui.TEXT);
		yy += 11;
		int listBottom = y + h - (withButtons ? 46 : 0);
		int i = 0;
		for (CompoundTag t : personal) {
			if (yy + 12 > listBottom) {
				s.text(g, "…ещё " + (personal.size() - i), x + 4, yy, Ui.DIM);
				yy += 11;
				break;
			}
			int tid = t.getIntOr("id", -1);
			s.text(g, Ui.trim(s.font(), (i + 1) + ". " + t.getStringOr("desc", "") + " " + t.getStringOr("state", ""), w - 46), x + 4, yy, Ui.TEXT);
			s.mini(g, x + w - 40, yy - 1, "▲", Ui.TEXT, () -> s.act("move_task", SmScreen.tag("id", tid, "dir", -1)));
			s.mini(g, x + w - 26, yy - 1, "✕", Ui.RED, () -> s.act("remove_task", SmScreen.tag("id", tid)));
			yy += 12;
			i++;
		}
		if (withButtons) {
			int by = y + h - 42;
			boolean following = personal.stream().anyMatch(t -> TaskType.byName(t.getStringOr("type", "")) == TaskType.FOLLOW);
			int b = (w - 8) / 3;
			s.button(g, x, by, b, 18, following ? "Стоп, домой" : "За мной (конвой)", () -> s.act("follow", SmScreen.tag("uuid", id)));
			s.button(g, x + b + 4, by, b, 18, "Собрать лут", () -> s.act("loot", SmScreen.tag("uuid", id)));
			s.button(g, x + (b + 4) * 2, by, b, 18, "Личная задача", () -> s.mc().setScreen(new TaskEditorScreen(s, null, -1, id)));
			by += 22;
			s.button(g, x, by, b, 18, "Инвентарь", () -> s.act("open_inventory", SmScreen.tag("uuid", id)));
			s.button(g, x + b + 4, by, b, 18, "Сдать вещи", () -> s.act("add_task", SmScreen.tag("type", TaskType.DEPOSIT.name(), "personal", id)));
			s.button(g, x + (b + 4) * 2, by, b, 18, "Очистить очередь", () -> s.act("clear_personal", SmScreen.tag("uuid", id)));
		}
		return yy - y;
	}

	private static void bar(SmScreen s, GuiGraphicsExtractor g, int x, int y, int w, String label, float f, int color) {
		s.text(g, label, x, y, Ui.DIM);
		Ui.bar(g, x, y + 10, w, 7, f, color);
	}

	static String uuidOf(CompoundTag r) {
		return r.getStringOr("id", "");
	}

	static boolean exists(String uuid) {
		return ClientState.resident(uuid) != null;
	}
}
