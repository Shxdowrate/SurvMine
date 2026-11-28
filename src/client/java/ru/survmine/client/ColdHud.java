package ru.survmine.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.survmine.core.ModAttachments;
import ru.survmine.core.SMWorld;

/** Шкала холода над полоской сытости. */
public final class ColdHud {
	private ColdHud() {
	}

	private static float shown;

	public static void extract(GuiGraphicsExtractor g, DeltaTracker dt) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !SMWorld.clientActive || mc.options.hideGui) return;
		if (mc.player.isCreative() || mc.player.isSpectator()) return;
		float cold = mc.player.getAttachedOrElse(ModAttachments.COLD, 0f);
		shown += (cold - shown) * 0.2f;
		if (shown < 0.5f && cold <= 0) return;
		int w = 81, h = 5;
		int x = g.guiWidth() / 2 + 10;
		int y = g.guiHeight() - 39 - 10 - (mc.player.getAirSupply() < mc.player.getMaxAirSupply() ? 10 : 0) - 6;
		float f = Math.max(0, Math.min(1, shown / 100f));
		int color = f >= 1 ? 0xFFFFFFFF : f > 0.75f ? 0xFF9FE8FF : f > 0.4f ? 0xFF6FC6F0 : 0xFF4A90C8;
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xA0000000);
		g.fill(x, y, x + (int)(w * f), y + h, color);
		g.fill(x, y, x + (int)(w * f), y + 1, 0x60FFFFFF);
		if (f >= 1 && mc.player.tickCount / 5 % 2 == 0) g.outline(x - 1, y - 1, w + 2, h + 2, 0xFFFFFFFF);
		g.text(mc.font, "❄", x - 9, y - 2, 0xFFBFEFFF, true);
	}
}
