package ru.survmine.task;

import java.util.function.Predicate;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import ru.survmine.settlement.Skill;

/** Виды ресурсов для задачи «Добыть». */
public enum Resource {
	WOOD("Древесина", Skill.WOODCUTTING, s -> s.is(BlockTags.LOGS), st -> st.is(net.minecraft.tags.ItemTags.LOGS)),
	STONE("Камень", Skill.MINING, s -> s.is(Blocks.STONE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.ANDESITE) || s.is(Blocks.DIORITE) || s.is(Blocks.GRANITE) || s.is(Blocks.DEEPSLATE) || s.is(Blocks.TUFF),
		st -> st.is(Items.COBBLESTONE) || st.is(Items.ANDESITE) || st.is(Items.DIORITE) || st.is(Items.GRANITE) || st.is(Items.COBBLED_DEEPSLATE) || st.is(Items.TUFF)),
	ORE("Руда", Skill.MINING, s -> s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES) || s.is(BlockTags.GOLD_ORES) || s.is(BlockTags.REDSTONE_ORES) || s.is(BlockTags.LAPIS_ORES),
		st -> st.is(Items.COAL) || st.is(Items.RAW_IRON) || st.is(Items.RAW_COPPER) || st.is(Items.RAW_GOLD) || st.is(Items.REDSTONE) || st.is(Items.LAPIS_LAZULI)),
	SAND("Песок", Skill.GATHERING, s -> s.is(BlockTags.SAND), st -> st.is(Items.SAND) || st.is(Items.RED_SAND)),
	DIRT("Земля", Skill.GATHERING, s -> s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.COARSE_DIRT), st -> st.is(Items.DIRT)),
	GRAVEL("Гравий", Skill.GATHERING, s -> s.is(Blocks.GRAVEL), st -> st.is(Items.GRAVEL) || st.is(Items.FLINT)),
	CLAY("Глина", Skill.GATHERING, s -> s.is(Blocks.CLAY), st -> st.is(Items.CLAY_BALL)),
	PLANTS("Растения и ягоды", Skill.GATHERING,
		s -> s.getBlock() instanceof SweetBerryBushBlock && s.getValue(SweetBerryBushBlock.AGE) >= 2 || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON) || s.is(Blocks.SUGAR_CANE) || s.is(BlockTags.FLOWERS) && !s.is(BlockTags.LEAVES),
		st -> st.is(Items.SWEET_BERRIES) || st.is(Items.PUMPKIN) || st.is(Items.MELON_SLICE) || st.is(Items.SUGAR_CANE) || st.is(net.minecraft.tags.ItemTags.FLOWERS)),
	MEAT("Мясо (охота)", Skill.HUNTING, null,
		st -> st.is(Items.BEEF) || st.is(Items.PORKCHOP) || st.is(Items.MUTTON) || st.is(Items.CHICKEN) || st.is(Items.RABBIT));

	public final String title;
	public final Skill skill;
	/** Какие блоки ломать (null — охота на животных). */
	public final Predicate<BlockState> blocks;
	/** Какие предметы считаются «основной» добычей. */
	public final Predicate<ItemStack> counts;

	Resource(String title, Skill skill, Predicate<BlockState> blocks, Predicate<ItemStack> counts) {
		this.title = title;
		this.skill = skill;
		this.blocks = blocks;
		this.counts = counts;
	}

	public boolean isHunt() {
		return blocks == null;
	}

	public static boolean isPrey(LivingEntity e) {
		EntityType<?> t = e.getType();
		return e instanceof Animal && (t == EntityType.COW || t == EntityType.PIG || t == EntityType.SHEEP || t == EntityType.CHICKEN || t == EntityType.RABBIT);
	}

	public static Resource byName(String n) {
		try {
			return valueOf(n);
		} catch (Exception e) {
			return WOOD;
		}
	}
}
