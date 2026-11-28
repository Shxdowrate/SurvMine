package ru.survmine.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Колючая проволока: замедляет всех, ранит зомби. */
public class BarbedWireBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 10, 16);

	public BarbedWireBlock(Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return simpleCodec(BarbedWireBlock::new);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		entity.makeStuckInBlock(state, new Vec3(0.35, 0.6, 0.35));
		if (level instanceof ServerLevel sl && entity instanceof LivingEntity le && entity instanceof Enemy && le.tickCount % 15 == 0) {
			le.hurtServer(sl, sl.damageSources().cactus(), 1.5f);
		}
	}
}
