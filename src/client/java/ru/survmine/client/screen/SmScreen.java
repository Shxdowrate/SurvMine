package ru.survmine.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;
import ru.survmine.net.Net;

/** Базовый экран с «немедленными» кнопками и прокручиваемыми списками. */
public abstract class SmScreen extends Screen {
	protected record Hot(int x, int y, int w, int h, Runnable action, int clipY0, int clipY1) {
	}

	protected final List<Hot> hots = new ArrayList<>();
	protected int mx, my;
	protected int clipY0 = Integer.MIN_VALUE, clipY1 = Integer.MAX_VALUE;
	@Nullable
	protected final Screen parent;
	protected long seenVersion = -1;
	private int refreshTimer;
	@Nullable
	private String tooltip;

	protected SmScreen(Component title, @Nullable Screen parent) {
		super(title);
		this.parent = parent;
	}

	public static void send(String action, CompoundTag data) {
		ClientPlayNetworking.send(new Net.Action(action, data));
	}

	public static void send(String action) {
		send(action, new CompoundTag());
	}

	/** Отправить действие и попросить сервер прислать обновлённый снимок. */
	protected void act(String action, CompoundTag data) {
		send(action, data);
	}

	@Override
	public void tick() {
		super.tick();
		if (++refreshTimer >= 40) {
			refreshTimer = 0;
			send("refresh");
		}
		if (seenVersion != ClientState.version) {
			seenVersion = ClientState.version;
			onSnapshot();
		}
	}

	/** Вызывается при приходе нового снимка. */
	protected void onSnapshot() {
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		hots.clear();
		tooltip = null;
		mx = mouseX;
		my = mouseY;
		draw(g, mouseX, mouseY, a);
		super.extractRenderState(g, mouseX, mouseY, a);
		if (tooltip != null) g.setTooltipForNextFrame(font, Component.literal(tooltip), mouseX, mouseY);
	}

	protected abstract void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a);

	protected boolean hover(int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h && my >= clipY0 && my < clipY1;
	}

	protected void tip(int x, int y, int w, int h, String t) {
		if (hover(x, y, w, h)) tooltip = t;
	}

	/** Кнопка. */
	protected void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean enabled, Runnable onClick) {
		boolean hv = enabled && hover(x, y, w, h);
		int bg = !enabled ? 0xFF22262B : hv ? 0xFF5A4526 : 0xFF3A2F1E;
		g.fill(x, y, x + w, y + h, bg);
		g.outline(x, y, w, h, hv ? Ui.ACCENT : Ui.BORDER);
		String l = Ui.trim(font, label, w - 6);
		g.text(font, l, x + (w - font.width(l)) / 2, y + (h - 8) / 2, enabled ? (hv ? 0xFFFFF0C0 : Ui.TEXT) : Ui.DIM, true);
		if (enabled) hots.add(new Hot(x, y, w, h, onClick, clipY0, clipY1));
	}

	protected void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, Runnable onClick) {
		button(g, x, y, w, h, label, true, onClick);
	}

	/** Маленькая кнопка-иконка (текстом). */
	protected void mini(GuiGraphicsExtractor g, int x, int y, String label, int color, Runnable onClick) {
		int w = font.width(label) + 6;
		boolean hv = hover(x, y, w, 11);
		g.fill(x, y, x + w, y + 11, hv ? 0xFF4A3A22 : 0xFF2E2618);
		g.text(font, label, x + 3, y + 2, hv ? 0xFFFFFFFF : color, false);
		hots.add(new Hot(x, y, w, 11, onClick, clipY0, clipY1));
	}

	/** Кликабельная строка списка. */
	protected boolean row(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, @Nullable Runnable onClick) {
		boolean hv = hover(x, y, w, h);
		g.fill(x, y, x + w, y + h, selected ? 0xFF3E3320 : hv ? Ui.ROW_HOVER : Ui.ROW);
		if (selected) g.fill(x, y, x + 2, y + h, Ui.ACCENT);
		if (onClick != null) hots.add(new Hot(x, y, w, h, onClick, clipY0, clipY1));
		return hv;
	}

	protected void clip(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		g.enableScissor(x0, y0, x1, y1);
		clipY0 = y0;
		clipY1 = y1;
	}

	protected void unclip(GuiGraphicsExtractor g) {
		g.disableScissor();
		clipY0 = Integer.MIN_VALUE;
		clipY1 = Integer.MAX_VALUE;
	}

	protected void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		g.text(font, s, x, y, color, false);
	}

	protected void textS(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		g.text(font, s, x, y, color, true);
	}

	/** Перенос длинного текста по словам; возвращает высоту. */
	protected int wrap(GuiGraphicsExtractor g, String s, int x, int y, int w, int color) {
		var lines = font.split(Component.literal(s), w);
		int yy = y;
		for (var l : lines) {
			g.text(font, l, x, yy, color, false);
			yy += 10;
		}
		return yy - y;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		if (super.mouseClicked(e, dbl)) return true;
		if (e.button() != 0) return false;
		for (int i = hots.size() - 1; i >= 0; i--) {
			Hot h = hots.get(i);
			if (e.x() >= h.x() && e.y() >= h.y() && e.x() < h.x() + h.w() && e.y() < h.y() + h.h() && e.y() >= h.clipY0() && e.y() < h.clipY1()) {
				Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
				h.action().run();
				return true;
			}
		}
		return false;
	}

	protected static CompoundTag tag(Object... kv) {
		CompoundTag t = new CompoundTag();
		for (int i = 0; i + 1 < kv.length; i += 2) {
			String k = (String)kv[i];
			Object v = kv[i + 1];
			if (v instanceof Integer n) t.putInt(k, n);
			else if (v instanceof Long n) t.putLong(k, n);
			else if (v instanceof Boolean b) t.putBoolean(k, b);
			else if (v instanceof CompoundTag c) t.put(k, c);
			else t.putString(k, String.valueOf(v));
		}
		return t;
	}

	public net.minecraft.client.gui.Font font() {
		return font;
	}

	public Minecraft mc() {
		return minecraft;
	}

	public static String pct(float f) {
		return Math.round(f * 100) + "%";
	}
}
