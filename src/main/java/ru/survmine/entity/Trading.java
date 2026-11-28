package ru.survmine.entity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import ru.survmine.core.ModItems;

/** Предложения торговцев других поселений. Одни берут медь и золото, другие — только золото. */
public final class Trading {
	private Trading() {
	}

	private static MerchantOffer buy(Item what, int count, Item coin, int price) {
		return new MerchantOffer(new ItemCost(what, count), new ItemStack(coin, price), 8, 1, 0.05f);
	}

	private static MerchantOffer sell(Item coin, int price, Item what, int count) {
		return new MerchantOffer(new ItemCost(coin, price), new ItemStack(what, count), 6, 1, 0.05f);
	}

	public static MerchantOffers createOffers(RandomSource rnd, boolean goldOnly) {
		MerchantOffers o = new MerchantOffers();
		Item c = ModItems.COPPER_COIN, g = ModItems.GOLD_COIN;
		if (!goldOnly) {
			// скупка ресурсов за медь
			Item[][] goods = {{Items.OAK_LOG, null}, {Items.COBBLESTONE, null}, {Items.RAW_IRON, null}, {Items.LEATHER, null}, {Items.WHEAT, null},
				{Items.COOKED_BEEF, null}, {Items.ROTTEN_FLESH, null}, {Items.COAL, null}, {Items.WHITE_WOOL, null}};
			int[][] rates = {{16, 2}, {32, 1}, {6, 3}, {6, 3}, {16, 2}, {6, 3}, {24, 1}, {12, 2}, {8, 2}};
			for (int i = 0; i < goods.length; i++) if (rnd.nextFloat() < 0.7f) o.add(buy(goods[i][0], rates[i][0], c, rates[i][1]));
			// продажа за медь
			o.add(sell(c, 2, ModItems.PISTOL_AMMO, 8));
			o.add(sell(c, 3, ModItems.SHOTGUN_SHELL, 6));
			o.add(sell(c, 3, ModItems.RIFLE_AMMO, 8));
			o.add(sell(c, 2, ModItems.CANNED_FOOD, 2));
			o.add(sell(c, 2, ModItems.BANDAGE, 3));
			if (rnd.nextBoolean()) o.add(sell(c, 18, ModItems.PISTOL, 1));
			if (rnd.nextBoolean()) o.add(sell(c, 7, ModItems.FUR_COAT, 1));
			if (rnd.nextBoolean()) o.add(sell(c, 4, ModItems.GUN_PARTS, 1));
			if (rnd.nextBoolean()) o.add(sell(c, 3, ModItems.REPAIR_KIT, 1));
			o.add(sell(c, 1, Items.WHEAT_SEEDS, 8));
			if (rnd.nextBoolean()) o.add(sell(c, 2, Items.POTATO, 6));
			// размен
			o.add(new MerchantOffer(new ItemCost(c, 16), new ItemStack(g, 1), 16, 1, 0f));
			o.add(new MerchantOffer(new ItemCost(g, 1), new ItemStack(c, 14), 16, 1, 0f));
		} else {
			// «золотые» караваны: платят и продают только за золото, зато товар лучше
			o.add(buy(Items.IRON_INGOT, 16, g, 1));
			o.add(buy(Items.DIAMOND, 1, g, 2));
			o.add(buy(Items.LEATHER, 24, g, 1));
			o.add(buy(Items.OAK_LOG, 64, g, 1));
			o.add(sell(g, 2, ModItems.SHOTGUN, 1));
			o.add(sell(g, 3, ModItems.HUNTING_RIFLE, 1));
			o.add(sell(g, 4, ModItems.SMG, 1));
			o.add(sell(g, 6, ModItems.ASSAULT_RIFLE, 1));
			o.add(sell(g, 1, ModItems.RIFLE_AMMO, 24));
			o.add(sell(g, 1, ModItems.SHOTGUN_SHELL, 16));
			o.add(sell(g, 3, Items.DIAMOND_PICKAXE, 1));
			o.add(sell(g, 1, ModItems.FUR_HOOD, 1));
			o.add(sell(g, 2, ModItems.FUR_COAT, 1));
			o.add(sell(g, 1, ModItems.FUR_PANTS, 1));
			o.add(sell(g, 1, ModItems.FELT_BOOTS, 1));
			o.add(sell(g, 2, Items.GOLDEN_APPLE, 1));
		}
		return o;
	}
}
