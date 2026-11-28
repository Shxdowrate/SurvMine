package ru.survmine.core;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import ru.survmine.SurvMine;

public final class ModComponents {
	/** Патроны в магазине. */
	public static final DataComponentType<Integer> GUN_AMMO = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SurvMine.id("gun_ammo"),
		DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	public static void init() {
	}
}
