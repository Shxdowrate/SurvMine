package ru.survmine.core;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import ru.survmine.SurvMine;
import ru.survmine.menu.SettlerMenu;
import ru.survmine.menu.TurretMenu;

public final class ModMenus {
	public static final ExtendedMenuType<SettlerMenu, Integer> SETTLER = Registry.register(BuiltInRegistries.MENU, SurvMine.id("settler"),
		new ExtendedMenuType<>(SettlerMenu::new, ByteBufCodecs.VAR_INT));
	public static final ExtendedMenuType<TurretMenu, Integer> TURRET = Registry.register(BuiltInRegistries.MENU, SurvMine.id("turret"),
		new ExtendedMenuType<>(TurretMenu::new, ByteBufCodecs.VAR_INT));

	public static void init() {
	}
}
