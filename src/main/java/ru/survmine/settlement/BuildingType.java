package ru.survmine.settlement;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** Типы зданий. Любой тип можно назначить любому зданию, но эффективность зависит от обстановки. */
public enum BuildingType {
	TAVERN("Таверна", "Сердце поселения. Здесь принимают новых жителей и открывается полная панель управления.", Skill.TRADE, 1,
		List.of(Req.roof(0.2f), Req.blocks("Бочки или сундуки", BuildingType::isStorage, 2, 0.2f), Req.blocks("Печь, костёр или камин", BuildingType::isHeat, 1, 0.2f),
			Req.blocks("Верстак или стол", s -> s.is(Blocks.CRAFTING_TABLE) || s.getBlock() instanceof StairBlock || s.getBlock() instanceof SlabBlock, 1, 0.2f),
			Req.light(2, 0.2f))),
	DWELLING("Жилой дом", "Кровати внутри — места для сна жителей. Без кровати житель долго не протянет.", null, 0,
		List.of(Req.roof(0.3f), Req.blocks("Кровати", s -> s.getBlock() instanceof BedBlock, 1, 0.5f), Req.light(1, 0.2f))),
	KITCHEN("Кухня", "Повар готовит сырую еду со склада и печёт хлеб из пшеницы.", Skill.COOKING, 2,
		List.of(Req.roof(0.2f), Req.blocks("Коптильня, печь или костёр", s -> s.is(Blocks.SMOKER) || s.is(Blocks.FURNACE) || s.getBlock() instanceof CampfireBlock, 1, 0.4f),
			Req.blocks("Котёл или бочка", s -> s.getBlock() instanceof AbstractCauldronBlock || s.is(Blocks.BARREL), 1, 0.2f),
			Req.blocks("Верстак", s -> s.is(Blocks.CRAFTING_TABLE), 1, 0.2f))),
	RESIDENCE("Резиденция", "Управляющие ведут дела и зарабатывают монеты для поселения.", Skill.TRADE, 3,
		List.of(Req.roof(0.2f), Req.blocks("Кафедра", s -> s.is(Blocks.LECTERN), 1, 0.3f), Req.blocks("Книжные полки", s -> s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF), 3, 0.3f),
			Req.light(2, 0.2f))),
	MINE("Шахта", "Шахтёры добывают камень, уголь и руду. Лучше всего — под землёй.", Skill.MINING, 4,
		List.of(Req.underground(0.4f), Req.blocks("Рельсы или лестницы", s -> s.getBlock() instanceof BaseRailBlock || s.is(Blocks.LADDER), 1, 0.2f), Req.light(2, 0.2f),
			Req.blocks("Сундук", BuildingType::isStorage, 1, 0.2f))),
	WAREHOUSE("Склад", "Сундуки и бочки склада — общее хранилище. Кладовщик собирает разбросанные вещи.", null, 1,
		List.of(Req.roof(0.3f), Req.blocks("Сундуки или бочки", BuildingType::isStorage, 2, 0.7f))),
	WORKSHOP("Производственный цех", "Здесь крафтят двери, сундуки, кровати и всё, что нужно стройке.", Skill.CRAFTING, 2,
		List.of(Req.roof(0.2f), Req.blocks("Верстак", s -> s.is(Blocks.CRAFTING_TABLE), 1, 0.4f),
			Req.blocks("Наковальня, камнерез или станки", s -> s.getBlock() instanceof AnvilBlock || s.is(Blocks.STONECUTTER) || s.is(Blocks.SMITHING_TABLE) || s.is(Blocks.LOOM), 1, 0.2f),
			Req.blocks("Печь", s -> s.is(Blocks.FURNACE) || s.is(Blocks.BLAST_FURNACE), 1, 0.2f))),
	SAWMILL("Лесопилка", "Перерабатывает брёвна со склада в доски и палки.", Skill.WOODCUTTING, 2,
		List.of(Req.roof(0.2f), Req.blocks("Камнерез или верстак", s -> s.is(Blocks.STONECUTTER) || s.is(Blocks.CRAFTING_TABLE), 1, 0.5f),
			Req.blocks("Сундук", BuildingType::isStorage, 1, 0.3f))),
	FARM("Ферма", "Фермеры собирают созревший урожай и сажают заново.", Skill.FARMING, 3,
		List.of(Req.blocks("Грядки", s -> s.getBlock() instanceof FarmlandBlock, 8, 0.6f), Req.blocks("Вода", s -> s.is(Blocks.WATER), 1, 0.2f),
			Req.blocks("Компостер", s -> s.is(Blocks.COMPOSTER), 1, 0.2f))),
	VESTIBULE("Тамбур", "Пришедшие люди ждут здесь решения. Охранник защищает их от зомби.", Skill.COMBAT, 1,
		List.of(Req.roof(0.4f), Req.blocks("Кровать или лавка", s -> s.getBlock() instanceof BedBlock || s.getBlock() instanceof StairBlock, 1, 0.3f), Req.light(1, 0.3f))),
	GUARDHOUSE("Караульная", "Стражники патрулируют поселение и защищают ворота.", Skill.COMBAT, 4,
		List.of(Req.roof(0.3f), Req.blocks("Кровать", s -> s.getBlock() instanceof BedBlock, 1, 0.2f), Req.blocks("Сундук", BuildingType::isStorage, 1, 0.2f), Req.light(2, 0.3f)));

	public final String title;
	public final String description;
	/** Навык, который прокачивается при работе здесь (null — не рабочее место). */
	public final Skill skill;
	/** Базовое число рабочих мест. */
	public final int baseWorkers;
	public final List<Req> requirements;

	BuildingType(String title, String description, Skill skill, int baseWorkers, List<Req> requirements) {
		this.title = title;
		this.description = description;
		this.skill = skill;
		this.baseWorkers = baseWorkers;
		this.requirements = requirements;
	}

	public boolean isWorkplace() {
		return baseWorkers > 0;
	}

	public static boolean isStorage(BlockState s) {
		return s.getBlock() instanceof ChestBlock || s.is(Blocks.BARREL) || s.getBlock() instanceof ShulkerBoxBlock;
	}

	public static boolean isHeat(BlockState s) {
		return s.getBlock() instanceof CampfireBlock || s.is(Blocks.FURNACE) || s.is(Blocks.SMOKER) || s.is(Blocks.BLAST_FURNACE) || s.is(BlockTags.FIRE)
			|| s.getBlock() instanceof ru.survmine.block.HeaterBlock;
	}

	public static BuildingType byName(String n) {
		try {
			return valueOf(n);
		} catch (Exception e) {
			return DWELLING;
		}
	}

	/** Требование к зданию. */
	public record Req(String label, Kind kind, Predicate<BlockState> predicate, int min, float weight) {
		public enum Kind { BLOCKS, ROOF, UNDERGROUND, LIGHT }

		static Req blocks(String label, Predicate<BlockState> p, int min, float weight) {
			return new Req(label + " (" + min + "+)", Kind.BLOCKS, p, min, weight);
		}

		static Req roof(float weight) {
			return new Req("Крыша над головой", Kind.ROOF, s -> false, 1, weight);
		}

		static Req underground(float weight) {
			return new Req("Под землёй (нет неба)", Kind.UNDERGROUND, s -> false, 1, weight);
		}

		static Req light(int min, float weight) {
			return new Req("Освещение (" + min + "+ источника)", Kind.LIGHT, s -> s.getLightEmission() > 7, min, weight);
		}
	}
}
