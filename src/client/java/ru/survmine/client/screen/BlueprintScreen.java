package ru.survmine.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;

/** Чертёжный планшет: режимы, сохранение и выбор чертежей. */
public class BlueprintScreen extends SmScreen {
	private final String hand;
	private CompoundTag tool;
	private EditBox name;
	private double scroll;

	public BlueprintScreen(@Nullable Screen parent, String hand, CompoundTag tool) {
		super(Component.literal("Чертёжный планшет"), parent);
		this.hand = hand;
		this.tool = tool;
	}

	private int x, y, w = 320, h = 240;

	@Override
	protected void init() {
		x = (width - w) / 2;
		y = (height - h) / 2;
		name = new EditBox(font, x + 10, y + 70, 180, 16, Component.literal("Название"));
		name.setMaxLength(32);
		name.setHint(Component.literal("Название чертежа"));
		addRenderableWidget(name);
	}

	@Override
	protected void onSnapshot() {
		tool = ClientState.snap.getCompoundOrEmpty("extra").getCompoundOrEmpty("tool").isEmpty() ? tool : ClientState.snap.getCompoundOrEmpty("extra").getCompoundOrEmpty("tool");
	}

	private void setTool(String k, Object v) {
		CompoundTag d = tag("hand", hand, k, v);
		send("bp_tool", d);
		if (v instanceof Boolean b) tool.putBoolean(k, b);
		else if (v instanceof Integer i) tool.putInt(k, i);
		else tool.putString(k, String.valueOf(v));
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll = Math.max(0, scroll - sy * 12);
		return true;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		Ui.frame(g, x, y, w, h);
		Ui.header(g, font, "Чертёжный планшет", x, y, w);
		boolean paste = tool.getBooleanOr("paste", false);
		button(g, x + 10, y + 24, 145, 18, (paste ? "" : "● ") + "Копирование", () -> setTool("paste", false));
		button(g, x + 165, y + 24, 145, 18, (paste ? "● " : "") + "Разметка стройки", () -> setTool("paste", true));
		name.visible = !paste;
		if (!paste) {
			boolean a1 = tool.contains("a"), b1 = tool.contains("b");
			String c1 = a1 ? BlockPos.of(tool.getLongOr("a", 0)).toShortString() : "не задан (ПКМ по блоку)";
			String c2 = b1 ? BlockPos.of(tool.getLongOr("b", 0)).toShortString() : "не задан (Shift+ПКМ)";
			text(g, "Угол 1: " + c1, x + 10, y + 48, a1 ? Ui.TEXT : Ui.DIM);
			text(g, "Угол 2: " + c2, x + 10, y + 58, b1 ? Ui.TEXT : Ui.DIM);
			button(g, x + 196, y + 70, 114, 16, "Сохранить", a1 && b1, () -> {
				send("bp_save", tag("hand", hand, "name", name.getValue(), "screen", "blueprint_keep"));
				tool.remove("a");
				tool.remove("b");
				name.setValue("");
			});
			mini(g, x + w - 60, y + 48, "Сбросить", Ui.RED, () -> {
				send("bp_tool", tag("hand", hand, "clear", true));
				tool.remove("a");
				tool.remove("b");
			});
		} else {
			int rot = tool.getIntOr("rot", 0);
			text(g, "Выбран: " + tool.getStringOr("sel", "—"), x + 10, y + 50, Ui.TEXT);
			button(g, x + 196, y + 46, 114, 16, "Поворот: " + rot * 90 + "°", () -> setTool("rot", (rot + 1) % 4));
			wrap(g, "ПКМ по земле — разметить стройку. Жители возьмут задачу из общей очереди.", x + 10, y + 66, w - 20, Ui.DIM);
		}
		List<CompoundTag> list = ClientState.list("blueprints");
		int ly = y + 92, lh = h - 100;
		Ui.panel(g, x + 8, ly, w - 16, lh);
		clip(g, x + 9, ly + 1, x + w - 9, ly + lh - 1);
		int ry = ly + 3 - (int)scroll;
		if (list.isEmpty()) text(g, "Нет чертежей. Скопируйте первое здание!", x + 14, ry + 4, Ui.DIM);
		String sel = tool.getStringOr("sel", "");
		for (CompoundTag b : list) {
			String n = b.getStringOr("name", "?");
			int[] sz = b.getIntArray("size").orElse(new int[]{0, 0, 0});
			row(g, x + 11, ry, w - 22, 20, n.equals(sel), () -> {
				setTool("sel", n);
				setTool("paste", true);
			});
			textS(g, n, x + 16, ry + 2, Ui.TEXT);
			text(g, sz[0] + "×" + sz[1] + "×" + sz[2] + " • " + b.getIntOr("blocks", 0) + " бл.", x + 16, ry + 11, Ui.DIM);
			mini(g, x + w - 32, ry + 4, "✕", Ui.RED, () -> act("bp_delete", tag("name", n)));
			ry += 22;
		}
		unclip(g);
	}
}
