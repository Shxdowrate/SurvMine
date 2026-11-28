package ru.survmine.task;

/** Типы задач жителей. */
public enum TaskType {
	WORK("Работать в здании"),
	GATHER("Добыть ресурс"),
	DELIVER("Принести предметы"),
	BUILD("Построить по чертежу"),
	CRAFT("Скрафтить в цехе"),
	GUARD("Охранять точку"),
	FOLLOW("Следовать (конвой)"),
	LOOT("Собрать лут вокруг"),
	MOVE("Идти к точке"),
	REPAIR("Чинить ворота и двери"),
	DEPOSIT("Сдать вещи на склад"),
	REST("Отдыхать дома");

	public final String title;

	TaskType(String title) {
		this.title = title;
	}

	public static TaskType byName(String n) {
		try {
			return valueOf(n);
		} catch (Exception e) {
			return REST;
		}
	}
}
