package ru.survmine.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;
import ru.survmine.settlement.BuildingType;
import ru.survmine.task.TaskType;

/** Флаг здания: выбор типа и сведения о здании. */
public class FlagScreen extends SmScreen {
	private final long pos;
	private boolean choosing;
	private EditBox nameBox;
	private boolean renaming;

	public FlagScreen(@Nullable Screen parent, long pos) {
		super(Component.literal("Флаг здания"), parent);
		this.pos = pos;
	}

	@Override
	protected void init() {
		nameBox = new EditBox(font, 0, 0, 150, 16, Component.literal("Название"));
		nameBox.setMaxLength(32);
		nameBox.visible = false;
		addRenderableWidget(nameBox);
	}

	public static int drawBuilding(SmScreen s, GuiGraphicsExtractor g, CompoundTag b, int x, int y, int w, int h) {
		int yy = y;
		BuildingType type = BuildingType.byName(b.getStringOr("type", ""));
		s.textS(g, b.getStringOr("title", type.title), x, yy, Ui.ACCENT);
		yy += 12;
		yy += s.wrap(g, type.description, x, yy, w, Ui.DIM) + 4;
		float eff = b.getFloatOr("eff", 0);
		s.text(g, "Эффективность: " + pct(eff), x, yy, Ui.effColor(eff));
		Ui.bar(g, x + 110, yy, w - 110, 8, eff, Ui.effColor(eff));
		yy += 13;
		if (b.getBooleanOr("workplace", false)) {
			s.text(g, "Работников: " + b.getIntOr("workers", 0) + " / " + b.getIntOr("maxWorkers", 0) + (type.skill != null ? "   (навык: " + type.skill.title + ")" : ""), x, yy, Ui.TEXT);
			yy += 12;
		}
		if (type == BuildingType.DWELLING) {
			s.text(g, "Кроватей: " + b.getIntOr("beds", 0), x, yy, Ui.TEXT);
			yy += 12;
		}
		s.text(g, "Условия:", x, yy, Ui.DIM);
		yy += 11;
		for (String n : ClientState.strings(b, "notes")) {
			if (yy > y + h - 10) break;
			yy += s.wrap(g, n, x + 4, yy, w - 4, Ui.TEXT);
		}
		return yy - y;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int w = 320, h = 230;
		int x = (width - w) / 2, y = (height - h) / 2;
		Ui.frame(g, x, y, w, h);
		CompoundTag b = ClientState.buildingAt(pos);
		nameBox.visible = renaming;
		if (b == null || choosing) {
			Ui.header(g, font, b == null ? "Флаг здания — выберите тип" : "Сменить тип здания", x, y, w);
			int cols = 2, bw = (w - 30) / cols;
			int i = 0;
			for (BuildingType t : BuildingType.values()) {
				int bx = x + 10 + (i % cols) * (bw + 10), by = y + 26 + (i / cols) * 22;
				button(g, bx, by, bw, 18, t.title, () -> {
					act("assign_type", tag("pos", pos, "type", t.name(), "screen", "flag", "extra", tag("pos", pos)));
					choosing = false;
				});
				tip(bx, by, bw, 18, t.description);
				i++;
			}
			if (b != null) button(g, x + w - 70, y + h - 24, 60, 18, "Назад", () -> choosing = false);
			wrap(g, "Наведите на тип, чтобы увидеть описание. Любой тип подходит любому зданию, но без нужной обстановки эффективность падает.", x + 10, y + h - 46, w - 90, Ui.DIM);
			return;
		}
		Ui.header(g, font, "Здание", x, y, w);
		drawBuilding(this, g, b, x + 10, y + 24, w - 20, h - 74);
		int bid = b.getIntOr("id", -1);
		int by = y + h - 46;
		if (renaming) {
			nameBox.setX(x + 10);
			nameBox.setY(by);
			button(g, x + 166, by, 70, 16, "OK", () -> {
				act("rename_building", tag("id", bid, "name", nameBox.getValue(), "screen", "flag", "extra", tag("pos", pos)));
				renaming = false;
			});
		} else {
			button(g, x + 10, by, 96, 18, "Сменить тип", () -> choosing = true);
			button(g, x + 110, by, 96, 18, "Переименовать", () -> {
				renaming = true;
				nameBox.setValue(b.getStringOr("name", ""));
				setFocused(nameBox);
			});
			button(g, x + 210, by, 100, 18, "Пересканировать", () -> act("rescan", tag("id", bid, "screen", "flag", "extra", tag("pos", pos))));
		}
		by += 22;
		if (b.getBooleanOr("workplace", false)) button(g, x + 10, by, 140, 18, "Назначить работу", () -> minecraft.setScreen(new TaskEditorScreen(this, TaskType.WORK, bid, "")));
		button(g, x + w - 70, by, 60, 18, "Закрыть", this::onClose);
	}

	static List<CompoundTag> buildings() {
		return ClientState.list("buildings");
	}
}
