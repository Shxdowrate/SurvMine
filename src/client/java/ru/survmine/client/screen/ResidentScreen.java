package ru.survmine.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;

/** Карточка жителя (из компактной панели). */
public class ResidentScreen extends SmScreen {
	private final String uuid;

	public ResidentScreen(@Nullable Screen parent, String uuid) {
		super(Component.literal("Житель"), parent);
		this.uuid = uuid;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int w = Math.min(width - 16, 300), h = Math.min(height - 16, 240);
		int x = (width - w) / 2, y = (height - h) / 2;
		Ui.frame(g, x, y, w, h);
		Ui.header(g, font, "Житель", x, y, w);
		CompoundTag r = ClientState.resident(uuid);
		if (r == null) {
			text(g, "Житель не найден.", x + 10, y + 30, Ui.DIM);
			return;
		}
		ResidentView.draw(this, g, r, x + 8, y + 24, w - 16, h - 30, true, 0);
	}
}
