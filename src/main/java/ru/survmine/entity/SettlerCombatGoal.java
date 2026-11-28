package ru.survmine.entity;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import ru.survmine.item.GunItem;
import ru.survmine.settlement.Resident;
import ru.survmine.settlement.Skill;

/** Бой: вооружённые жители атакуют зомби, безоружные и кандидаты — убегают. */
public class SettlerCombatGoal extends Goal {
	private final SettlerEntity e;
	@Nullable
	private LivingEntity target;
	private boolean flee;
	private int cooldown;
	private int recheck;

	public SettlerCombatGoal(SettlerEntity e) {
		this.e = e;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Nullable
	private LivingEntity findThreat(double range) {
		AABB box = e.getBoundingBox().inflate(range, 6, range);
		List<LivingEntity> list = e.level().getEntitiesOfClass(LivingEntity.class, box, x -> x instanceof Enemy && x.isAlive() && !(x instanceof Creeper c && c.isIgnited() && false));
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		for (LivingEntity x : list) {
			double d = x.distanceToSqr(e);
			if (d < bd && e.getSensing().hasLineOfSight(x)) {
				bd = d;
				best = x;
			}
		}
		return best;
	}

	private boolean fighter() {
		return e.role() == SettlerEntity.Role.RESIDENT && e.isArmed();
	}

	@Override
	public boolean canUse() {
		if (e.level().isClientSide() || e.isSleeping() && e.getLastHurtByMob() == null) return false;
		if (e.role() == SettlerEntity.Role.LEAVING || e.role() == SettlerEntity.Role.WANDERER) return false;
		if (--recheck > 0) return false;
		recheck = 10;
		boolean gun = e.getMainHandItem().getItem() instanceof GunItem;
		LivingEntity t = findThreat(fighter() ? (gun ? 22 : 14) : 9);
		if (t == null && e.getLastHurtByMob() instanceof Enemy && e.getLastHurtByMob().isAlive()) t = e.getLastHurtByMob();
		if (t == null) return false;
		target = t;
		flee = !fighter();
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return target != null && target.isAlive() && target.distanceToSqr(e) < 28 * 28 && !(flee && target.distanceToSqr(e) > 16 * 16);
	}

	@Override
	public void start() {
		e.combatActive = true;
		if (e.isSleeping()) e.stopSleeping();
	}

	@Override
	public void stop() {
		e.combatActive = false;
		target = null;
		e.getNavigation().stop();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		if (target == null) return;
		if (cooldown > 0) cooldown--;
		double d = e.distanceTo(target);
		if (flee) {
			if (e.getNavigation().isDone() || e.tickCount % 20 == 0) {
				Vec3 p = DefaultRandomPos.getPosAway(e, 12, 4, target.position());
				if (p != null) e.getNavigation().moveTo(p.x, p.y, p.z, 1.35);
			}
			return;
		}
		e.getLookControl().setLookAt(target, 30, 30);
		ItemStack hand = e.getMainHandItem();
		Resident r = e.record();
		if (hand.getItem() instanceof GunItem g) {
			if (GunItem.ammo(hand) <= 0) {
				if (cooldown <= 0) {
					if (g.reloadFrom(hand, e.inventory)) {
						cooldown = g.stats.reloadTicks();
						e.playSound(ru.survmine.core.ModSounds.RELOAD, 0.8f, 1f);
					} else {
						flee = true; // патроны кончились
					}
				}
				return;
			}
			boolean los = e.getSensing().hasLineOfSight(target);
			if (d > g.stats.range() * 0.6 || !los) e.getNavigation().moveTo(target, 1.0);
			else if (d < 4) {
				Vec3 p = DefaultRandomPos.getPosAway(e, 6, 2, target.position());
				if (p != null) e.getNavigation().moveTo(p.x, p.y, p.z, 1.2);
			} else e.getNavigation().stop();
			if (los && cooldown <= 0) {
				float skill = r == null ? 1f : r.skillMul(Skill.COMBAT);
				Vec3 aim = target.getBoundingBox().getCenter().add(0, target.getBbHeight() * 0.2, 0);
				Vec3 dir = aim.subtract(e.getEyePosition()).normalize();
				double jitter = 0.06 / skill;
				dir = dir.add((e.getRandom().nextDouble() - 0.5) * jitter, (e.getRandom().nextDouble() - 0.5) * jitter, (e.getRandom().nextDouble() - 0.5) * jitter).normalize();
				g.fireFrom(hand, e.serverLevel(), e, e.getEyePosition(), dir);
				cooldown = Math.max(g.stats.fireInterval(), (int)(g.stats.fireInterval() * 2.2f / skill));
				if (r != null && e.getRandom().nextInt(4) == 0) r.addXp(Skill.COMBAT, 1);
			}
		} else {
			e.getNavigation().moveTo(target, 1.2);
			if (d < 2.3 && cooldown <= 0) {
				e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				e.doHurtTarget(e.serverLevel(), target);
				cooldown = 18;
				if (r != null && e.getRandom().nextInt(3) == 0) r.addXp(Skill.COMBAT, 1);
			}
		}
	}
}
