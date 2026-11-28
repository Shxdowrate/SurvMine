package ru.survmine.core;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import ru.survmine.SurvMine;
import ru.survmine.item.*;

public final class ModItems {
	public static final List<Item> ALL = new ArrayList<>();

	public static final ResourceKey<EquipmentAsset> FUR_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, SurvMine.id("fur"));
	public static final ArmorMaterial FUR = new ArmorMaterial(10,
		Map.of(ArmorType.HELMET, 1, ArmorType.CHESTPLATE, 3, ArmorType.LEGGINGS, 2, ArmorType.BOOTS, 1),
		12, SoundEvents.ARMOR_EQUIP_LEATHER, 0f, 0f, ItemTags.WOOL, FUR_ASSET);

	// --- валюта ---
	public static final Item COPPER_COIN = reg("copper_coin", Item::new, new Item.Properties().stacksTo(99));
	public static final Item GOLD_COIN = reg("gold_coin", Item::new, new Item.Properties().stacksTo(99).rarity(Rarity.UNCOMMON));

	// --- боеприпасы ---
	public static final Item PISTOL_AMMO = reg("pistol_ammo", Item::new, new Item.Properties());
	public static final Item RIFLE_AMMO = reg("rifle_ammo", Item::new, new Item.Properties());
	public static final Item SHOTGUN_SHELL = reg("shotgun_shell", Item::new, new Item.Properties());
	public static final Item GUN_PARTS = reg("gun_parts", Item::new, new Item.Properties());

	// --- оружие ---
	public static final GunItem PISTOL = gun("pistol", new GunStats("Пистолет", 6, 6, 12, 30, GunStats.AmmoType.PISTOL, 1, 1.2f, 48, false, GunStats.ShotSound.PISTOL));
	public static final GunItem REVOLVER = gun("revolver", new GunStats("Револьвер", 11, 12, 6, 45, GunStats.AmmoType.PISTOL, 1, 0.8f, 56, false, GunStats.ShotSound.RIFLE));
	public static final GunItem SMG = gun("smg", new GunStats("Пистолет-пулемёт", 4, 2, 30, 40, GunStats.AmmoType.PISTOL, 1, 3.5f, 40, true, GunStats.ShotSound.SMG));
	public static final GunItem SHOTGUN = gun("shotgun", new GunStats("Дробовик", 3.5f, 18, 6, 60, GunStats.AmmoType.SHELL, 8, 8f, 24, false, GunStats.ShotSound.SHOTGUN));
	public static final GunItem HUNTING_RIFLE = gun("hunting_rifle", new GunStats("Охотничья винтовка", 17, 24, 5, 50, GunStats.AmmoType.RIFLE, 1, 0.25f, 96, false, GunStats.ShotSound.RIFLE));
	public static final GunItem ASSAULT_RIFLE = gun("assault_rifle", new GunStats("Автомат", 7, 3, 30, 45, GunStats.AmmoType.RIFLE, 1, 2.2f, 64, true, GunStats.ShotSound.RIFLE));

	public static final Item MACHETE = reg("machete", Item::new, new Item.Properties().sword(ToolMaterial.IRON, 3.5f, -2.2f));
	public static final Item NAIL_BAT = reg("nail_bat", Item::new, new Item.Properties().sword(ToolMaterial.WOOD, 5f, -2.8f).durability(220));
	public static final Item FIRE_AXE = reg("fire_axe", Item::new, new Item.Properties().axe(ToolMaterial.IRON, 7f, -3.0f));

	// --- тёплая одежда ---
	public static final Item FUR_HOOD = reg("fur_hood", Item::new, new Item.Properties().humanoidArmor(FUR, ArmorType.HELMET));
	public static final Item FUR_COAT = reg("fur_coat", Item::new, new Item.Properties().humanoidArmor(FUR, ArmorType.CHESTPLATE));
	public static final Item FUR_PANTS = reg("fur_pants", Item::new, new Item.Properties().humanoidArmor(FUR, ArmorType.LEGGINGS));
	public static final Item FELT_BOOTS = reg("felt_boots", Item::new, new Item.Properties().humanoidArmor(FUR, ArmorType.BOOTS));

	// --- еда и медицина ---
	public static final Item CANNED_FOOD = reg("canned_food", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).build()));
	public static final Item RATION = reg("ration", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6f).build()));
	public static final Item HOT_TEA = reg("hot_tea", HotTeaItem::new, new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3f).alwaysEdible().build()));
	public static final Item BANDAGE = reg("bandage", BandageItem::new, new Item.Properties().stacksTo(16));
	public static final Item REPAIR_KIT = reg("repair_kit", RepairKitItem::new, new Item.Properties().stacksTo(16));

	// --- инструменты управления ---
	public static final Item BLUEPRINT_TOOL = reg("blueprint_tool", BlueprintToolItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item SETTLEMENT_LEDGER = reg("settlement_ledger", LedgerItem::new, new Item.Properties().stacksTo(1));

	// --- модели голов турелей (не показываются во вкладке) ---
	public static final Item TURRET_HEAD_SLOT = regHidden("turret_head_slot");
	public static final Item TURRET_HEAD_MG = regHidden("turret_head_mg");
	public static final Item TURRET_HEAD_FLAME = regHidden("turret_head_flame");

	private static GunItem gun(String name, GunStats stats) {
		return reg(name, p -> new GunItem(stats, p), new Item.Properties());
	}

	private static Item regHidden(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, SurvMine.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
	}

	private static <T extends Item> T reg(String name, Function<Item.Properties, T> f, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, SurvMine.id(name));
		T item = f.apply(props.setId(key));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ALL.add(item);
		return item;
	}

	/** Сколько «тепла» даёт надетая вещь (0..1). */
	public static float warmth(net.minecraft.world.item.ItemStack s) {
		if (s.isEmpty()) return 0;
		var it = s.getItem();
		if (it == FUR_HOOD || it == FUR_COAT || it == FUR_PANTS || it == FELT_BOOTS) return 1f;
		if (it == net.minecraft.world.item.Items.LEATHER_HELMET || it == net.minecraft.world.item.Items.LEATHER_CHESTPLATE
			|| it == net.minecraft.world.item.Items.LEATHER_LEGGINGS || it == net.minecraft.world.item.Items.LEATHER_BOOTS) return 0.5f;
		return 0.1f;
	}

	public static void init() {
	}
}
