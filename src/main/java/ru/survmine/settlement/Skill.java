package ru.survmine.settlement;

public enum Skill {
	MINING("Шахтёрство"),
	WOODCUTTING("Лесорубство"),
	FARMING("Земледелие"),
	HUNTING("Охота"),
	GATHERING("Собирательство"),
	COOKING("Кулинария"),
	CRAFTING("Ремесло"),
	BUILDING("Строительство"),
	COMBAT("Бой"),
	TRADE("Торговля");

	public final String title;

	Skill(String title) {
		this.title = title;
	}

	public static int levelFromXp(int xp) {
		return Math.min(10, (int)Math.floor(Math.sqrt(xp / 40.0)));
	}

	public static int xpForLevel(int level) {
		return level * level * 40;
	}
}
