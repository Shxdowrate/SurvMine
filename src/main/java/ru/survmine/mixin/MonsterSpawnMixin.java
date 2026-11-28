package ru.survmine.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.survmine.core.SMWorld;
import ru.survmine.settlement.SettlementData;

/** На территории поселения монстры сами не появляются (только приходят снаружи). */
@Mixin(Monster.class)
public abstract class MonsterSpawnMixin {
	@Inject(method = "checkMonsterSpawnRules", at = @At("HEAD"), cancellable = true)
	private static void survmine$noSpawnInside(EntityType<? extends Mob> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random,
		CallbackInfoReturnable<Boolean> cir) {
		if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) return;
		var sl = level.getLevel();
		if (sl.dimension() != Level.OVERWORLD || !SMWorld.isActive(sl)) return;
		if (SettlementData.of(sl).inTerritory(pos)) cir.setReturnValue(false);
	}
}
