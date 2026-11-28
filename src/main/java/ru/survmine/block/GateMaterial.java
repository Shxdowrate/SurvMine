package ru.survmine.block;

/** Материал ворот: прочность против зомби. */
public enum GateMaterial {
	WOOD("wood", "Деревянные", 80, 2.5f),
	IRON("iron", "Железные", 220, 5f),
	STEEL("steel", "Укреплённые", 480, 8f);

	public final String id;
	public final String title;
	public final int hp;
	public final float hardness;

	GateMaterial(String id, String title, int hp, float hardness) {
		this.id = id;
		this.title = title;
		this.hp = hp;
		this.hardness = hardness;
	}
}
