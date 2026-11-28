package ru.survmine.zombie;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;
import ru.survmine.core.SMWorld;
import ru.survmine.settlement.BlockDamage;
import ru.survmine.settlement.Settlement;
import ru.survmine.settlement.SettlementData;

/**
 * Осада: зомби целенаправленно идут к игроку, жителям и поселению.
 * Если путь перекрыт — ищут ворота или дверь и ломают их. Стены неуязвимы — ворота единственная слабая точка.
 */
public class ZombieSiegeGoal extends Goal {
	private final Zombie z;
	@Nullable
	private BlockPos goal;
	@Nullable
	private BlockPos breach;
	private int repath;
	private int hit;
	private int idle;

	public ZombieSiegeGoal(Zombie z) {
		this.z = z;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private ServerLevel level() {
		return (ServerLevel)z.level();
	}

	@Nullable
	private BlockPos pickGoal() {
		LivingEntity t = z.getTarget();
		if (t != null && t.isAlive()) return t.blockPosition();
		ServerLevel l = level();
		// ближайший житель — главная добыча после игрока
		LivingEntity bestS = null;
		double bs = 64 * 64;
		for (var se : l.getEntitiesOfClass(ru.survmine.entity.SettlerEntity.class, z.getBoundingBox().inflate(64, 16, 64), x -> x.isAlive())) {
			double d = se.distanceToSqr(z);
			if (d < bs) {
				bs = d;
				bestS = se;
			}
		}
		Player best = null;
		double bd = 96 * 96;
		for (Player p : l.players()) {
			if (p.isCreative() || p.isSpectator()) continue;
			double d = p.distanceToSqr(z);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		if (best != null && (bestS == null || best.distanceToSqr(z) < bs)) {
			z.setTarget(best);
			return best.blockPosition();
		}
		if (bestS != null) {
			z.setTarget(bestS);
			return bestS.blockPosition();
		}
		if (l.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
			Settlement s = SettlementData.of(l);
			if (s.founded && s.center.distSqr(z.blockPosition()) < 160 * 160) return s.center;
		}
		return null;
	}

	private boolean reachable(BlockPos p) {
		Path path = z.getNavigation().createPath(p, 1);
		return path != null && path.canReach();
	}

	@Override
	public boolean canUse() {
		if (!SMWorld.isActive(z.level()) || z.tickCount % 20 != 0) return false;
		goal = pickGoal();
		if (goal == null) return false;
		LivingEntity t = z.getTarget();
		// если цель рядом и достижима — пусть работает обычная атака
		if (t != null && t.distanceToSqr(z) < 4 * 4 && reachable(t.blockPosition())) return false;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		if (goal == null) return false;
		LivingEntity t = z.getTarget();
		if (t != null && t.distanceToSqr(z) < 2.5 * 2.5) return false;
		return idle < 200;
	}

	@Override
	public void start() {
		repath = 0;
		breach = null;
		idle = 0;
	}

	@Override
	public void stop() {
		breach = null;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		if (goal == null) return;
		if (breach != null) {
			if (!BlockDamage.breachable(z.level().getBlockState(breach))) {
				breach = null;
				repath = 0;
				return;
			}
			double d = z.distanceToSqr(breach.getX() + 0.5, breach.getY() + 0.5, breach.getZ() + 0.5);
			if (d > 2.6 * 2.6) {
				if (z.getNavigation().isDone() || z.tickCount % 40 == 0) z.getNavigation().moveTo(breach.getX() + 0.5, breach.getY(), breach.getZ() + 0.5, 1.0);
				if (++idle > 400) breach = null;
				return;
			}
			z.getNavigation().stop();
			z.getLookControl().setLookAt(breach.getX() + 0.5, breach.getY() + 0.5, breach.getZ() + 0.5);
			if (++hit >= 20) {
				hit = 0;
				z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				int dmg = z.level().getDifficulty() == Difficulty.HARD ? 2 : 1;
				if (BlockDamage.damage(level(), breach, dmg)) {
					breach = null;
					repath = 0;
				}
			}
			return;
		}
		if (--repath > 0) return;
		repath = 30;
		goal = pickGoal();
		if (goal == null) return;
		Path path = z.getNavigation().createPath(goal, 1);
		if (path != null && path.canReach()) {
			z.getNavigation().moveTo(path, 1.0);
			idle = 0;
			return;
		}
		// путь перекрыт: ищем пролом (дверь/ворота), до которого можно дойти
		java.util.List<BlockPos> cands = new java.util.ArrayList<>();
		BlockPos b0 = findBreach(z.blockPosition(), 3);
		if (b0 != null) cands.add(b0);
		if (path != null && path.getEndNode() != null) {
			BlockPos b1 = findBreach(path.getEndNode().asBlockPos(), 3);
			if (b1 != null) cands.add(b1);
		}
		BlockPos b2 = findBreach(goal, 10);
		if (b2 != null) cands.add(b2);
		BlockPos g = nearestGate();
		if (g != null) cands.add(g);
		for (BlockPos c : cands) {
			if (c.distSqr(z.blockPosition()) < 3 * 3 || canApproach(c)) {
				breach = c;
				idle = 0;
				return;
			}
		}
		if (path != null) {
			z.getNavigation().moveTo(path, 1.0);
		} else {
			// цель слишком далеко для поиска пути — идём в её сторону отрезками
			net.minecraft.world.phys.Vec3 dir = net.minecraft.world.phys.Vec3.atCenterOf(goal).subtract(z.position());
			if (dir.lengthSqr() > 1) {
				net.minecraft.world.phys.Vec3 step = z.position().add(dir.normalize().scale(Math.min(20, dir.length())));
				BlockPos sp = z.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(step));
				z.getNavigation().moveTo(sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, 1.0);
				return;
			}
		}
		idle += 30;
	}

	/** Можно ли подойти вплотную к блоку (с любой стороны). */
	private boolean canApproach(BlockPos p) {
		Path path = z.getNavigation().createPath(p, 2);
		if (path == null || path.getEndNode() == null) return false;
		return path.getEndNode().asBlockPos().distSqr(p) <= 2 * 2 + 1;
	}

	@Nullable
	private BlockPos findBreach(BlockPos around, int r) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(around.offset(-r, -1, -r), around.offset(r, 2, r))) {
			if (BlockDamage.breachable(z.level().getBlockState(p))) {
				// пролом должен быть «по пути» к цели
				double d = p.distSqr(goal) + p.distSqr(z.blockPosition()) * 0.5;
				if (d < bd) {
					bd = d;
					best = p.immutable();
				}
			}
		}
		return best;
	}

	@Nullable
	private BlockPos nearestGate() {
		ServerLevel l = level();
		if (l.dimension() != net.minecraft.world.level.Level.OVERWORLD) return null;
		Settlement s = SettlementData.of(l);
		BlockPos best = null;
		double bd = 48 * 48;
		for (long g : s.gates) {
			BlockPos p = BlockPos.of(g);
			double d = p.distSqr(z.blockPosition());
			if (d < bd && BlockDamage.breachable(l.getBlockState(p))) {
				bd = d;
				best = p;
			}
		}
		return best;
	}
}
