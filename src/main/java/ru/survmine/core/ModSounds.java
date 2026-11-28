package ru.survmine.core;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import ru.survmine.SurvMine;

public final class ModSounds {
	public static final SoundEvent PISTOL_SHOT = reg("gun.pistol");
	public static final SoundEvent RIFLE_SHOT = reg("gun.rifle");
	public static final SoundEvent SHOTGUN_SHOT = reg("gun.shotgun");
	public static final SoundEvent SMG_SHOT = reg("gun.smg");
	public static final SoundEvent RELOAD = reg("gun.reload");
	public static final SoundEvent EMPTY_CLICK = reg("gun.empty");
	public static final SoundEvent FLAME = reg("turret.flame");

	private static SoundEvent reg(String name) {
		var id = SurvMine.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
