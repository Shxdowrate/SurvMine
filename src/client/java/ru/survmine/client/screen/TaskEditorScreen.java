package ru.survmine.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import ru.survmine.client.ClientState;
import ru.survmine.task.Resource;
import ru.survmine.task.TaskType;

/** Создание задачи: общей (в очередь) или личной (конкретному жителю). */
public class TaskEditorScreen extends SmScreen {
	private static final TaskType[] TYPES = {TaskType.WORK, TaskType.GATHER, TaskType.DELIVER, TaskType.CRAFT, TaskType.GUARD, TaskType.FOLLOW,
		TaskType.LOOT, TaskType.MOVE, TaskType.REPAIR, TaskType.DEPOSIT, TaskType.REST};
	private TaskType type;
	private int building;
	private String personal;
	private int workers = 1;
	private Resource res = Resource.WOOD;
	private boolean convoy;
	private boolean toBuilding;
	private EditBox amount, minutes, item;
	private String error = "";

	public TaskEditorScreen(@Nullable Screen parent, @Nullable TaskType preset, int building, String personal) {
		super(Component.literal("Новая задача"), parent);
		this.type = preset == null ? TaskType.GATHER : preset;
		this.building = building;
		this.personal = personal == null ? "" : personal;
	}

	private int x, y, w = 330, h = 250;

	@Override
	protected void init() {
		x = (width - w) / 2;
		y = (height - h) / 2;
		amount = new EditBox(font, 0, 0, 60, 16, Component.literal("Количество"));
		amount.setValue("32");
		amount.setMaxLength(5);
		minutes = new EditBox(font, 0, 0, 60, 16, Component.literal("Минут"));
		minutes.setValue("0");
		minutes.setMaxLength(4);
		item = new EditBox(font, 0, 0, 170, 16, Component.literal("Предмет"));
		item.setMaxLength(80);
		item.setValue("minecraft:oak_planks");
		addRenderableWidget(amount);
		addRenderableWidget(minutes);
		addRenderableWidget(item);
		if (building < 0) {
			for (CompoundTag b : ClientState.list("buildings")) if (b.getBooleanOr("workplace", false)) {
				building = b.getIntOr("id", -1);
				break;
			}
		}
	}

	private List<CompoundTag> workplaces() {
		List<CompoundTag> l = new ArrayList<>();
		for (CompoundTag b : ClientState.list("buildings")) if (b.getBooleanOr("workplace", false)) l.add(b);
		return l;
	}

	private String personName() {
		if (personal.isEmpty()) return "Общая очередь (любой житель)";
		CompoundTag r = ClientState.resident(personal);
		return r == null ? "?" : "Лично: " + r.getStringOr("name", "?");
	}

	private void cyclePerson() {
		List<CompoundTag> rs = ClientState.list("residents");
		if (rs.isEmpty()) {
			personal = "";
			return;
		}
		int idx = -1;
		for (int i = 0; i < rs.size(); i++) if (rs.get(i).getStringOr("id", "").equals(personal)) idx = i;
		idx++;
		personal = idx >= rs.size() ? "" : rs.get(idx).getStringOr("id", "");
	}

	private String buildingName(int id) {
		CompoundTag b = ClientState.building(id);
		return b == null ? "— нет рабочих зданий —" : b.getStringOr("title", "?");
	}

	private void cycleBuilding(boolean all) {
		List<CompoundTag> l = all ? ClientState.list("buildings") : workplaces();
		if (l.isEmpty()) return;
		int idx = 0;
		for (int i = 0; i < l.size(); i++) if (l.get(i).getIntOr("id", -1) == building) idx = i + 1;
		building = l.get(idx % l.size()).getIntOr("id", -1);
	}

	private int parse(EditBox b, int def) {
		try {
			return Integer.parseInt(b.getValue().trim());
		} catch (Exception e) {
			return def;
		}
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		Ui.frame(g, x, y, w, h);
		Ui.header(g, font, "Новая задача", x, y, w);
		int lx = x + 10, vx = x + 110, yy = y + 26;
		amount.visible = minutes.visible = item.visible = false;

		text(g, "Тип:", lx, yy + 4, Ui.DIM);
		button(g, vx, yy, 120, 16, "◀ " + type.title, () -> {
			int i = indexOf(type);
			type = TYPES[(i - 1 + TYPES.length) % TYPES.length];
		});
		button(g, vx + 124, yy, 20, 16, "▶", () -> type = TYPES[(indexOf(type) + 1) % TYPES.length]);
		yy += 20;
		text(g, "Исполнитель:", lx, yy + 4, Ui.DIM);
		button(g, vx, yy, 200, 16, personName(), this::cyclePerson);
		yy += 20;
		if (personal.isEmpty() && type != TaskType.FOLLOW) {
			text(g, "Жителей нужно:", lx, yy + 4, Ui.DIM);
			button(g, vx, yy, 16, 16, "−", () -> workers = Math.max(1, workers - 1));
			text(g, String.valueOf(workers), vx + 22, yy + 4, Ui.TEXT);
			button(g, vx + 36, yy, 16, 16, "+", () -> workers = Math.min(16, workers + 1));
			yy += 20;
		}
		switch (type) {
			case WORK -> {
				text(g, "Здание:", lx, yy + 4, Ui.DIM);
				button(g, vx, yy, 200, 16, buildingName(building), () -> cycleBuilding(false));
				yy += 20;
				text(g, "Минут (0 = бессрочно):", lx, yy + 4, Ui.DIM);
				minutes.visible = true;
				minutes.setX(vx + 100);
				minutes.setY(yy);
				yy += 20;
			}
			case GATHER -> {
				text(g, "Ресурс:", lx, yy + 4, Ui.DIM);
				button(g, vx, yy, 200, 16, res.title, () -> res = Resource.values()[(res.ordinal() + 1) % Resource.values().length]);
				yy += 20;
				text(g, "Количество:", lx, yy + 4, Ui.DIM);
				amount.visible = true;
				amount.setX(vx);
				amount.setY(yy);
				yy += 20;
				text(g, "Где искать:", lx, yy + 4, Ui.DIM);
				button(g, vx, yy, 200, 16, convoy ? "Рядом со мной (конвой)" : "Рядом с поселением", () -> convoy = !convoy);
				yy += 20;
				yy += wrap(g, "Побочные ресурсы (саженцы, кожа, шерсть…) житель подберёт сам. Без конвоя далеко от поселения не уходит.", lx, yy, w - 20, Ui.DIM);
			}
			case DELIVER, CRAFT -> {
				text(g, "Предмет (id):", lx, yy + 4, Ui.DIM);
				item.visible = true;
				item.setX(vx);
				item.setY(yy);
				button(g, vx + 174, yy, 40, 16, "Рука", () -> {
					ItemStack st = minecraft.player.getMainHandItem();
					if (!st.isEmpty()) item.setValue(BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
				});
				yy += 20;
				text(g, "Количество:", lx, yy + 4, Ui.DIM);
				amount.visible = true;
				amount.setX(vx);
				amount.setY(yy);
				yy += 20;
				if (type == TaskType.DELIVER) {
					text(g, "Куда:", lx, yy + 4, Ui.DIM);
					button(g, vx, yy, 200, 16, toBuilding ? "В здание: " + buildingName(building) : "Мне (принести игроку)", () -> {
						if (!toBuilding) toBuilding = true;
						else cycleBuilding(true);
					});
					if (toBuilding) button(g, vx + 204, yy, 16, 16, "✕", () -> toBuilding = false);
					yy += 20;
				} else {
					yy += wrap(g, "Крафт выполняется в производственном цехе из ресурсов склада.", lx, yy, w - 20, Ui.DIM);
				}
			}
			case GUARD -> yy += wrap(g, "Житель встанет на пост там, где вы сейчас стоите, и будет защищать точку.", lx, yy, w - 20, Ui.DIM);
			case MOVE -> yy += wrap(g, "Житель придёт туда, где вы сейчас стоите, и подождёт 10 секунд.", lx, yy, w - 20, Ui.DIM);
			case FOLLOW -> yy += wrap(g, "Конвой: житель следует за вами, отбивается от зомби и выполняет поручения рядом с вами.", lx, yy, w - 20, Ui.DIM);
			case LOOT -> yy += wrap(g, "Обыскать сундуки и бочки рядом с вами (вне поселения) и забрать лут в рюкзак.", lx, yy, w - 20, Ui.DIM);
			case REPAIR -> yy += wrap(g, "Починить ворота и двери, повреждённые зомби. Нужны доски или железо на складе.", lx, yy, w - 20, Ui.DIM);
			case DEPOSIT -> yy += wrap(g, "Сдать всё из рюкзака на склад (оружие, патроны и еду оставит при себе).", lx, yy, w - 20, Ui.DIM);
			case REST -> yy += wrap(g, "Отдыхать дома до отмены задачи.", lx, yy, w - 20, Ui.DIM);
			default -> {
			}
		}
		if (!error.isEmpty()) text(g, error, lx, y + h - 40, Ui.RED);
		button(g, x + 10, y + h - 26, 130, 18, "Создать задачу", this::create);
		button(g, x + w - 80, y + h - 26, 70, 18, "Отмена", this::onClose);
	}

	private int indexOf(TaskType t) {
		for (int i = 0; i < TYPES.length; i++) if (TYPES[i] == t) return i;
		return 0;
	}

	private void create() {
		CompoundTag d = new CompoundTag();
		d.putString("type", type.name());
		if (!personal.isEmpty()) d.putString("personal", personal);
		d.putInt("workers", workers);
		d.putInt("goal", Math.max(1, parse(amount, 1)));
		switch (type) {
			case WORK -> {
				if (ClientState.building(building) == null) {
					error = "Нет рабочего здания";
					return;
				}
				d.putInt("building", building);
				d.putInt("minutes", Math.max(0, parse(minutes, 0)));
			}
			case GATHER -> {
				d.putString("res", res.name());
				d.putBoolean("convoy", convoy);
			}
			case DELIVER, CRAFT -> {
				String id = item.getValue().trim();
				if (!id.contains(":")) id = "minecraft:" + id;
				d.putString("item", id);
				d.putString("to", toBuilding ? "building" : "player");
				d.putInt("building", building);
			}
			default -> {
			}
		}
		send("add_task", d);
		onClose();
	}
}
