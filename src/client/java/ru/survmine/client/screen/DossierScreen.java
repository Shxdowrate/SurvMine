package ru.survmine.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;

/** Досье пришедшего человека: навыки, требования, история. */
public class DossierScreen extends SmScreen {
	private final String uuid;

	public DossierScreen(@Nullable Screen parent, String uuid) {
		super(Component.literal("Досье"), parent);
		this.uuid = uuid;
	}

	public static int drawDossier(SmScreen s, GuiGraphicsExtractor g, CompoundTag r, int x, int y, int w) {
		int yy = y;
		s.textS(g, r.getStringOr("name", "?"), x, yy, Ui.ACCENT);
		yy += 14;
		yy += s.wrap(g, "«" + r.getStringOr("story", "") + "»", x, yy, w, Ui.TEXT) + 6;
		s.text(g, "Навыки:", x, yy, Ui.DIM);
		yy += 11;
		yy += s.wrap(g, TavernScreen.skillLine(r), x + 6, yy, w - 6, Ui.GREEN) + 4;
		s.text(g, "Требования:", x, yy, Ui.DIM);
		yy += 11;
		s.text(g, "• Кровать в жилом доме и еда на складе", x + 6, yy, Ui.TEXT);
		yy += 11;
		int wage = r.getIntOr("wage", 0);
		s.text(g, wage > 0 ? "• Жалованье: " + wage + " медн. монет в день" : "• Готов(а) работать без жалованья", x + 6, yy, wage > 0 ? Ui.YELLOW : Ui.TEXT);
		yy += 11;
		String dis = TavernScreen.dislikes(r);
		if (!dis.isEmpty()) {
			s.text(g, "• Отказывается работать: " + dis, x + 6, yy, Ui.RED);
			yy += 11;
		}
		s.text(g, "Сытость: " + Math.round(r.getFloatOr("hunger", 0)) + "%   Бодрость: " + Math.round(r.getFloatOr("energy", 0)) + "%", x + 6, yy, Ui.DIM);
		yy += 11;
		s.text(g, "Состояние: " + r.getStringOr("status", ""), x + 6, yy, Ui.DIM);
		return yy + 11 - y;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int w = 280, h = 200;
		int x = (width - w) / 2, y = (height - h) / 2;
		Ui.frame(g, x, y, w, h);
		Ui.header(g, font, "Досье кандидата", x, y, w);
		CompoundTag r = ClientState.resident(uuid);
		if (r == null) {
			text(g, "Кандидат уже ушёл или принят.", x + 10, y + 30, Ui.DIM);
			button(g, x + w / 2 - 40, y + h - 26, 80, 18, "Закрыть", this::onClose);
			return;
		}
		drawDossier(this, g, r, x + 10, y + 26, w - 20);
		button(g, x + 10, y + h - 26, 100, 18, "✔ Принять", () -> {
			act("accept", tag("uuid", uuid));
			onClose();
		});
		button(g, x + 116, y + h - 26, 100, 18, "✘ Отказать", () -> {
			act("reject", tag("uuid", uuid));
			onClose();
		});
		button(g, x + w - 52, y + h - 26, 42, 18, "Позже", this::onClose);
	}
}
