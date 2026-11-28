package ru.survmine.core;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import ru.survmine.SurvMine;
import ru.survmine.block.TurretBlockEntity;

public final class ModBlockEntities {
	public static final BlockEntityType<TurretBlockEntity> TURRET = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, SurvMine.id("turret"),
		FabricBlockEntityTypeBuilder.create(TurretBlockEntity::new, ModBlocks.TURRET_SLOT, ModBlocks.TURRET_MG, ModBlocks.TURRET_FLAME).build());

	public static void init() {
	}
}
