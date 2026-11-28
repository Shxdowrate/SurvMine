package ru.survmine.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import ru.survmine.block.TurretBlock;
import ru.survmine.menu.TurretMenu;

public class TurretScreen extends AbstractContainerScreen<TurretMenu> {
	public TurretScreen(TurretMenu menu, Inventory inv, Component title) {
		super(menu, inv, title, 176, 166);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		int x = leftPos, y = topPos;
		Ui.frame(g, x, y, imageWidth, imageHeight);
		for (Slot s : menu.slots) Ui.slot(g, x + s.x, y + s.y);
		String hint = switch (menu.kind) {
			case SLOT -> "Оружие";
			case MG -> "7,62";
			case FLAME -> "Топливо";
		};
		g.text(font, hint, x + 10, y + 56, Ui.DIM, false);
		var lines = font.split(Component.literal(menu.kind.desc), 50);
		int yy = y + 18;
		for (var l : lines) {
			g.text(font, l, x + 122, yy, Ui.DIM, false);
			yy += 9;
			if (yy > y + 72) break;
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
		g.text(font, title, titleLabelX, titleLabelY, Ui.ACCENT, false);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, Ui.DIM, false);
	}

	static TurretBlock.Kind kind(TurretMenu m) {
		return m.kind;
	}
}
