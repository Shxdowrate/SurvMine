package ru.survmine.block;

/** Принцип открытия модульных ворот. */
public enum GateType {
	SINGLE("single", "Одностворчатые ворота", "Одна створка распахивается вбок целиком."),
	DOUBLE("double", "Двустворчатые ворота", "Две створки распахиваются в разные стороны от центра."),
	GARAGE("garage", "Секционные ворота", "Секции поднимаются вверх и сворачиваются под верхним рядом."),
	SLIDING("sliding", "Откатные ворота", "Полотно уезжает в сторону, проход полностью свободен."),
	PORTCULLIS("portcullis", "Подъёмная решётка", "Решётка поднимается вверх. Через закрытую видно и можно стрелять.");

	public final String id;
	public final String title;
	public final String desc;

	GateType(String id, String title, String desc) {
		this.id = id;
		this.title = title;
		this.desc = desc;
	}

	public boolean hinged() {
		return this == SINGLE || this == DOUBLE;
	}

	public boolean lifting() {
		return this == GARAGE || this == PORTCULLIS;
	}
}
