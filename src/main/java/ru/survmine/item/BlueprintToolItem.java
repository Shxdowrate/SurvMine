package ru.survmine.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import ru.survmine.core.SMWorld;
import ru.survmine.net.Net;
import ru.survmine.settlement.Blueprint;
import ru.survmine.settlement.Settlement;
import ru.survmine.settlement.SettlementData;
import ru.survmine.settlement.SettlementService;
import ru.survmine.task.Task;
import ru.survmine.task.TaskType;

/**
 * Чертёжный планшет.
 * Режим «Копирование»: ПКМ по блоку — угол 1, Shift+ПКМ — угол 2, ПКМ в воздух — сохранить чертёж.
 * Режим «Разметка»: ПКМ по блоку — поставить план стройки, Shift+ПКМ в воздух — повернуть.
 */
public class BlueprintToolItem extends Item {
	public BlueprintToolItem(Properties props) {
		super(props);
	}

	public static CompoundTag data(ItemStack s) {
		return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
	}

	public static void setData(ItemStack s, CompoundTag t) {
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
	}

	public static boolean pasteMode(ItemStack s) {
		return data(s).getBooleanOr("paste", false);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Player player = ctx.getPlayer();
		if (player == null) return InteractionResult.PASS;
		if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		if (!SMWorld.isSettlementLevel(level)) {
			player.sendSystemMessage(Component.literal("§cЧертежи работают только в мирах SurvMine."));
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = ctx.getItemInHand();
		CompoundTag t = data(stack);
		BlockPos pos = ctx.getClickedPos();
		if (!t.getBooleanOr("paste", false)) {
			String key = player.isShiftKeyDown() ? "b" : "a";
			t.putLong(key, pos.asLong());
			setData(stack, t);
			player.sendOverlayMessage(Component.literal((key.equals("a") ? "Угол 1" : "Угол 2") + ": " + pos.toShortString()).withStyle(ChatFormatting.AQUA));
			if (t.contains("a") && t.contains("b")) {
				BlockPos a = BlockPos.of(t.getLongOr("a", 0)), b = BlockPos.of(t.getLongOr("b", 0));
				int sx = Math.abs(a.getX() - b.getX()) + 1, sy = Math.abs(a.getY() - b.getY()) + 1, sz = Math.abs(a.getZ() - b.getZ()) + 1;
				player.sendSystemMessage(Component.literal("§7Выделено " + sx + "×" + sy + "×" + sz + ". ПКМ в воздух — сохранить чертёж."));
			}
			return InteractionResult.SUCCESS;
		}
		// режим разметки
		Settlement s = SettlementData.of(level);
		String name = t.getStringOr("sel", "");
		Blueprint bp = s.blueprints.get(name);
		if (bp == null) {
			player.sendSystemMessage(Component.literal("§eВыберите чертёж: ПКМ в воздух открывает список."));
			return InteractionResult.SUCCESS;
		}
		int rot = t.getIntOr("rot", 0);
		BlockPos origin = pos.relative(ctx.getClickedFace());
		Task task = s.newTask(TaskType.BUILD);
		task.p.putString("bp", name);
		task.p.putLong("origin", origin.asLong());
		task.p.putInt("rot", rot);
		task.workers = Math.max(1, Math.min(4, bp.solidCount() / 60 + 1));
		task.goal = bp.volume();
		SettlementService.addTask(level, task, null);
		s.log("Новый план стройки: «" + name + "» у " + origin.toShortString());
		player.sendSystemMessage(Component.literal("§aПлан «" + name + "» размечен у " + origin.toShortString() + " — задача добавлена в общую очередь (строителей: " + task.workers + ")."));
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		CompoundTag t = data(stack);
		if (t.getBooleanOr("paste", false) && player.isShiftKeyDown()) {
			int rot = (t.getIntOr("rot", 0) + 1) % 4;
			t.putInt("rot", rot);
			setData(stack, t);
			player.sendOverlayMessage(Component.literal("Поворот: " + rot * 90 + "°").withStyle(ChatFormatting.AQUA));
			return InteractionResult.SUCCESS;
		}
		Net.openBlueprintTool(sp, hand);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		CompoundTag t = data(stack);
		if (t.getBooleanOr("paste", false)) {
			out.accept(Component.literal("Режим: разметка стройки").withStyle(ChatFormatting.GOLD));
			out.accept(Component.literal("Чертёж: " + t.getStringOr("sel", "—") + ", поворот " + t.getIntOr("rot", 0) * 90 + "°").withStyle(ChatFormatting.GRAY));
			out.accept(Component.literal("ПКМ по блоку — разметить, Shift+ПКМ — повернуть").withStyle(ChatFormatting.DARK_GRAY));
		} else {
			out.accept(Component.literal("Режим: копирование здания").withStyle(ChatFormatting.AQUA));
			out.accept(Component.literal("ПКМ — угол 1, Shift+ПКМ — угол 2, ПКМ в воздух — сохранить").withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
