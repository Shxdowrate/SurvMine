package ru.survmine.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import ru.survmine.core.ModAttachments;

/** Горячий чай: согревает (снижает холод на 35). */
public class HotTeaItem extends Item {
	public HotTeaItem(Properties props) {
		super(props);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (!level.isClientSide() && entity instanceof Player p) {
			float c = p.getAttachedOrElse(ModAttachments.COLD, 0f);
			p.setAttached(ModAttachments.COLD, Math.max(0, c - 35));
		}
		return super.finishUsingItem(stack, level, entity);
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.DRINK;
	}
}
