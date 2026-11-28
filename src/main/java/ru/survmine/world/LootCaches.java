package ru.survmine.world;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;
import ru.survmine.SurvMine;
import ru.survmine.core.ModBlocks;

/** Точки лута по миру: брошенные лагеря, лачуги, машины и военные ящики. */
public final class LootCaches {
	private LootCaches() {
	}

	public static final ResourceKey<LootTable> CAMP = key("chests/camp");
	public static final ResourceKey<LootTable> SHACK = key("chests/shack");
	public static final ResourceKey<LootTable> CAR = key("chests/car");
	public static final ResourceKey<LootTable> MILITARY = key("chests/military");

	private static ResourceKey<LootTable> key(String p) {
		return ResourceKey.create(Registries.LOOT_TABLE, SurvMine.id(p));
	}

	public static int placed;

	public static void decorate(WorldGenLevel level, ChunkAccess chunk, boolean flat) {
		try {
			int cx = chunk.getPos().x(), cz = chunk.getPos().z();
			Random rnd = new Random(level.getSeed() ^ (cx * 341873128712L + cz * 132897987541L) ^ 0x5A17L);
			if (rnd.nextInt(flat ? 12 : 14) != 0) return;
			int x = (cx << 4) + 4 + rnd.nextInt(8);
			int z = (cz << 4) + 4 + rnd.nextInt(8);
			int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
			BlockPos base = new BlockPos(x, y, z);
			BlockState ground = level.getBlockState(base.below());
			if (!ground.getFluidState().isEmpty() || ground.getBlock() instanceof LeavesBlock || ground.isAir()) return;
			if (y <= level.getSeaLevel()) return;
			placed++;
			int variant = rnd.nextInt(10);
			if (variant < 4) camp(level, base, rnd);
			else if (variant < 7) shack(level, base, rnd);
			else if (variant < 9) car(level, base, rnd);
			else military(level, base, rnd);
		} catch (Exception e) {
			// генерация лута не должна ломать мир
		}
	}

	private static void set(WorldGenLevel l, BlockPos p, BlockState s) {
		l.setBlock(p, s, 2);
	}

	private static void chest(WorldGenLevel l, BlockPos p, Block block, Direction facing, ResourceKey<LootTable> table, Random rnd) {
		BlockState s = block.defaultBlockState();
		if (s.hasProperty(ChestBlock.FACING)) s = s.setValue(ChestBlock.FACING, facing);
		else if (s.hasProperty(BarrelBlock.FACING)) s = s.setValue(BarrelBlock.FACING, Direction.UP);
		set(l, p, s);
		if (l.getBlockEntity(p) instanceof RandomizableContainer rc) rc.setLootTable(table, rnd.nextLong());
	}

	private static void ground(WorldGenLevel l, BlockPos p) {
		// подсыпаем опору, чтобы постройка не висела
		for (int d = 1; d <= 3; d++) {
			BlockPos q = p.below(d);
			if (l.getBlockState(q).isAir() || l.getBlockState(q).canBeReplaced()) set(l, q, Blocks.DIRT.defaultBlockState());
			else break;
		}
	}

	private static void camp(WorldGenLevel l, BlockPos b, Random rnd) {
		set(l, b, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		set(l, b.offset(2, 0, 0), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
		set(l, b.offset(-2, 0, 0), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
		set(l, b.offset(0, 0, 2), ModBlocks.TENT.defaultBlockState().setValue(ru.survmine.block.TentBlock.FACING, Direction.NORTH));
		ground(l, b.offset(0, 0, 2));
		chest(l, b.offset(1, 0, 2), Blocks.BARREL, Direction.NORTH, CAMP, rnd);
		if (rnd.nextBoolean()) set(l, b.offset(-1, 0, -2), Blocks.COBWEB.defaultBlockState());
	}

	private static void shack(WorldGenLevel l, BlockPos b, Random rnd) {
		BlockState wall = rnd.nextBoolean() ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
		BlockState floor = Blocks.COARSE_DIRT.defaultBlockState();
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) {
				set(l, b.offset(dx, -1, dz), floor);
				ground(l, b.offset(dx, -1, dz));
				boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				for (int dy = 0; dy < 3; dy++) {
					BlockPos p = b.offset(dx, dy, dz);
					if (edge) {
						boolean door = dz == -2 && dx == 0 && dy < 2;
						boolean ruined = rnd.nextInt(5) == 0 && dy > 0;
						set(l, p, door || ruined ? Blocks.AIR.defaultBlockState() : wall);
					} else set(l, p, Blocks.AIR.defaultBlockState());
				}
				if (rnd.nextInt(3) > 0) set(l, b.offset(dx, 3, dz), Blocks.SPRUCE_SLAB.defaultBlockState());
			}
		chest(l, b.offset(1, 0, 1), Blocks.CHEST, Direction.WEST, SHACK, rnd);
		set(l, b.offset(-1, 0, 1), Blocks.CRAFTING_TABLE.defaultBlockState());
		if (rnd.nextBoolean()) set(l, b.offset(-1, 0, 0), Blocks.COBWEB.defaultBlockState());
	}

	private static void car(WorldGenLevel l, BlockPos b, Random rnd) {
		BlockState body = rnd.nextBoolean() ? Blocks.RED_TERRACOTTA.defaultBlockState() : Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState();
		BlockState wheel = Blocks.BLACK_WOOL.defaultBlockState();
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
		for (int dx = -2; dx <= 2; dx++) {
			set(l, b.offset(dx, 0, 0), body);
			set(l, b.offset(dx, 0, 1), body);
			ground(l, b.offset(dx, 0, 0));
			ground(l, b.offset(dx, 0, 1));
		}
		set(l, b.offset(-2, 0, -1), wheel);
		set(l, b.offset(2, 0, -1), wheel);
		set(l, b.offset(-2, 0, 2), wheel);
		set(l, b.offset(2, 0, 2), wheel);
		for (int dx = -1; dx <= 1; dx++) {
			set(l, b.offset(dx, 1, 0), dx == 0 ? body : glass);
			set(l, b.offset(dx, 1, 1), dx == 0 ? body : glass);
		}
		chest(l, b.offset(2, 1, 0), Blocks.CHEST, Direction.EAST, CAR, rnd);
	}

	private static void military(WorldGenLevel l, BlockPos b, Random rnd) {
		BlockState sand = Blocks.SAND.defaultBlockState();
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) {
				boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				if (edge && rnd.nextInt(4) > 0) {
					set(l, b.offset(dx, 0, dz), sand);
					ground(l, b.offset(dx, 0, dz));
					if (rnd.nextBoolean()) set(l, b.offset(dx, 1, dz), sand);
				}
			}
		chest(l, b, Blocks.BARREL, Direction.UP, MILITARY, rnd);
		chest(l, b.offset(1, 0, 0), Blocks.CHEST, Direction.NORTH, MILITARY, rnd);
		set(l, b.offset(-1, 0, 0), ModBlocks.BARBED_WIRE.defaultBlockState());
		set(l, b.offset(0, 0, 1), Blocks.IRON_BARS.defaultBlockState());
	}
}
