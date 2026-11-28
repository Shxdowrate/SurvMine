package ru.survmine.entity;

import java.util.UUID;
import net.minecraft.util.RandomSource;
import ru.survmine.settlement.BuildingType;
import ru.survmine.settlement.Resident;
import ru.survmine.settlement.Skill;

/** Генерация «досье» пришедших людей. */
public final class Dossier {
	private Dossier() {
	}

	public static final int SKINS = 10;
	private static final String[] MALE = {"Алексей", "Борис", "Виктор", "Григорий", "Дмитрий", "Егор", "Иван", "Кирилл", "Леонид", "Максим", "Никита", "Олег",
		"Павел", "Роман", "Семён", "Тимофей", "Фёдор", "Юрий", "Ярослав", "Артём", "Степан", "Михаил", "Аркадий", "Василий"};
	private static final String[] FEMALE = {"Анна", "Варвара", "Галина", "Дарья", "Елена", "Зоя", "Ирина", "Ксения", "Людмила", "Марина", "Надежда", "Ольга",
		"Полина", "Светлана", "Татьяна", "Юлия", "Вера", "Алёна", "Софья", "Нина"};
	private static final String[] SURNAME = {"Волков", "Соколов", "Морозов", "Зайцев", "Кузнецов", "Лебедев", "Медведев", "Орлов", "Белов", "Громов",
		"Сорокин", "Ветров", "Снегирёв", "Корнилов", "Тихонов", "Шубин"};
	private static final String[] STORY = {
		"Пришёл(шла) с севера, где замёрзли последние посёлки.",
		"Бывший(ая) инженер, уцелел(а) в разграбленном городе.",
		"Долго прятался(ась) в подвале, пока не кончились припасы.",
		"Отбился(ась) от каравана беженцев.",
		"Охотник(ца), знает лес как свои пять пальцев.",
		"Работал(а) на шахте до того, как всё началось.",
		"Повар(иха) из придорожной столовой.",
		"Говорит, что видел(а) орду в сотни голов.",
		"Ищет безопасное место, чтобы перезимовать.",
		"Бывший(ая) военный(ая), умеет обращаться с оружием."
	};

	public static Resident generate(RandomSource rnd, UUID id, long day) {
		boolean female = rnd.nextBoolean();
		String first = female ? FEMALE[rnd.nextInt(FEMALE.length)] : MALE[rnd.nextInt(MALE.length)];
		String last = SURNAME[rnd.nextInt(SURNAME.length)] + (female ? "а" : "");
		Resident r = new Resident(id, first + " " + last);
		r.skin = (female ? 5 : 0) + rnd.nextInt(5);
		r.arrivedDay = day;
		int skills = rnd.nextInt(4); // 0..3 навыка
		for (int i = 0; i < skills; i++) {
			Skill s = Skill.values()[rnd.nextInt(Skill.values().length)];
			int lvl = 1 + rnd.nextInt(4);
			r.xp.merge(s, Skill.xpForLevel(lvl), Math::max);
		}
		if (rnd.nextFloat() < 0.35f) r.wage = 1 + rnd.nextInt(3);
		if (rnd.nextFloat() < 0.25f) {
			BuildingType[] opts = {BuildingType.MINE, BuildingType.KITCHEN, BuildingType.FARM, BuildingType.GUARDHOUSE, BuildingType.SAWMILL};
			r.dislikes.add(opts[rnd.nextInt(opts.length)]);
		}
		r.hunger = 40 + rnd.nextInt(40);
		r.energy = 50 + rnd.nextInt(40);
		r.story = STORY[rnd.nextInt(STORY.length)];
		r.status = "Ждёт решения";
		return r;
	}
}
