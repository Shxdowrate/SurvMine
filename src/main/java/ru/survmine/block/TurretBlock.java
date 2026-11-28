package ru.survmine.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import ru.survmine.core.ModBlockEntities;

/** Турель. Стреляет только по враждебным существам. */
public class TurretBlock extends BaseEntityBlock {
	public enum Kind {
		SLOT("Турель с оружейным слотом", "Вставьте любое огнестрельное оружие и патроны к нему."),
		MG("Пулемётная турель", "Встроенный пулемёт. Питается патронами 7,62 мм."),
		FLAME("Огнемётная турель", "Поджигает зомби в конусе 9 блоков. Топливо: уголь, древесный уголь, огненные стержни.");

		public final String title;
		public final String desc;

		Kind(String title, String desc) {
			this.title = title;
			this.desc = desc;
		}
	}

	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);
	public final Kind kind;

	public TurretBlock(Kind kind, Properties props) {
		super(props);
		this.kind = kind;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new TurretBlock(kind, p));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TurretBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide()) return null;
		return createTickerHelper(type, ModBlockEntities.TURRET, (l, p, s, be) -> be.serverTick());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TurretBlockEntity be) {
			player.openMenu(be);
		}
		return InteractionResult.SUCCESS;
	}
}
