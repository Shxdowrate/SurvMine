package ru.survmine.item;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import ru.survmine.entity.SettlerEntity;

/** Бинт: лечит себя (ПКМ) или жителя (ПКМ по жителю). */
public class BandageItem extends Item {
	public BandageItem(Properties props) {
		super(props);
	}

	private static boolean heal(LivingEntity e) {
		if (e.getHealth() >= e.getMaxHealth()) return false;
		e.heal(6f);
		e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
		e.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, 1.4f);
		return true;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack s = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(s)) return InteractionResult.FAIL;
		if (!level.isClientSide()) {
			if (heal(player)) {
				if (!player.getAbilities().instabuild) s.shrink(1);
				player.getCooldowns().addCooldown(s, 40);
			} else {
				player.sendOverlayMessage(Component.literal("Вы и так здоровы"));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof SettlerEntity)) return InteractionResult.PASS;
		if (!player.level().isClientSide() && heal(target)) {
			if (!player.getAbilities().instabuild) stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
