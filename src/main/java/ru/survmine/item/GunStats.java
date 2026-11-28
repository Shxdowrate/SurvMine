package ru.survmine.item;

/** Характеристики огнестрельного оружия. */
public record GunStats(
	String title,
	float damage,
	int fireInterval,
	int magazine,
	int reloadTicks,
	AmmoType ammo,
	int pellets,
	float spread,
	double range,
	boolean automatic,
	ShotSound sound
) {
	public enum AmmoType {
		PISTOL("9×19 мм"),
		RIFLE("7,62 мм"),
		SHELL("12 калибр");

		public final String title;

		AmmoType(String title) {
			this.title = title;
		}
	}

	public enum ShotSound { PISTOL, RIFLE, SHOTGUN, SMG }

	public float dps() {
		return damage * pellets * 20f / fireInterval;
	}
}
