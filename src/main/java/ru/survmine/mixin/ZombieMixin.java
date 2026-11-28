package ru.survmine.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.survmine.core.SMWorld;
import ru.survmine.entity.SettlerEntity;
import ru.survmine.zombie.ZombieSiegeGoal;

/** Новый ИИ зомби в мирах SurvMine: охота на игроков и жителей, осада поселения. */
@Mixin(Zombie.class)
public abstract class ZombieMixin extends Monster {
	protected ZombieMixin(EntityType<? extends Monster> type, Level level) {
		super(type, level);
	}

	@Inject(method = "addBehaviourGoals", at = @At("TAIL"))
	private void survmine$goals(CallbackInfo ci) {
		if (level() == null || level().isClientSide() || !SMWorld.isActive(level())) return;
		Zombie self = (Zombie)(Object)this;
		this.goalSelector.addGoal(1, new ZombieSiegeGoal(self));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(self, SettlerEntity.class, false));
		this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(self, Player.class, false));
		var fr = getAttribute(Attributes.FOLLOW_RANGE);
		if (fr != null && fr.getBaseValue() < 48) fr.setBaseValue(48);
	}

	@Inject(method = "isSunSensitive", at = @At("HEAD"), cancellable = true)
	private void survmine$sun(CallbackInfoReturnable<Boolean> cir) {
		if (SMWorld.isActive(level())) cir.setReturnValue(false);
	}
}
