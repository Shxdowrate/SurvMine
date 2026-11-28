package ru.survmine.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Буржуйка: топится углём/дровами, греет вокруг себя. */
public class HeaterBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final IntegerProperty FUEL = IntegerProperty.create("fuel", 0, 8);
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 15, 14);
	/** Одна единица топлива горит 30 секунд. */
	public static final int TICKS_PER_FUEL = 600;

	public HeaterBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(FUEL, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return simpleCodec(HeaterBlock::new);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, LIT, FUEL);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	public static int fuelValue(ItemStack s) {
		if (s.is(Items.COAL) || s.is(Items.CHARCOAL)) return 4;
		if (s.is(Items.COAL_BLOCK)) return 8;
		if (s.is(Items.BLAZE_ROD)) return 8;
		if (s.is(ItemTags.LOGS_THAT_BURN)) return 2;
		if (s.is(ItemTags.PLANKS)) return 1;
		return 0;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		int v = fuelValue(stack);
		if (v <= 0) return InteractionResult.TRY_WITH_EMPTY_HAND;
		int fuel = state.getValue(FUEL);
		if (fuel >= 8) {
			if (!level.isClientSide()) player.sendOverlayMessage(Component.literal("Буржуйка уже полная"));
			return InteractionResult.SUCCESS;
		}
		if (!level.isClientSide()) {
			if (!player.getAbilities().instabuild) stack.shrink(1);
			level.setBlock(pos, state.setValue(FUEL, Math.min(8, fuel + v)).setValue(LIT, true), 3);
			level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
			level.scheduleTick(pos, this, TICKS_PER_FUEL);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.sendOverlayMessage(Component.literal("Топливо: " + state.getValue(FUEL) + "/8 (уголь, дрова, доски)"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int fuel = state.getValue(FUEL);
		if (fuel <= 1) {
			level.setBlock(pos, state.setValue(FUEL, 0).setValue(LIT, false), 3);
		} else {
			level.setBlock(pos, state.setValue(FUEL, fuel - 1), 3);
			level.scheduleTick(pos, this, TICKS_PER_FUEL);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) return;
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.05, 0);
		}
		if (random.nextInt(8) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.6f, 1f, false);
		}
	}
}
