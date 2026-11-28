package ru.survmine.core;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import ru.survmine.SurvMine;
import ru.survmine.entity.SettlerEntity;

public final class ModEntities {
	public static final ResourceKey<EntityType<?>> SETTLER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, SurvMine.id("settler"));
	public static final EntityType<SettlerEntity> SETTLER = Registry.register(BuiltInRegistries.ENTITY_TYPE, SETTLER_KEY,
		EntityType.Builder.of(SettlerEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build(SETTLER_KEY));

	public static final Item SETTLER_EGG;

	static {
		ResourceKey<Item> k = ResourceKey.create(Registries.ITEM, SurvMine.id("settler_spawn_egg"));
		SETTLER_EGG = Registry.register(BuiltInRegistries.ITEM, k, new SpawnEggItem(new Item.Properties().setId(k).spawnEgg(SETTLER)));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(SETTLER, SettlerEntity.createAttributes());
	}
}
