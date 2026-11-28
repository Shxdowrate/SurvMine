package ru.survmine.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.survmine.block.GateBlock;

/** Модульные ворота для поиска пути — как двери: жители их открывают, зомби — нет. */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin {
	@Inject(method = "getPathTypeFromState", at = @At("HEAD"), cancellable = true)
	private static void survmine$gates(BlockGetter level, BlockPos pos, CallbackInfoReturnable<PathType> cir) {
		BlockState s = level.getBlockState(pos);
		if (s.getBlock() instanceof GateBlock) {
			cir.setReturnValue(s.getValue(GateBlock.OPEN) ? PathType.DOOR_OPEN : PathType.DOOR_WOOD_CLOSED);
		}
	}
}
