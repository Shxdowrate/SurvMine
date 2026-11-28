package ru.survmine.settlement;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import ru.survmine.block.BuildingFlagBlock;
import ru.survmine.block.GateBlock;
import ru.survmine.entity.SettlerEntity;
import ru.survmine.task.Task;

/** Операции над поселением, вызываемые из блоков, сетевых пакетов и тиков. */
public final class SettlementService {
	private SettlementService() {
	}

	public static final int MAX_RADIUS = 96;

	// ===================== Основание и территория =====================

	public static boolean isBarrier(BlockState s) {
		Block b = s.getBlock();
		return b instanceof FenceBlock || b instanceof WallBlock || b instanceof FenceGateBlock || b instanceof GateBlock || b instanceof IronBarsBlock;
	}

	/** Есть ли в колонке барьер (забор, стена, ворота). gate[0] = true, если это модульные ворота. */
	private static boolean columnBarrier(ServerLevel level, int x, int z, int refY, boolean[] gate) {
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int from = Math.min(top, refY + 24);
		for (int y = from; y >= Math.max(level.getMinY(), Math.min(top, refY) - 14); y--) {
			m.set(x, y, z);
			BlockState s = level.getBlockState(m);
			if (s.isAir()) continue;
			if (s.getBlock() instanceof GateBlock) {
				gate[0] = true;
				return true;
			}
			if (isBarrier(s)) return true;
			if (s.getBlock() instanceof LeavesBlock) continue;
			if (s.isCollisionShapeFullBlock(level, m) && y < top - 1 && y <= refY + 2) return false;
		}
		return false;
	}

	public record FoundResult(boolean ok, String message, @Nullable Territory territory, Set<Long> gates) {
	}

	/** Заливка по колонкам от таверны до забора. */
	public static FoundResult computeTerritory(ServerLevel level, BlockPos center) {
		int size = MAX_RADIUS * 2 + 1;
		int minX = center.getX() - MAX_RADIUS, minZ = center.getZ() - MAX_RADIUS;
		BitSet inside = new BitSet(size * size);
		BitSet visited = new BitSet(size * size);
		ArrayDeque<int[]> q = new ArrayDeque<>();
		q.add(new int[]{center.getX(), center.getZ()});
		visited.set((center.getZ() - minZ) * size + (center.getX() - minX));
		Set<Long> gates = new HashSet<>();
		boolean[] g = new boolean[1];
		int refY = center.getY();
		while (!q.isEmpty()) {
			int[] c = q.poll();
			int lx = c[0] - minX, lz = c[1] - minZ;
			inside.set(lz * size + lx);
			int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
			for (int[] d : dirs) {
				int nx = c[0] + d[0], nz = c[1] + d[1];
				int nlx = nx - minX, nlz = nz - minZ;
				if (nlx < 0 || nlz < 0 || nlx >= size || nlz >= size) {
					return new FoundResult(false, "Периметр не замкнут: территория выходит за " + MAX_RADIUS + " блоков от таверны. Обнесите поселение забором.", null, gates);
				}
				int idx = nlz * size + nlx;
				if (visited.get(idx)) continue;
				visited.set(idx);
				g[0] = false;
				if (columnBarrier(level, nx, nz, refY, g)) {
					if (g[0]) {
						int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, nx, nz);
						for (int y = top + 2; y >= top - 14; y--) {
							BlockPos p = new BlockPos(nx, y, nz);
							if (level.getBlockState(p).getBlock() instanceof GateBlock) gates.add(p.asLong());
						}
					}
					inside.set(idx); // сам забор входит в территорию
					continue;
				}
				q.add(new int[]{nx, nz});
			}
		}
		if (gates.isEmpty()) {
			return new FoundResult(false, "В заборе нет ворот! Поселение не может существовать без ворот — поставьте модульные ворота в периметр.", null, gates);
		}
		// обрезаем до занятого прямоугольника
		int x0 = size, z0 = size, x1 = -1, z1 = -1;
		for (int i = inside.nextSetBit(0); i >= 0; i = inside.nextSetBit(i + 1)) {
			int lx = i % size, lz = i / size;
			x0 = Math.min(x0, lx);
			x1 = Math.max(x1, lx);
			z0 = Math.min(z0, lz);
			z1 = Math.max(z1, lz);
		}
		int w = x1 - x0 + 1, h = z1 - z0 + 1;
		BitSet cells = new BitSet(w * h);
		for (int i = inside.nextSetBit(0); i >= 0; i = inside.nextSetBit(i + 1)) {
			int lx = i % size - x0, lz = i / size - z0;
			cells.set(lz * w + lx);
		}
		Territory t = new Territory(minX + x0, minZ + z0, w, h, cells);
		return new FoundResult(true, "Территория: " + t.count + " блоков, ворот: " + gates.size(), t, gates);
	}

	public static void tryFound(ServerLevel level, Settlement s, BlockPos tavernFlag, @Nullable ServerPlayer player) {
		FoundResult r = computeTerritory(level, tavernFlag);
		if (!r.ok()) {
			if (player != null) player.sendSystemMessage(Component.literal("§c" + r.message()));
			if (s.founded) {
				if (player != null) player.sendSystemMessage(Component.literal("§7Поселение продолжает существовать в прежних границах."));
			}
			return;
		}
		boolean wasFounded = s.founded;
		s.founded = true;
		s.center = tavernFlag;
		s.territory = r.territory();
		s.gates.clear();
		s.gates.addAll(r.gates());
		if (s.lastDay < 0) s.lastDay = level.getOverworldClockTime() / 24000L;
		if (!wasFounded) {
			s.announce(level, "Поселение «" + s.name + "» основано! " + r.message(), ChatFormatting.GREEN);
		} else {
			s.announce(level, "Границы поселения обновлены. " + r.message(), ChatFormatting.AQUA);
		}
		SettlementData.dirty(level.getServer());
	}

	// ===================== Здания =====================

	private static void msg(@Nullable ServerPlayer p, Component c) {
		if (p != null) p.sendSystemMessage(c);
	}


	public static void assignType(ServerLevel level, BlockPos flag, BuildingType type, @Nullable ServerPlayer player) {
		Settlement s = SettlementData.of(level);
		BlockState st = level.getBlockState(flag);
		if (!(st.getBlock() instanceof BuildingFlagBlock)) return;
		if (type == BuildingType.TAVERN) {
			Building t = s.tavern();
			if (t != null && !t.flag.equals(flag)) {
				msg(player, Component.literal("§cВ поселении уже есть таверна (" + t.flag.toShortString() + "). Таверна может быть только одна."));
				return;
			}
		} else if (!s.founded) {
			msg(player, Component.literal("§eСначала основайте поселение: назначьте одному зданию тип «Таверна» и обнесите территорию забором с воротами."));
		}
		Building b = s.buildingAtFlag(flag);
		if (b == null) {
			b = new Building(s.nextBuildingId++, type, flag);
			s.buildings.put(b.id, b);
		} else {
			b.type = type;
		}
		b.rescan(level);
		Warehouse.invalidate();
		level.setBlock(flag, st.setValue(BuildingFlagBlock.KIND, type.ordinal() + 1), 3);
		msg(player, Component.literal("§a" + b.displayName() + "§7 — эффективность §f" + Math.round(b.efficiency * 100) + "%"));
		if (s.founded && !s.inTerritory(flag)) {
			msg(player, Component.literal("§eЗдание за пределами территории поселения — зомби здесь опаснее."));
		}
		if (type == BuildingType.TAVERN) tryFound(level, s, flag, player);
		SettlementData.dirty(level.getServer());
	}

	public static void onFlagRemoved(ServerLevel level, BlockPos flag) {
		Settlement s = SettlementData.of(level);
		Building b = s.buildingAtFlag(flag);
		if (b == null) return;
		s.buildings.remove(b.id);
		Warehouse.invalidate();
		s.globalTasks.removeIf(t -> t.type == ru.survmine.task.TaskType.WORK && t.p.getIntOr("building", -1) == b.id);
		for (Resident r : s.residents.values()) r.personal.removeIf(t -> t.type == ru.survmine.task.TaskType.WORK && t.p.getIntOr("building", -1) == b.id);
		if (b.type == BuildingType.TAVERN && s.founded) {
			s.announce(level, "Флаг таверны снят! Поселение живёт в прежних границах, но без таверны не придут новые люди.", ChatFormatting.YELLOW);
		} else {
			s.log("Здание «" + b.displayName() + "» расформировано");
		}
		SettlementData.dirty(level.getServer());
	}

	// ===================== Жители =====================

	@Nullable
	public static SettlerEntity findEntity(ServerLevel level, UUID id) {
		Entity e = level.getEntity(id);
		return e instanceof SettlerEntity se ? se : null;
	}

	public static void accept(ServerLevel level, UUID id, @Nullable ServerPlayer by) {
		Settlement s = SettlementData.of(level);
		Resident r = s.applicants.remove(id);
		if (r == null) return;
		r.arrivedDay = s.dayCount;
		r.status = "Новичок";
		s.residents.put(r.id, r);
		SettlerEntity e = findEntity(level, id);
		if (e != null) e.setRole(SettlerEntity.Role.RESIDENT);
		assignBed(level, s, r);
		s.announce(level, r.name + " принят(а) в поселение" + (by != null ? " (решение: " + by.getName().getString() + ")" : "") + ". Жителей: " + s.residents.size(), ChatFormatting.GREEN);
		SettlementData.dirty(level.getServer());
	}

	public static void reject(ServerLevel level, UUID id, @Nullable ServerPlayer by) {
		Settlement s = SettlementData.of(level);
		Resident r = s.applicants.remove(id);
		if (r == null) return;
		SettlerEntity e = findEntity(level, id);
		if (e != null) e.setRole(SettlerEntity.Role.LEAVING);
		s.log(r.name + " получил(а) отказ и уходит");
		SettlementData.dirty(level.getServer());
	}

	/** Найти свободную кровать в жилых домах. */
	public static void assignBed(ServerLevel level, Settlement s, Resident r) {
		if (r.bed != null && level.getBlockState(r.bed).getBlock() instanceof BedBlock) return;
		r.bed = null;
		Set<BlockPos> taken = new HashSet<>();
		for (Resident o : s.residents.values()) if (o.bed != null && o != r) taken.add(o.bed);
		for (Building b : s.ofType(BuildingType.DWELLING)) {
			for (BlockPos p : BlockPos.betweenClosed(b.box.minX(), b.box.minY(), b.box.minZ(), b.box.maxX(), b.box.maxY(), b.box.maxZ())) {
				BlockState st = level.getBlockState(p);
				if (st.getBlock() instanceof BedBlock && st.getValue(BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD && !taken.contains(p)) {
					r.bed = p.immutable();
					return;
				}
			}
		}
	}

	public static void escape(ServerLevel level, Settlement s, Resident r, String reason) {
		s.removeResident(r.id);
		r.personal.clear();
		r.globalTask = -1;
		r.bed = null;
		r.status = reason;
		s.escaped.add(r);
		SettlerEntity e = findEntity(level, r.id);
		if (e != null) {
			e.dropInventory();
			e.discard();
		}
		s.announce(level, r.name + " сбежал(а) из поселения: " + reason, ChatFormatting.RED);
		SettlementData.dirty(level.getServer());
	}

	// ===================== Задачи =====================

	public static void addTask(ServerLevel level, Task t, @Nullable UUID personalFor) {
		Settlement s = SettlementData.of(level);
		if (personalFor != null) {
			Resident r = s.residents.get(personalFor);
			if (r == null) return;
			r.personal.add(t);
		} else {
			s.globalTasks.add(t);
		}
		SettlementData.dirty(level.getServer());
	}

	public static void removeTask(ServerLevel level, int taskId) {
		Settlement s = SettlementData.of(level);
		s.globalTasks.removeIf(t -> t.id == taskId);
		for (Resident r : s.residents.values()) {
			r.personal.removeIf(t -> t.id == taskId);
			if (r.globalTask == taskId) r.globalTask = -1;
		}
		SettlementData.dirty(level.getServer());
	}

	public static void moveTask(ServerLevel level, int taskId, int dir) {
		Settlement s = SettlementData.of(level);
		if (moveIn(s.globalTasks, taskId, dir)) return;
		for (Resident r : s.residents.values()) if (moveIn(r.personal, taskId, dir)) return;
	}

	private static boolean moveIn(List<Task> list, int id, int dir) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).id == id) {
				int j = i + dir;
				if (j >= 0 && j < list.size()) Collections.swap(list, i, j);
				return true;
			}
		}
		return false;
	}
}
