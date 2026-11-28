package ru.survmine.task;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import ru.survmine.core.ModItems;
import ru.survmine.entity.SettlerEntity;
import ru.survmine.settlement.*;

/** Производство в зданиях: один «рабочий цикл» жителя. */
public final class Production {
	private Production() {
	}

	/** Длительность цикла в тиках. */
	public static int cycleTicks(Building b, Resident r) {
		float mul = b.efficiency * r.skillMul(b.type.skill);
		return Math.max(200, (int)(900 / Math.max(0.15f, mul)));
	}

	private static void out(ServerLevel level, Settlement s, SettlerEntity e, ItemStack st) {
		ItemStack rem = Warehouse.insert(level, s, st);
		if (!rem.isEmpty()) e.giveOrDrop(rem);
	}

	/** Выполнить цикл. Возвращает строку статуса. */
	public static String cycle(ServerLevel level, Settlement s, Building b, Resident r, SettlerEntity e) {
		RandomSource rnd = level.getRandom();
		float eff = b.efficiency;
		r.addXp(b.type.skill, 3);
		switch (b.type) {
			case MINE -> {
				int stone = 3 + rnd.nextInt(4);
				out(level, s, e, new ItemStack(Items.COBBLESTONE, Math.max(1, Math.round(stone * eff))));
				float luck = eff * r.skillMul(Skill.MINING);
				if (rnd.nextFloat() < 0.35f * luck) out(level, s, e, new ItemStack(Items.COAL, 1 + rnd.nextInt(2)));
				if (rnd.nextFloat() < 0.22f * luck) out(level, s, e, new ItemStack(Items.RAW_IRON, 1));
				if (rnd.nextFloat() < 0.22f * luck) out(level, s, e, new ItemStack(Items.RAW_COPPER, 1 + rnd.nextInt(2)));
				if (rnd.nextFloat() < 0.06f * luck) out(level, s, e, new ItemStack(Items.RAW_GOLD, 1));
				if (rnd.nextFloat() < 0.05f * luck) out(level, s, e, new ItemStack(Items.REDSTONE, 2 + rnd.nextInt(3)));
				if (rnd.nextFloat() < 0.04f * luck) out(level, s, e, new ItemStack(Items.LAPIS_LAZULI, 2));
				if (rnd.nextFloat() < 0.008f * luck) out(level, s, e, new ItemStack(Items.DIAMOND, 1));
				if (rnd.nextFloat() < 0.15f) out(level, s, e, new ItemStack(Items.GRAVEL, 1));
				return "Добывает руду";
			}
			case RESIDENCE -> {
				int coins = Math.max(1, Math.round((1 + rnd.nextInt(3)) * eff * r.skillMul(Skill.TRADE)));
				out(level, s, e, new ItemStack(ModItems.COPPER_COIN, coins));
				if (rnd.nextFloat() < 0.04f * eff * r.skillMul(Skill.TRADE)) out(level, s, e, new ItemStack(ModItems.GOLD_COIN, 1));
				return "Ведёт дела (+монеты)";
			}
			case KITCHEN -> {
				int cooked = 0;
				int limit = Math.max(1, Math.round(4 * eff * r.skillMul(Skill.COOKING)));
				for (int i = 0; i < limit; i++) {
					List<ItemStack> raw = Warehouse.extract(level, s, st -> cookResult(level, st) != null, 1);
					if (raw.isEmpty()) break;
					ItemStack res = cookResult(level, raw.get(0));
					if (res != null) {
						out(level, s, e, res.copy());
						cooked++;
					}
				}
				// хлеб из пшеницы
				if (Warehouse.count(level, s, Items.WHEAT) >= 3) {
					Warehouse.extractCount(level, s, Items.WHEAT, 3);
					out(level, s, e, new ItemStack(Items.BREAD, 1));
					cooked++;
				}
				// горячий чай из воды не нужен — из сладких ягод
				if (Warehouse.count(level, s, Items.SWEET_BERRIES) >= 4 && rnd.nextFloat() < 0.5f) {
					Warehouse.extractCount(level, s, Items.SWEET_BERRIES, 4);
					out(level, s, e, new ItemStack(ModItems.HOT_TEA, 1));
				}
				return cooked > 0 ? "Готовит еду" : "Нет сырых продуктов на складе";
			}
			case SAWMILL -> {
				int done = 0;
				int limit = Math.max(1, Math.round(6 * eff * r.skillMul(Skill.WOODCUTTING)));
				for (int i = 0; i < limit; i++) {
					List<ItemStack> logs = Warehouse.extract(level, s, st -> st.is(ItemTags.LOGS_THAT_BURN), 1);
					if (logs.isEmpty()) break;
					Item planks = planksFor(logs.get(0).getItem());
					out(level, s, e, new ItemStack(planks, 4));
					done++;
				}
				if (Warehouse.count(level, s, Items.STICK) < 32 && Warehouse.count(level, s, st -> st.is(ItemTags.PLANKS)) >= 8) {
					Warehouse.extract(level, s, st -> st.is(ItemTags.PLANKS), 2);
					out(level, s, e, new ItemStack(Items.STICK, 4));
				}
				return done > 0 ? "Пилит доски" : "Нет брёвен на складе";
			}
			case WORKSHOP -> {
				for (Task t : s.globalTasks) {
					if (t.type != TaskType.CRAFT || t.done) continue;
					Item it = item(t.p.getStringOr("item", ""));
					if (it == Items.AIR) continue;
					if (Crafting.craftOnce(level, s, it, 2)) {
						t.progress++;
						if (t.progress >= t.goal) {
							t.done = true;
						}
						t.state = "Изготовлено " + t.progress + "/" + t.goal;
						r.addXp(Skill.CRAFTING, 4);
						return "Крафтит: " + ru.survmine.core.Names.item(it);
					} else {
						t.state = "Не хватает: " + Crafting.describeMissing(level, s, it);
					}
				}
				s.globalTasks.removeIf(t -> t.done && t.type == TaskType.CRAFT && t.assigned.isEmpty());
				return "Ждёт заказов";
			}
			case TAVERN -> {
				return "Обслуживает гостей";
			}
			default -> {
				return "Работает";
			}
		}
	}

	public static ItemStack cookResult(ServerLevel level, ItemStack st) {
		if (st.isEmpty()) return null;
		var input = new SingleRecipeInput(st.copyWithCount(1));
		var smoke = level.recipeAccess().getRecipeFor(RecipeType.SMOKING, input, level);
		if (smoke.isPresent()) return smoke.get().value().assemble(input);
		return null;
	}

	public static Item item(String id) {
		Identifier rl = Identifier.tryParse(id);
		if (rl == null) return Items.AIR;
		return BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
	}

	private static Item planksFor(Item log) {
		String id = BuiltInRegistries.ITEM.getKey(log).getPath();
		String base = id.replace("stripped_", "").replace("_log", "").replace("_wood", "").replace("_stem", "").replace("_hyphae", "");
		Identifier p = Identifier.withDefaultNamespace(base + "_planks");
		return BuiltInRegistries.ITEM.getOptional(p).orElse(Items.OAK_PLANKS);
	}
}
