package ru.survmine.mixin;

import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.survmine.core.SMWorld;
import ru.survmine.world.LootCaches;
import ru.survmine.world.SurvMineFlatGenerator;

/** Точки лута в мирах SurvMine. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
	@Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
	private void survmine$loot(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
		ChunkGenerator self = (ChunkGenerator)(Object)this;
		if (self instanceof SurvMineFlatGenerator) return; // плоский мир делает это сам
		if (SMWorld.isSurvMineGenerator(self)) LootCaches.decorate(level, chunk, self instanceof FlatLevelSource);
	}
}
