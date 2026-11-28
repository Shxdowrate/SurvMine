package ru.survmine.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;

/** Компактная панель (клавиша K): быстрые приказы жителям. */
public class CompactScreen extends SmScreen {
	private double scroll;
	private int x, y, w, h;

	public CompactScreen(@Nullable Screen parent) {
		super(Component.literal("Поселение"), parent);
	}

	@Override
	protected void init() {
		w = Math.min(width - 16, 300);
		h = Math.min(height - 16, 230);
		x = (width - w) / 2;
		y = (height - h) / 2;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll = Math.max(0, scroll - sy * 12);
		return true;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		CompoundTag s = ClientState.snap;
		Ui.frame(g, x, y, w, h);
		Ui.header(g, font, s.getStringOr("name", "Поселение") + " • день " + s.getIntOr("day", 0), x, y, w);
		long tod = s.getLongOr("tod", 0);
		boolean night = tod >= 13000 && tod < 23000;
		String info = night ? "Ночь: орда ~" + s.getIntOr("horde", 0) : "Заявок: " + ClientState.list("applicants").size() + " • задач: " + ClientState.list("tasks").size();
		text(g, info, x + w - font.width(info) - 8, y + 5, night ? Ui.RED : Ui.DIM);
		if (!s.getBooleanOr("founded", false)) {
			wrap(g, "Поселение не основано. Поставьте флаг здания в таверне, назначьте тип «Таверна», обнесите территорию забором с воротами.", x + 8, y + 26, w - 16, Ui.TEXT);
		}
		List<CompoundTag> rs = ClientState.list("residents");
		int ly = y + 22, lh = h - 50;
		clip(g, x + 2, ly, x + w - 2, ly + lh);
		int ry = ly + 2 - (int)scroll;
		for (CompoundTag r : rs) {
			String id = r.getStringOr("id", "");
			row(g, x + 4, ry, w - 8, 22, false, null);
			textS(g, Ui.trim(font, r.getStringOr("name", "?"), w - 120), x + 8, ry + 2, Ui.TEXT);
			text(g, Ui.trim(font, r.getStringOr("status", ""), w - 120), x + 8, ry + 12, Ui.DIM);
			int bx = x + w - 108;
			boolean following = r.getStringOr("task", "").startsWith("Конвой");
			mini(g, bx, ry + 5, following ? "Стоп" : "Ко мне", Ui.GREEN, () -> act("follow", tag("uuid", id)));
			mini(g, bx + 44, ry + 5, "Лут", Ui.YELLOW, () -> act("loot", tag("uuid", id)));
			mini(g, bx + 70, ry + 5, "+", Ui.BLUE, () -> minecraft.setScreen(new TaskEditorScreen(this, null, -1, id)));
			mini(g, bx + 84, ry + 5, "i", Ui.TEXT, () -> minecraft.setScreen(new ResidentScreen(this, id)));
			ry += 24;
		}
		if (rs.isEmpty() && s.getBooleanOr("founded", false)) text(g, "Жителей пока нет.", x + 8, ly + 6, Ui.DIM);
		unclip(g);
		int by = y + h - 24, bw = (w - 20) / 3;
		button(g, x + 6, by, bw, 18, "Все ко мне", () -> act("all_follow", new CompoundTag()));
		button(g, x + 10 + bw, by, bw, 18, "Все домой", () -> act("all_home", new CompoundTag()));
		button(g, x + 14 + bw * 2, by, bw, 18, "Новая задача", () -> minecraft.setScreen(new TaskEditorScreen(this, null, -1, "")));
	}
}
