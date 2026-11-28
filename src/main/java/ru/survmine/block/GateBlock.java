package ru.survmine.block;

import com.mojang.serialization.MapCodec;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import ru.survmine.core.SMWorld;
import ru.survmine.settlement.Settlement;
import ru.survmine.settlement.SettlementData;

/**
 * Модульные ворота. Блоки одного типа, стоящие рядом в одной плоскости, объединяются в одни ворота.
 * Клик по любой части открывает/закрывает все ворота целиком.
 */
public class GateBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	/** true — правая половина (для двустворчатых), для одностворчатых всегда false. */
	public static final BooleanProperty RIGHT = BooleanProperty.create("right");
	/** Верхний ряд (для подъёмных ворот там «сворачивается» полотно). */
	public static final BooleanProperty TOP = BooleanProperty.create("top");

	public final GateType type;
	public final GateMaterial material;

	private static final VoxelShape CLOSED_X = Block.box(0, 0, 6, 16, 16, 10);
	private static final VoxelShape CLOSED_Z = Block.box(6, 0, 0, 10, 16, 16);
	private static final VoxelShape PORT_X = Block.box(0, 0, 7, 16, 16, 9);
	private static final VoxelShape PORT_Z = Block.box(7, 0, 0, 9, 16, 16);
	private static final VoxelShape OPEN_X_L = Block.box(0, 0, 0, 3, 16, 16);
	private static final VoxelShape OPEN_X_R = Block.box(13, 0, 0, 16, 16, 16);
	private static final VoxelShape OPEN_Z_L = Block.box(0, 0, 0, 16, 16, 3);
	private static final VoxelShape OPEN_Z_R = Block.box(0, 0, 13, 16, 16, 16);
	private static final VoxelShape ROLL_X = Block.box(0, 10, 4, 16, 16, 12);
	private static final VoxelShape ROLL_Z = Block.box(4, 10, 0, 12, 16, 16);

	public GateBlock(GateType type, GateMaterial material, BlockBehaviour.Properties props) {
		super(props);
		this.type = type;
		this.material = material;
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(OPEN, false).setValue(RIGHT, false).setValue(TOP, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return simpleCodec(p -> new GateBlock(type, material, p));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(AXIS, OPEN, RIGHT, TOP);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		Direction.Axis axis = ctx.getHorizontalDirection().getClockWise().getAxis();
		Level level = ctx.getLevel();
		BlockPos pos = ctx.getClickedPos();
		// подхватываем ориентацию соседних ворот
		for (Direction d : new Direction[]{Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			BlockState n = level.getBlockState(pos.relative(d));
			if (n.getBlock() == this) {
				Direction.Axis na = n.getValue(AXIS);
				if (d.getAxis() == Direction.Axis.Y || d.getAxis() == na) {
					return defaultBlockState().setValue(AXIS, na).setValue(OPEN, n.getValue(OPEN));
				}
			}
		}
		return defaultBlockState().setValue(AXIS, axis);
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		boolean x = s.getValue(AXIS) == Direction.Axis.X;
		if (!s.getValue(OPEN)) {
			if (type == GateType.PORTCULLIS) return x ? PORT_X : PORT_Z;
			return x ? CLOSED_X : CLOSED_Z;
		}
		if (type.hinged()) {
			boolean r = s.getValue(RIGHT);
			if (x) return r ? OPEN_X_R : OPEN_X_L;
			return r ? OPEN_Z_R : OPEN_Z_L;
		}
		if (type.lifting() && s.getValue(TOP)) return x ? ROLL_X : ROLL_Z;
		return Shapes.empty();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		if (s.getValue(OPEN) && !type.hinged()) {
			return type.lifting() && s.getValue(TOP) ? getShape(s, level, pos, ctx) : Shapes.empty();
		}
		if (!s.getValue(OPEN)) {
			// закрытые ворота выше забора — их не перепрыгнуть
			boolean x = s.getValue(AXIS) == Direction.Axis.X;
			return x ? Block.box(0, 0, 6, 16, 24, 10) : Block.box(6, 0, 0, 10, 24, 16);
		}
		return getShape(s, level, pos, ctx);
	}

	@Override
	protected VoxelShape getVisualShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		// сквозь решётку видно и можно стрелять
		if (type == GateType.PORTCULLIS) return Shapes.empty();
		return getShape(s, level, pos, ctx);
	}

	@Override
	protected boolean isPathfindable(BlockState s, PathComputationType t) {
		return s.getValue(OPEN);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			toggle(level, pos, !state.getValue(OPEN));
		}
		return InteractionResult.SUCCESS;
	}

	/** Все блоки этих ворот. */
	public static List<BlockPos> component(BlockGetter level, BlockPos start) {
		BlockState s0 = level.getBlockState(start);
		List<BlockPos> out = new ArrayList<>();
		if (!(s0.getBlock() instanceof GateBlock)) return out;
		Block block = s0.getBlock();
		Direction.Axis axis = s0.getValue(AXIS);
		Direction a = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		q.add(start);
		seen.add(start);
		while (!q.isEmpty() && out.size() < 160) {
			BlockPos p = q.poll();
			out.add(p);
			for (BlockPos n : new BlockPos[]{p.above(), p.below(), p.relative(a), p.relative(a.getOpposite())}) {
				if (seen.contains(n)) continue;
				BlockState ns = level.getBlockState(n);
				if (ns.getBlock() == block && ns.getValue(AXIS) == axis) {
					seen.add(n);
					q.add(n);
				}
			}
		}
		return out;
	}

	public static void toggle(Level level, BlockPos pos, boolean open) {
		List<BlockPos> comp = component(level, pos);
		if (comp.isEmpty()) return;
		GateBlock gb = (GateBlock)level.getBlockState(pos).getBlock();
		for (BlockPos p : comp) {
			BlockState s = level.getBlockState(p);
			if (s.getValue(OPEN) != open) level.setBlock(p, s.setValue(OPEN, open), 2 | 8);
		}
		SoundEvent snd = switch (gb.material) {
			case WOOD -> open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE;
			default -> open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE;
		};
		if (gb.type.lifting() || gb.type == GateType.SLIDING) snd = open ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT;
		level.playSound(null, pos, snd, SoundSource.BLOCKS, 1f, gb.material == GateMaterial.STEEL ? 0.7f : 0.9f);
	}

	public static boolean isOpen(BlockGetter level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		return s.getBlock() instanceof GateBlock && s.getValue(OPEN);
	}

	/** Пересчитать «левую/правую» половины и верхний ряд у всех ворот, к которым примыкает pos. */
	public static void refresh(Level level, BlockPos pos) {
		List<BlockPos> comp = component(level, pos);
		if (comp.isEmpty()) return;
		BlockState s0 = level.getBlockState(pos);
		GateBlock gb = (GateBlock)s0.getBlock();
		Direction.Axis axis = s0.getValue(AXIS);
		int minA = Integer.MAX_VALUE, maxA = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
		for (BlockPos p : comp) {
			int c = axis == Direction.Axis.X ? p.getX() : p.getZ();
			minA = Math.min(minA, c);
			maxA = Math.max(maxA, c);
			minY = Math.min(minY, p.getY());
			maxY = Math.max(maxY, p.getY());
		}
		double mid = (minA + maxA) / 2.0;
		for (BlockPos p : comp) {
			BlockState s = level.getBlockState(p);
			int c = axis == Direction.Axis.X ? p.getX() : p.getZ();
			boolean right = gb.type == GateType.DOUBLE && c > mid;
			boolean top = p.getY() == maxY && (maxY > minY || gb.type.lifting());
			BlockState ns = s.setValue(RIGHT, right).setValue(TOP, top);
			if (ns != s) level.setBlock(p, ns, 2 | 16);
		}
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
		super.onPlace(state, level, pos, oldState, moved);
		if (level.isClientSide() || oldState.getBlock() == this) return;
		refresh(level, pos);
		if (level instanceof ServerLevel sl && SMWorld.isSettlementLevel(sl)) {
			Settlement s = SettlementData.of(sl);
			s.gates.add(pos.asLong());
			SettlementData.dirty(sl.getServer());
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
		super.affectNeighborsAfterRemoval(state, level, pos, moved);
		if (SMWorld.isSettlementLevel(level)) {
			Settlement s = SettlementData.of(level);
			s.gates.remove(pos.asLong());
			s.damage.remove(pos.asLong());
			SettlementData.dirty(level.getServer());
		}
		for (Direction d : Direction.values()) {
			BlockPos n = pos.relative(d);
			if (level.getBlockState(n).getBlock() == this) refresh(level, n);
		}
	}
}
