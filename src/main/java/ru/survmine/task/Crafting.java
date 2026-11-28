package ru.survmine.task;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import org.jetbrains.annotations.Nullable;
import ru.survmine.settlement.Settlement;
import ru.survmine.settlement.Warehouse;

/** Крафт со склада: поиск рецепта, проверка и списание ингредиентов. */
public final class Crafting {
	private Crafting() {
	}

	public record Plan(Recipe<?> recipe, List<Ingredient> ingredients, ItemStack result) {
	}

	private static final Map<Item, List<Plan>> CACHE = new HashMap<>();
	private static long cacheStamp = -1;

	public static List<Plan> plansFor(ServerLevel level, Item item) {
		long stamp = level.getServer().getTickCount() / 6000;
		if (stamp != cacheStamp) {
			CACHE.clear();
			cacheStamp = stamp;
		}
		return CACHE.computeIfAbsent(item, it -> {
			List<Plan> out = new ArrayList<>();
			for (RecipeHolder<?> h : level.recipeAccess().getRecipes()) {
				Recipe<?> r = h.value();
				if (!(r instanceof ShapedRecipe) && !(r instanceof ShapelessRecipe)) continue;
				ItemStack res;
				try {
					res = ((CraftingRecipe)r).assemble(CraftingInput.EMPTY);
				} catch (Exception e) {
					continue;
				}
				if (res.isEmpty() || !res.is(it)) continue;
				PlacementInfo pi = r.placementInfo();
				if (pi.isImpossibleToPlace()) continue;
				out.add(new Plan(r, pi.ingredients(), res));
			}
			return out;
		});
	}

	public static boolean craftable(ServerLevel level, Item item) {
		return !plansFor(level, item).isEmpty();
	}

	/** Ингредиенты, которых не хватает для одного крафта (по лучшему рецепту). */
	@Nullable
	public static Plan bestPlan(ServerLevel level, Settlement s, Item item) {
		List<Plan> plans = plansFor(level, item);
		Plan best = null;
		int bestMissing = Integer.MAX_VALUE;
		for (Plan p : plans) {
			int miss = missing(level, s, p).size();
			if (miss < bestMissing) {
				bestMissing = miss;
				best = p;
			}
		}
		return best;
	}

	public static List<Ingredient> missing(ServerLevel level, Settlement s, Plan p) {
		Map<Ingredient, Integer> need = new LinkedHashMap<>();
		for (Ingredient ing : p.ingredients()) need.merge(ing, 1, Integer::sum);
		List<Ingredient> miss = new ArrayList<>();
		for (var en : need.entrySet()) {
			if (Warehouse.count(level, s, en.getKey()::test) < en.getValue()) miss.add(en.getKey());
		}
		return miss;
	}

	/** Попробовать скрафтить один раз (рекурсивно до 2 уровней). Результат кладётся на склад. */
	public static boolean craftOnce(ServerLevel level, Settlement s, Item item, int depth) {
		Plan p = bestPlan(level, s, item);
		if (p == null) return false;
		List<Ingredient> miss = missing(level, s, p);
		if (!miss.isEmpty()) {
			if (depth <= 0) return false;
			for (Ingredient ing : miss) {
				boolean ok = false;
				for (var h : ing.items().toList()) {
					if (craftOnce(level, s, h.value(), depth - 1)) {
						ok = true;
						break;
					}
				}
				if (!ok) return false;
			}
			if (!missing(level, s, p).isEmpty()) return false;
		}
		for (Ingredient ing : p.ingredients()) {
			Warehouse.extract(level, s, ing::test, 1);
		}
		ItemStack res = p.result().copy();
		ItemStack left = Warehouse.insert(level, s, res);
		return left.isEmpty() || left.getCount() < res.getCount();
	}

	/** Чего не хватает (человеко-читаемо). */
	public static String describeMissing(ServerLevel level, Settlement s, Item item) {
		Plan p = bestPlan(level, s, item);
		if (p == null) return "нет рецепта";
		StringBuilder sb = new StringBuilder();
		for (Ingredient ing : missing(level, s, p)) {
			var first = ing.items().findFirst();
			if (sb.length() > 0) sb.append(", ");
			sb.append(first.map(h -> ru.survmine.core.Names.item(h.value())).orElse("?"));
		}
		return sb.toString();
	}
}
