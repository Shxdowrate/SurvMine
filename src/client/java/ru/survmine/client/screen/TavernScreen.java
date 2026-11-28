package ru.survmine.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;
import ru.survmine.settlement.BuildingType;
import ru.survmine.settlement.Skill;
import ru.survmine.task.TaskType;

/** Полная панель управления поселением (открывается в таверне). */
public class TavernScreen extends SmScreen {
	private static final String[] TABS = {"Обзор", "Жители", "Заявки", "Задачи", "Здания", "Склад", "Чертежи", "Журнал"};
	private int tab;
	private String selResident = "";
	private String selApplicant = "";
	private int selBuilding = -1;
	private double scroll, scroll2;
	private int x0, y0, w, h;
	private EditBox nameBox;
	private boolean renaming;

	public TavernScreen(@Nullable Screen parent) {
		super(Component.literal("Таверна"), parent);
	}

	public TavernScreen(@Nullable Screen parent, int tab) {
		this(parent);
		this.tab = tab;
	}

	@Override
	protected void init() {
		w = Math.min(width - 16, 470);
		h = Math.min(height - 16, 290);
		x0 = (width - w) / 2;
		y0 = (height - h) / 2;
		nameBox = new EditBox(font, x0 + 10, y0 + 60, 160, 16, Component.literal("Имя"));
		nameBox.setMaxLength(32);
		nameBox.visible = false;
		addRenderableWidget(nameBox);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (x > x0 + w * 0.42 && tab != 3 && tab != 5 && tab != 6 && tab != 7) scroll2 = Math.max(0, scroll2 - sy * 12);
		else scroll = Math.max(0, scroll - sy * 12);
		return true;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		CompoundTag s = ClientState.snap;
		Ui.frame(g, x0, y0, w, h);
		Ui.header(g, font, "⌂ " + s.getStringOr("name", "Поселение") + " — день " + s.getIntOr("day", 0), x0, y0, w);
		String right = "Жителей: " + ClientState.list("residents").size() + "   ⛃ " + s.getIntOr("copper", 0) + "  ◉ " + s.getIntOr("gold", 0);
		text(g, right, x0 + w - font.width(right) - 8, y0 + 5, Ui.YELLOW);
		// вкладки
		int tx = x0 + 4, ty = y0 + 21;
		for (int i = 0; i < TABS.length; i++) {
			String label = TABS[i];
			if (i == 2) {
				int n = ClientState.list("applicants").size();
				if (n > 0) label += " (" + n + ")";
			}
			int tw = font.width(label) + 10;
			boolean sel = i == tab;
			boolean hv = hover(tx, ty, tw, 14);
			g.fill(tx, ty, tx + tw, ty + 14, sel ? 0xFF4A3A22 : hv ? 0xFF33291A : 0xFF201B13);
			if (sel) g.fill(tx, ty + 12, tx + tw, ty + 14, Ui.ACCENT);
			text(g, label, tx + 5, ty + 3, sel ? 0xFFFFF0C0 : Ui.DIM);
			final int idx = i;
			hots.add(new Hot(tx, ty, tw, 14, () -> {
				tab = idx;
				scroll = scroll2 = 0;
				renaming = false;
			}, clipY0, clipY1));
			tx += tw + 2;
		}
		nameBox.visible = renaming && tab == 0;
		int cx = x0 + 6, cy = y0 + 40, cw = w - 12, ch = h - 46;
		switch (tab) {
			case 0 -> overview(g, s, cx, cy, cw, ch);
			case 1 -> residents(g, cx, cy, cw, ch);
			case 2 -> applicants(g, cx, cy, cw, ch);
			case 3 -> tasks(g, cx, cy, cw, ch);
			case 4 -> buildings(g, cx, cy, cw, ch);
			case 5 -> storage(g, s, cx, cy, cw, ch);
			case 6 -> blueprints(g, cx, cy, cw, ch);
			case 7 -> log(g, cx, cy, cw, ch);
		}
	}

	// ------------------------------------------------------------------ обзор
	private void overview(GuiGraphicsExtractor g, CompoundTag s, int x, int y, int w, int h) {
		Ui.panel(g, x, y, w, h);
		boolean founded = s.getBooleanOr("founded", false);
		int yy = y + 6;
		textS(g, founded ? "Поселение основано" : "Поселение НЕ основано", x + 8, yy, founded ? Ui.GREEN : Ui.RED);
		yy += 14;
		if (renaming) {
			nameBox.setX(x + 8);
			nameBox.setY(yy);
			button(g, x + 174, yy, 70, 16, "Сохранить", () -> {
				act("rename_settlement", tag("name", nameBox.getValue()));
				renaming = false;
			});
			yy += 22;
		} else {
			button(g, x + 8, yy, 110, 16, "Переименовать", () -> {
				renaming = true;
				nameBox.setValue(s.getStringOr("name", ""));
				setFocused(nameBox);
			});
			button(g, x + 124, yy, 130, 16, founded ? "Обновить границы" : "Основать поселение", () -> act("found", new CompoundTag()));
			yy += 22;
		}
		if (!founded) {
			yy += wrap(g, "Чтобы основать поселение: поставьте флаг здания в таверне и назначьте ей тип «Таверна», обнесите территорию забором (заборы, стены, частокол) и поставьте в периметр модульные ворота. Затем нажмите «Основать поселение».",
				x + 8, yy, w - 16, Ui.TEXT) + 6;
		}
		long tod = s.getLongOr("tod", 0);
		String time = String.format("%02d:%02d", (int)((tod / 1000 + 6) % 24), (int)(tod % 1000 * 60 / 1000));
		boolean night = tod >= 13000 && tod < 23000;
		String[][] rows = {
			{"Время", time + (night ? "  (ночь — орда!)" : "")},
			{"Жители / кровати", ClientState.list("residents").size() + " / " + s.getIntOr("beds", 0)},
			{"Ожидают решения", String.valueOf(ClientState.list("applicants").size())},
			{"Зданий", String.valueOf(ClientState.list("buildings").size())},
			{"Территория", s.getIntOr("area", 0) + " блоков, ворот: " + s.getIntOr("gates", 0)},
			{"Повреждённых ворот/дверей", String.valueOf(s.getIntOr("damaged", 0))},
			{"Ожидаемая орда", "~" + s.getIntOr("horde", 0) + " зомби"},
			{"Пережито орд", String.valueOf(s.getIntOr("hordes", 0))},
			{"Казна (склад)", s.getIntOr("copper", 0) + " медных, " + s.getIntOr("gold", 0) + " золотых"},
			{"Задач в общей очереди", String.valueOf(ClientState.list("tasks").size())},
		};
		int col = x + w / 2 + 4;
		int ry = y + 6;
		for (String[] r : rows) {
			text(g, r[0] + ":", col, ry, Ui.DIM);
			text(g, r[1], col + 120, ry, Ui.TEXT);
			ry += 12;
		}
		int by = y + h - 24;
		button(g, x + 8, by, 110, 18, "Новая задача", () -> minecraft.setScreen(new TaskEditorScreen(this, null, -1, "")));
		button(g, x + 122, by, 100, 18, "Все ко мне", () -> act("all_follow", new CompoundTag()));
		button(g, x + 226, by, 100, 18, "Все домой", () -> act("all_home", new CompoundTag()));
		button(g, x + 330, by, Math.min(110, w - 338), 18, "Ремонт ворот", () -> act("add_task", tag("type", TaskType.REPAIR.name(), "workers", 2)));
	}

	// ------------------------------------------------------------------ жители
	private void residents(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		List<CompoundTag> list = ClientState.list("residents");
		int lw = (int)(w * 0.40);
		Ui.panel(g, x, y, lw, h);
		if (list.isEmpty()) {
			wrap(g, "Жителей пока нет. Каждое утро к поселению приходят люди — примите их во вкладке «Заявки».", x + 6, y + 6, lw - 12, Ui.DIM);
		}
		clip(g, x + 1, y + 1, x + lw - 1, y + h - 1);
		int ry = y + 3 - (int)scroll;
		for (CompoundTag r : list) {
			String id = r.getStringOr("id", "");
			if (selResident.isEmpty()) selResident = id;
			row(g, x + 3, ry, lw - 6, 24, id.equals(selResident), () -> {
				selResident = id;
				scroll2 = 0;
			});
			textS(g, Ui.trim(font, r.getStringOr("name", "?"), lw - 40), x + 8, ry + 3, Ui.TEXT);
			text(g, Ui.trim(font, r.getStringOr("status", ""), lw - 16), x + 8, ry + 13, Ui.DIM);
			if (r.getBooleanOr("armed", false)) text(g, "⚔", x + lw - 16, ry + 3, Ui.YELLOW);
			ry += 26;
		}
		unclip(g);
		CompoundTag r = ClientState.resident(selResident);
		int dx = x + lw + 4, dw = w - lw - 4;
		Ui.panel(g, dx, y, dw, h);
		if (r == null) return;
		ResidentView.draw(this, g, r, dx + 6, y + 6, dw - 12, h - 12, true, scroll2);
	}

	// ------------------------------------------------------------------ заявки
	private void applicants(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		List<CompoundTag> list = ClientState.list("applicants");
		int lw = (int)(w * 0.40);
		Ui.panel(g, x, y, lw, h);
		if (list.isEmpty()) wrap(g, "Сейчас никто не ждёт. Новые люди приходят каждое утро, если в поселении есть таверна.", x + 6, y + 6, lw - 12, Ui.DIM);
		int ry = y + 3;
		for (CompoundTag r : list) {
			String id = r.getStringOr("id", "");
			if (selApplicant.isEmpty() || ClientState.resident(selApplicant) == null) selApplicant = id;
			row(g, x + 3, ry, lw - 6, 24, id.equals(selApplicant), () -> selApplicant = id);
			textS(g, Ui.trim(font, r.getStringOr("name", "?"), lw - 16), x + 8, ry + 3, Ui.TEXT);
			text(g, Ui.trim(font, r.getStringOr("status", ""), lw - 16), x + 8, ry + 13, Ui.DIM);
			ry += 26;
		}
		CompoundTag r = ClientState.resident(selApplicant);
		int dx = x + lw + 4, dw = w - lw - 4;
		Ui.panel(g, dx, y, dw, h);
		if (r == null || list.isEmpty()) return;
		DossierScreen.drawDossier(this, g, r, dx + 6, y + 6, dw - 12);
		int by = y + h - 24;
		button(g, dx + 6, by, 100, 18, "✔ Принять", () -> act("accept", tag("uuid", selApplicant)));
		button(g, dx + 112, by, 100, 18, "✘ Отказать", () -> act("reject", tag("uuid", selApplicant)));
	}

	// ------------------------------------------------------------------ задачи
	private void tasks(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Ui.panel(g, x, y, w, h);
		List<CompoundTag> list = ClientState.list("tasks");
		text(g, "Общая очередь: задачи берут свободные жители по порядку. Личные задачи жителей — в приоритете.", x + 6, y + 5, Ui.DIM);
		button(g, x + w - 116, y + h - 22, 110, 18, "+ Новая задача", () -> minecraft.setScreen(new TaskEditorScreen(this, null, -1, "")));
		clip(g, x + 1, y + 16, x + w - 1, y + h - 26);
		int ry = y + 18 - (int)scroll;
		if (list.isEmpty()) text(g, "Очередь пуста.", x + 8, ry + 4, Ui.DIM);
		int i = 0;
		for (CompoundTag t : list) {
			int id = t.getIntOr("id", -1);
			row(g, x + 3, ry, w - 6, 26, false, null);
			textS(g, (++i) + ". " + Ui.trim(font, t.getStringOr("desc", ""), w - 150), x + 8, ry + 3, Ui.TEXT);
			List<String> names = ClientState.strings(t, "names");
			String st = t.getStringOr("state", "");
			text(g, Ui.trim(font, "☻ " + names.size() + "/" + t.getIntOr("workers", 1) + (names.isEmpty() ? "" : " " + String.join(", ", names)) + "  •  " + st, w - 150), x + 8, ry + 14, Ui.DIM);
			int bx = x + w - 60;
			mini(g, bx, ry + 7, "▲", Ui.TEXT, () -> act("move_task", tag("id", id, "dir", -1)));
			mini(g, bx + 14, ry + 7, "▼", Ui.TEXT, () -> act("move_task", tag("id", id, "dir", 1)));
			mini(g, bx + 28, ry + 7, "✕", Ui.RED, () -> act("remove_task", tag("id", id)));
			ry += 28;
		}
		unclip(g);
	}

	// ------------------------------------------------------------------ здания
	private void buildings(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		List<CompoundTag> list = ClientState.list("buildings");
		int lw = (int)(w * 0.45);
		Ui.panel(g, x, y, lw, h);
		if (list.isEmpty()) wrap(g, "Зданий нет. Поставьте флаг здания внутри постройки и выберите тип (ПКМ по флагу).", x + 6, y + 6, lw - 12, Ui.DIM);
		clip(g, x + 1, y + 1, x + lw - 1, y + h - 1);
		int ry = y + 3 - (int)scroll;
		for (CompoundTag b : list) {
			int id = b.getIntOr("id", -1);
			if (selBuilding < 0) selBuilding = id;
			row(g, x + 3, ry, lw - 6, 24, id == selBuilding, () -> {
				selBuilding = id;
				scroll2 = 0;
			});
			float eff = b.getFloatOr("eff", 0);
			textS(g, Ui.trim(font, b.getStringOr("title", "?"), lw - 70), x + 8, ry + 3, Ui.TEXT);
			Ui.bar(g, x + 8, ry + 15, lw - 70, 5, eff, Ui.effColor(eff));
			if (b.getBooleanOr("workplace", false)) text(g, "☻" + b.getIntOr("workers", 0) + "/" + b.getIntOr("maxWorkers", 0), x + lw - 52, ry + 8, Ui.DIM);
			ry += 26;
		}
		unclip(g);
		CompoundTag b = ClientState.building(selBuilding);
		int dx = x + lw + 4, dw = w - lw - 4;
		Ui.panel(g, dx, y, dw, h);
		if (b == null) return;
		FlagScreen.drawBuilding(this, g, b, dx + 6, y + 6, dw - 12, h - 36);
		int by = y + h - 24;
		int bid = b.getIntOr("id", -1);
		if (b.getBooleanOr("workplace", false)) {
			button(g, dx + 6, by, 120, 18, "Назначить работу", () -> minecraft.setScreen(new TaskEditorScreen(this, TaskType.WORK, bid, "")));
		}
		button(g, dx + 130, by, 100, 18, "Пересканировать", () -> act("rescan", tag("id", bid)));
	}

	// ------------------------------------------------------------------ склад
	private void storage(GuiGraphicsExtractor g, CompoundTag s, int x, int y, int w, int h) {
		Ui.panel(g, x, y, w, h);
		List<CompoundTag> items = ClientState.list("storage");
		text(g, "Склад поселения (сундуки и бочки складов). Свободных ячеек: " + s.getIntOr("freeSlots", 0), x + 6, y + 5, Ui.DIM);
		if (items.isEmpty()) {
			wrap(g, "Склад пуст или не построен. Назначьте зданию с сундуками тип «Склад». Пока складов нет, общими считаются сундуки таверны.", x + 8, y + 20, w - 16, Ui.TEXT);
			return;
		}
		int cols = Math.max(1, (w - 12) / 22);
		clip(g, x + 1, y + 16, x + w - 1, y + h - 1);
		int i = 0;
		for (CompoundTag it : items) {
			int ix = x + 6 + (i % cols) * 22, iy = y + 18 + (i / cols) * 22 - (int)scroll;
			var item = BuiltInRegistries.ITEM.getOptional(Identifier.tryParse(it.getStringOr("id", "")));
			if (item.isPresent()) {
				ItemStack st = new ItemStack(item.get());
				Ui.slot(g, ix, iy);
				g.item(st, ix, iy);
				int n = it.getIntOr("n", 0);
				g.itemDecorations(font, st, ix, iy, n > 999 ? (n / 1000) + "k" : String.valueOf(n));
				if (hover(ix, iy, 16, 16)) tip(ix, iy, 16, 16, st.getHoverName().getString() + " ×" + n);
			}
			i++;
		}
		unclip(g);
	}

	// ------------------------------------------------------------------ чертежи
	private void blueprints(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Ui.panel(g, x, y, w, h);
		List<CompoundTag> list = ClientState.list("blueprints");
		int yy = y + 6;
		yy += wrap(g, "Чертёжный планшет: в режиме «Копирование» отметьте два угла здания (ПКМ и Shift+ПКМ) и сохраните. В режиме «Разметка» выберите чертёж и ПКМ по земле — жители построят его по плану. Нехватку блоков сообщат, а крафтовые (двери, сундуки, кровати) закажут в производственном цехе.",
			x + 8, yy, w - 16, Ui.DIM) + 4;
		clip(g, x + 1, yy, x + w - 1, y + h - 1);
		int ry = yy - (int)scroll;
		if (list.isEmpty()) text(g, "Сохранённых чертежей нет.", x + 8, ry + 2, Ui.TEXT);
		for (CompoundTag b : list) {
			row(g, x + 3, ry, w - 6, 22, false, null);
			int[] sz = b.getIntArray("size").orElse(new int[]{0, 0, 0});
			String name = b.getStringOr("name", "?");
			textS(g, name, x + 8, ry + 3, Ui.TEXT);
			text(g, sz[0] + "×" + sz[1] + "×" + sz[2] + ", блоков: " + b.getIntOr("blocks", 0) + ", автор: " + b.getStringOr("author", "?"), x + 8, ry + 12, Ui.DIM);
			mini(g, x + w - 24, ry + 5, "✕", Ui.RED, () -> act("bp_delete", tag("name", name)));
			ry += 24;
		}
		unclip(g);
	}

	// ------------------------------------------------------------------ журнал
	private void log(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Ui.panel(g, x, y, w, h);
		clip(g, x + 1, y + 1, x + w - 1, y + h - 1);
		int yy = y + 5 - (int)scroll;
		for (String line : ClientState.strings(ClientState.snap, "log")) {
			yy += wrap(g, line, x + 6, yy, w - 12, Ui.TEXT) + 2;
		}
		unclip(g);
	}

	static String skillLine(CompoundTag r) {
		CompoundTag lv = r.getCompoundOrEmpty("levels");
		StringBuilder sb = new StringBuilder();
		for (Skill sk : Skill.values()) {
			int l = lv.getIntOr(sk.name(), 0);
			if (l > 0) {
				if (sb.length() > 0) sb.append(", ");
				sb.append(sk.title).append(" ").append(l);
			}
		}
		return sb.length() == 0 ? "нет" : sb.toString();
	}

	static String dislikes(CompoundTag r) {
		List<String> d = ClientState.strings(r, "dislikes");
		if (d.isEmpty()) return "";
		StringBuilder sb = new StringBuilder();
		for (String s : d) {
			if (sb.length() > 0) sb.append(", ");
			sb.append(BuildingType.byName(s).title);
		}
		return sb.toString();
	}
}
