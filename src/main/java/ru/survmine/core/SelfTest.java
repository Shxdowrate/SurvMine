package ru.survmine.core;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import ru.survmine.SurvMine;
import ru.survmine.block.GateBlock;
import ru.survmine.entity.SettlerEntity;
import ru.survmine.settlement.*;
import ru.survmine.task.Resource;
import ru.survmine.task.Task;
import ru.survmine.task.TaskType;

/** Отладка: строит тестовое поселение и печатает отчёт в лог сервера (/survmine selftest, /survmine report). */
public final class SelfTest {
	private SelfTest() {
	}

	private static void set(ServerLevel l, BlockPos p, BlockState s) {
		l.setBlock(p, s, 3);
	}

	private static void house(ServerLevel l, BlockPos c, int r, int h, BlockState wall) {
		for (int dx = -r; dx <= r; dx++)
			for (int dz = -r; dz <= r; dz++) {
				set(l, c.offset(dx, -1, dz), Blocks.COBBLESTONE.defaultBlockState());
				for (int y = 0; y < h; y++) {
					boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
					boolean door = dz == r && dx == 0 && y < 2;
					set(l, c.offset(dx, y, dz), edge && !door ? wall : Blocks.AIR.defaultBlockState());
				}
				set(l, c.offset(dx, h, dz), Blocks.OAK_PLANKS.defaultBlockState());
			}
		set(l, c.offset(0, 0, r), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH));
		set(l, c.offset(0, 1, r), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
		set(l, c.offset(-r + 1, 1, -r + 1), Blocks.TORCH.defaultBlockState());
		set(l, c.offset(r - 1, 1, -r + 1), Blocks.TORCH.defaultBlockState());
	}

	public static String run(ServerLevel l, BlockPos origin) {
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ());
		BlockPos o = new BlockPos(origin.getX(), y, origin.getZ());
		// площадка
		for (int dx = -16; dx <= 16; dx++)
			for (int dz = -16; dz <= 16; dz++) {
				set(l, o.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState());
				for (int dy = 0; dy < 8; dy++) set(l, o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
			}
		// забор 25x25 с воротами на юге
		for (int k = -12; k <= 12; k++) {
			for (BlockPos p : new BlockPos[]{o.offset(k, 0, -12), o.offset(k, 0, 12), o.offset(-12, 0, k), o.offset(12, 0, k)}) {
				set(l, p, Blocks.OAK_FENCE.defaultBlockState());
			}
		}
		GateBlock gate = ModBlocks.GATES.get("gate_double_wood");
		for (int dx = -1; dx <= 1; dx++) {
			set(l, o.offset(dx, 0, 12), gate.defaultBlockState().setValue(GateBlock.AXIS, Direction.Axis.X));
			set(l, o.offset(dx, 1, 12), gate.defaultBlockState().setValue(GateBlock.AXIS, Direction.Axis.X));
		}
		// таверна
		BlockPos tav = o.offset(-6, 0, -6);
		house(l, tav, 3, 4, Blocks.STONE_BRICKS.defaultBlockState());
		set(l, tav.offset(-2, 0, -2), Blocks.CRAFTING_TABLE.defaultBlockState());
		set(l, tav.offset(2, 0, -2), Blocks.BARREL.defaultBlockState());
		set(l, tav.offset(2, 0, 0), Blocks.BARREL.defaultBlockState());
		set(l, tav.offset(-2, 0, 0), Blocks.FURNACE.defaultBlockState());
		set(l, tav, ModBlocks.BUILDING_FLAG.defaultBlockState());
		// склад
		BlockPos wh = o.offset(6, 0, -6);
		house(l, wh, 3, 4, Blocks.OAK_PLANKS.defaultBlockState());
		set(l, wh.offset(-2, 0, -2), Blocks.CHEST.defaultBlockState());
		set(l, wh.offset(2, 0, -2), Blocks.CHEST.defaultBlockState());
		set(l, wh, ModBlocks.BUILDING_FLAG.defaultBlockState());
		// жилой дом
		BlockPos dw = o.offset(-6, 0, 5);
		house(l, dw, 3, 4, Blocks.SPRUCE_PLANKS.defaultBlockState());
		for (int i = 0; i < 3; i++) {
			BlockPos foot = dw.offset(-2 + i * 2, 0, -1);
			set(l, foot, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
			set(l, foot.north(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
		}
		set(l, dw.offset(2, 0, 1), ModBlocks.BUILDING_FLAG.defaultBlockState());
		// резиденция
		BlockPos res = o.offset(6, 0, 5);
		house(l, res, 3, 4, Blocks.BRICKS.defaultBlockState());
		set(l, res.offset(-2, 0, -2), Blocks.LECTERN.defaultBlockState());
		for (int i = 0; i < 3; i++) set(l, res.offset(-1 + i, 0, -2), Blocks.BOOKSHELF.defaultBlockState());
		set(l, res.offset(2, 0, 1), ModBlocks.BUILDING_FLAG.defaultBlockState());

		// цех (вне забора не нужен — внутри, маленький)
		BlockPos ws = o.offset(0, 0, -6);
		house(l, ws, 2, 3, Blocks.OAK_PLANKS.defaultBlockState());
		set(l, ws.offset(-1, 0, -1), Blocks.CRAFTING_TABLE.defaultBlockState());
		set(l, ws.offset(1, 0, -1), Blocks.FURNACE.defaultBlockState());
		set(l, ws.offset(1, 0, 0), ModBlocks.BUILDING_FLAG.defaultBlockState());
		Settlement s = SettlementData.of(l);
		SettlementService.assignType(l, ws.offset(1, 0, 0), BuildingType.WORKSHOP, null);
		SettlementService.assignType(l, tav, BuildingType.TAVERN, null);
		SettlementService.assignType(l, wh, BuildingType.WAREHOUSE, null);
		SettlementService.assignType(l, dw.offset(2, 0, 1), BuildingType.DWELLING, null);
		SettlementService.assignType(l, res.offset(2, 0, 1), BuildingType.RESIDENCE, null);
		// склад: еда и материалы
		if (l.getBlockEntity(wh.offset(-2, 0, -2)) instanceof Container c) {
			c.setItem(0, new ItemStack(Items.BREAD, 32));
			c.setItem(1, new ItemStack(Items.OAK_LOG, 32));
			c.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
			c.setItem(3, new ItemStack(Items.WHEAT, 12));
			c.setItem(4, new ItemStack(Items.OAK_PLANKS, 64));
		}
		// жители
		for (int i = 0; i < 4; i++) {
			SettlerEntity e = ModEntities.SETTLER.create(l, EntitySpawnReason.COMMAND);
			if (e == null) continue;
			e.snapTo(o.getX() + i, o.getY(), o.getZ(), 0, 0);
			l.addFreshEntity(e);
			Resident r = ru.survmine.entity.Dossier.generate(l.getRandom(), e.getUUID(), s.dayCount);
			e.setSkin(r.skin);
			e.setCustomName(net.minecraft.network.chat.Component.literal(r.name));
			e.setRole(SettlerEntity.Role.APPLICANT);
			s.applicants.put(r.id, r);
			SettlementService.accept(l, e.getUUID(), null);
			if (i == 0) {
				e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.PISTOL));
				e.inventory.addItem(new ItemStack(ModItems.PISTOL_AMMO, 48));
			}
		}
		// турели у ворот
		set(l, o.offset(-3, 0, 10), ModBlocks.TURRET_MG.defaultBlockState());
		if (l.getBlockEntity(o.offset(-3, 0, 10)) instanceof Container c) c.setItem(0, new ItemStack(ModItems.RIFLE_AMMO, 64));
		set(l, o.offset(3, 0, 10), ModBlocks.TURRET_SLOT.defaultBlockState());
		if (l.getBlockEntity(o.offset(3, 0, 10)) instanceof Container c) {
			c.setItem(0, new ItemStack(ModItems.SHOTGUN));
			c.setItem(1, new ItemStack(ModItems.SHOTGUN_SHELL, 32));
		}
		set(l, o.offset(0, 0, 9), ModBlocks.TURRET_FLAME.defaultBlockState());
		if (l.getBlockEntity(o.offset(0, 0, 9)) instanceof Container c) c.setItem(0, new ItemStack(Items.COAL, 16));
		// задачи
		Task g = s.newTask(TaskType.GATHER);
		g.p.putString("res", Resource.WOOD.name());
		g.goal = 6;
		s.globalTasks.add(g);
		Building rb = null;
		for (Building b : s.buildings.values()) if (b.type == BuildingType.RESIDENCE) rb = b;
		if (rb != null) {
			Task w = s.newTask(TaskType.WORK);
			w.p.putInt("building", rb.id);
			w.workers = 1;
			s.globalTasks.add(w);
		}
		Task d = s.newTask(TaskType.CRAFT);
		d.p.putString("item", "minecraft:chest");
		d.goal = 1;
		s.globalTasks.add(d);
		// сохраним чертёж таверны
		Blueprint bp = Blueprint.capture(l, "Таверна", tav.offset(-3, -1, -3), tav.offset(3, 4, 3));
		s.blueprints.put(bp.name, bp);
		Blueprint shed = Blueprint.capture(l, "Сарай", ws.offset(-2, -1, -2), ws.offset(2, 3, 2));
		s.blueprints.put(shed.name, shed);
		Task b = s.newTask(TaskType.BUILD);
		b.p.putString("bp", shed.name);
		b.p.putLong("origin", o.offset(-30, 0, -2).asLong());
		b.p.putInt("rot", 1);
		b.workers = 2;
		b.goal = shed.volume();
		s.globalTasks.add(0, b);
		SettlementData.dirty(l.getServer());
		return "Тест построен у " + o.toShortString() + ", основано=" + s.founded + ", зданий=" + s.buildings.size() + ", жителей=" + s.residents.size()
			+ ", территория=" + (s.territory == null ? 0 : s.territory.count);
	}

	public static void zombies(ServerLevel l, BlockPos o, int n) {
		for (int i = 0; i < n; i++) {
			BlockPos p = o.offset(-2 + i, 0, 20);
			int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
			EntityType.ZOMBIE.spawn(l, new BlockPos(p.getX(), y, p.getZ()), EntitySpawnReason.COMMAND);
		}
	}

	public static void report(ServerLevel l) {
		Settlement s = SettlementData.of(l);
		SurvMine.LOGGER.info("=== ОТЧЁТ: основано={}, день={}, зданий={}, жителей={}, заявок={}, задач={}, урон ворот={}", s.founded, s.dayCount, s.buildings.size(),
			s.residents.size(), s.applicants.size(), s.globalTasks.size(), s.damage);
		for (Building b : s.buildings.values()) SurvMine.LOGGER.info("  здание {} эфф={} кроватей={} {}", b.displayName(), b.efficiency, b.beds, b.notes);
		for (Resident r : s.residents.values()) {
			Task t = s.currentTask(r);
			SurvMine.LOGGER.info("  житель {} статус='{}' голод={} задача={} pos={} bed={}", r.name, r.status, (int)r.hunger, t == null ? "-" : t.describe(s) + " [" + t.state + "]",
				r.lastPos.toShortString(), r.bed);
		}
		for (Task t : s.globalTasks) SurvMine.LOGGER.info("  задача #{} {} [{}] назначено={}", t.id, t.describe(s), t.state, t.assigned.size());
		SurvMine.LOGGER.info("  точек лута сгенерировано: {}", ru.survmine.world.LootCaches.placed);
		for (BlockPos tp : new BlockPos[]{s.center.offset(3, 0, 16), s.center.offset(9, 0, 16), s.center.offset(6, 0, 15)}) {
			if (l.getBlockEntity(tp) instanceof ru.survmine.block.TurretBlockEntity t) {
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < t.getContainerSize(); i++) if (!t.getItem(i).isEmpty()) sb.append(t.getItem(i).getCount()).append("x").append(t.getItem(i).getItem()).append(" ");
				SurvMine.LOGGER.info("  турель {} цель={} {}", t.kind(), t.targetId, sb);
			}
		}
		var sum = Warehouse.summary(l, s);
		SurvMine.LOGGER.info("  склад: {}", sum);
		for (String line : s.log.subList(0, Math.min(6, s.log.size()))) SurvMine.LOGGER.info("  журнал: {}", line);
		for (var z : l.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, new net.minecraft.world.phys.AABB(s.center).inflate(64))) {
			SurvMine.LOGGER.info("  зомби {} цель={} идёт={} hp={}", z.blockPosition().toShortString(), z.getTarget() == null ? "-" : z.getTarget().getName().getString(),
				z.getNavigation().isInProgress(), z.getHealth());
		}
	}

	static UUID none() {
		return null;
	}
}
