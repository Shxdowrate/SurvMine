package ru.survmine.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Палитра и примитивы интерфейса SurvMine. */
public final class Ui {
	private Ui() {
	}

	public static final int BG = 0xF0131518;
	public static final int PANEL = 0xFF1E2227;
	public static final int PANEL2 = 0xFF262B31;
	public static final int ROW = 0xFF2A3037;
	public static final int ROW_HOVER = 0xFF343C45;
	public static final int BORDER = 0xFF6E5530;
	public static final int ACCENT = 0xFFE0A040;
	public static final int TEXT = 0xFFE8E2D0;
	public static final int DIM = 0xFF9A9486;
	public static final int GREEN = 0xFF6FCF6F;
	public static final int RED = 0xFFE05A4F;
	public static final int BLUE = 0xFF6FB7E0;
	public static final int YELLOW = 0xFFE8D060;

	public static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
		g.fill(x, y, x + w, y + h, BG);
		g.outline(x, y, w, h, BORDER);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x40FFFFFF);
	}

	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, PANEL);
		g.outline(x, y, w, h, 0xFF3A3F46);
	}

	public static void header(GuiGraphicsExtractor g, Font f, String title, int x, int y, int w) {
		g.fillGradient(x, y, x + w, y + 18, 0xFF3B2F1C, 0xFF241D12);
		g.horizontalLine(x, x + w - 1, y + 18, BORDER);
		g.text(f, title, x + 8, y + 5, ACCENT, true);
	}

	public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float frac, int color) {
		frac = Math.max(0, Math.min(1, frac));
		g.fill(x, y, x + w, y + h, 0xFF0B0C0E);
		g.fill(x + 1, y + 1, x + 1 + (int)((w - 2) * frac), y + h - 1, color);
		g.fill(x + 1, y + 1, x + 1 + (int)((w - 2) * frac), y + 2, 0x40FFFFFF);
	}

	public static void slot(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF0D0F12);
		g.fill(x, y, x + 16, y + 16, 0xFF2C3138);
		g.horizontalLine(x - 1, x + 16, y - 1, 0xFF0A0B0D);
		g.horizontalLine(x - 1, x + 16, y + 16, 0xFF4A515A);
	}

	public static int effColor(float e) {
		if (e >= 0.75f) return GREEN;
		if (e >= 0.4f) return YELLOW;
		return RED;
	}

	public static String trim(Font f, String s, int w) {
		if (f.width(s) <= w) return s;
		return f.plainSubstrByWidth(s, w - f.width("…")) + "…";
	}
}
