package ru.survmine.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import ru.survmine.client.ClientState;
import ru.survmine.entity.SettlerEntity;
import ru.survmine.menu.SettlerMenu;

/** Инвентарь жителя + его карточка. */
public class SettlerScreen extends AbstractContainerScreen<SettlerMenu> {
	private final Helper helper = new Helper();

	public SettlerScreen(SettlerMenu menu, Inventory inv, Component title) {
		super(menu, inv, title, 176, 230);
		this.inventoryLabelY = 138;
	}

	/** Вспомогательный SmScreen для рисования кнопок карточки. */
	private class Helper extends SmScreen {
		Helper() {
			super(Component.empty(), null);
		}

		@Override
		protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		}

		void prepare(int mouseX, int mouseY) {
			hots.clear();
			mx = mouseX;
			my = mouseY;
			this.width = SettlerScreen.this.width;
			this.height = SettlerScreen.this.height;
		}

		boolean click(MouseButtonEvent e) {
			return mouseClicked(e, false);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		int x = leftPos, y = topPos;
		Ui.frame(g, x, y, imageWidth, imageHeight);
		for (Slot s : menu.slots) Ui.slot(g, x + s.x, y + s.y);
		// подписи слотов снаряжения
		g.text(font, "Броня", x + 52, y + 20, Ui.DIM, false);
		g.text(font, "Руки", x + 52, y + 60, Ui.DIM, false);
		// модель жителя
		if (menu.settler != null) {
			net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 96, y + 14, x + 170, y + 92, 30, 0.0625f, mouseX, mouseY, menu.settler);
		}
		// карточка справа
		int cx = x + imageWidth + 6, cw = Math.min(220, width - cx - 6);
		if (cw > 120 && menu.settler != null) {
			CompoundTag r = ClientState.resident(menu.settler.getUUID().toString());
			Ui.frame(g, cx, y, cw, imageHeight);
			if (r != null) {
				helper.prepare(mouseX, mouseY);
				ResidentView.draw(helper, g, r, cx + 6, y + 6, cw - 12, imageHeight - 12, true, 0);
			} else {
				g.text(font, "Нет данных", cx + 6, y + 6, Ui.DIM, false);
			}
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
		g.text(font, title, titleLabelX, titleLabelY, Ui.ACCENT, false);
		g.text(font, "Рюкзак жителя", 8, 90, Ui.DIM, false);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, Ui.DIM, false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		if (helper.click(e)) return true;
		return super.mouseClicked(e, dbl);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (minecraft.player != null && minecraft.player.tickCount % 40 == 0) SmScreen.send("refresh");
	}

	static boolean isSettler(Object o) {
		return o instanceof SettlerEntity;
	}
}
