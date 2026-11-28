package ru.survmine.settlement;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Общий склад поселения: все сундуки и бочки в зданиях-складах (если складов нет — в таверне). */
public final class Warehouse {
	private Warehouse() {
	}

	private static final Map<Integer, List<BlockPos>> CACHE = new HashMap<>();
	private static final Map<Integer, Long> CACHE_TIME = new HashMap<>();

	public static void invalidate() {
		CACHE.clear();
		CACHE_TIME.clear();
	}

	public static List<Building> storageBuildings(Settlement s) {
		List<Building> l = s.ofType(BuildingType.WAREHOUSE);
		if (l.isEmpty()) l = s.ofType(BuildingType.TAVERN);
		return l;
	}

	private static List<BlockPos> positions(ServerLevel level, Building b) {
		long now = level.getGameTime();
		Long t = CACHE_TIME.get(b.id);
		if (t != null && now - t < 200) return CACHE.get(b.id);
		List<BlockPos> list = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(b.box.minX(), b.box.minY(), b.box.minZ(), b.box.maxX(), b.box.maxY(), b.box.maxZ())) {
			BlockState st = level.getBlockState(p);
			if (BuildingType.isStorage(st)) list.add(p.immutable());
		}
		CACHE.put(b.id, list);
		CACHE_TIME.put(b.id, now);
		return list;
	}

	public static List<Container> containers(ServerLevel level, Settlement s) {
		List<Container> out = new ArrayList<>();
		for (Building b : storageBuildings(s)) {
			for (BlockPos p : positions(level, b)) {
				if (!level.isLoaded(p)) continue;
				BlockEntity be = level.getBlockEntity(p);
				if (be instanceof Container c) out.add(c);
			}
		}
		return out;
	}

	@org.jetbrains.annotations.Nullable
	public static BlockPos nearestStorage(ServerLevel level, Settlement s, BlockPos from) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (Building b : storageBuildings(s)) {
			for (BlockPos p : positions(level, b)) {
				double d = p.distSqr(from);
				if (d < bd) {
					bd = d;
					best = p;
				}
			}
		}
		return best;
	}

	public static boolean hasStorage(ServerLevel level, Settlement s) {
		return !containers(level, s).isEmpty();
	}

	public static int count(ServerLevel level, Settlement s, Predicate<ItemStack> p) {
		int c = 0;
		for (Container ct : containers(level, s)) {
			for (int i = 0; i < ct.getContainerSize(); i++) {
				ItemStack st = ct.getItem(i);
				if (!st.isEmpty() && p.test(st)) c += st.getCount();
			}
		}
		return c;
	}

	public static int count(ServerLevel level, Settlement s, Item item) {
		return count(level, s, st -> st.is(item));
	}

	/** Забрать до count предметов; возвращает список стаков. */
	public static List<ItemStack> extract(ServerLevel level, Settlement s, Predicate<ItemStack> p, int count) {
		List<ItemStack> out = new ArrayList<>();
		int left = count;
		for (Container ct : containers(level, s)) {
			for (int i = 0; i < ct.getContainerSize() && left > 0; i++) {
				ItemStack st = ct.getItem(i);
				if (st.isEmpty() || !p.test(st)) continue;
				int n = Math.min(left, st.getCount());
				out.add(st.split(n));
				left -= n;
				ct.setChanged();
			}
			if (left <= 0) break;
		}
		return out;
	}

	public static int extractCount(ServerLevel level, Settlement s, Item item, int count) {
		int c = 0;
		for (ItemStack st : extract(level, s, x -> x.is(item), count)) c += st.getCount();
		return c;
	}

	/** Положить стак на склад. Возвращает остаток. */
	public static ItemStack insert(ServerLevel level, Settlement s, ItemStack stack) {
		if (stack.isEmpty()) return ItemStack.EMPTY;
		List<Container> cs = containers(level, s);
		// сначала дополняем существующие стаки
		for (Container ct : cs) {
			for (int i = 0; i < ct.getContainerSize() && !stack.isEmpty(); i++) {
				ItemStack st = ct.getItem(i);
				if (!st.isEmpty() && ItemStack.isSameItemSameComponents(st, stack) && st.getCount() < st.getMaxStackSize()) {
					int n = Math.min(stack.getCount(), st.getMaxStackSize() - st.getCount());
					st.grow(n);
					stack.shrink(n);
					ct.setChanged();
				}
			}
		}
		for (Container ct : cs) {
			for (int i = 0; i < ct.getContainerSize() && !stack.isEmpty(); i++) {
				if (ct.getItem(i).isEmpty() && ct.canPlaceItem(i, stack)) {
					ct.setItem(i, stack.copy());
					stack.setCount(0);
					ct.setChanged();
				}
			}
		}
		return stack.isEmpty() ? ItemStack.EMPTY : stack;
	}

	/** Сводка содержимого склада: предмет → количество. */
	public static Map<Item, Integer> summary(ServerLevel level, Settlement s) {
		Map<Item, Integer> m = new HashMap<>();
		for (Container ct : containers(level, s)) {
			for (int i = 0; i < ct.getContainerSize(); i++) {
				ItemStack st = ct.getItem(i);
				if (!st.isEmpty()) m.merge(st.getItem(), st.getCount(), Integer::sum);
			}
		}
		return m;
	}

	public static int freeSlots(ServerLevel level, Settlement s) {
		int c = 0;
		for (Container ct : containers(level, s)) for (int i = 0; i < ct.getContainerSize(); i++) if (ct.getItem(i).isEmpty()) c++;
		return c;
	}

	static boolean isChest(BlockState s) {
		return s.getBlock() instanceof ChestBlock;
	}
}
