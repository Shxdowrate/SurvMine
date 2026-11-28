package ru.survmine.settlement;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import ru.survmine.block.GateBlock;
import ru.survmine.block.GateMaterial;
import ru.survmine.block.ReinforcedDoorBlock;

/** Прочность ворот и дверей против зомби. */
public final class BlockDamage {
	private BlockDamage() {
	}

	public static int maxHp(BlockState s) {
		Block b = s.getBlock();
		if (b instanceof GateBlock g) return g.material.hp;
		if (b instanceof ReinforcedDoorBlock d) return d.hp;
		if (b instanceof DoorBlock) return s.is(Blocks.IRON_DOOR) ? 140 : 40;
		if (b instanceof FenceGateBlock) return 30;
		if (b instanceof TrapDoorBlock) return s.is(Blocks.IRON_TRAPDOOR) ? 100 : 30;
		return 0;
	}

	public static boolean breachable(BlockState s) {
		return maxHp(s) > 0;
	}

	private static BlockPos norm(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) return pos.below();
		return pos;
	}

	public static int damageOf(ServerLevel level, BlockPos pos) {
		return SettlementData.of(level).damage.getOrDefault(norm(level, pos).asLong(), 0);
	}

	/** Нанести урон. Возвращает true, если блок разрушен. */
	public static boolean damage(ServerLevel level, BlockPos pos, int amount) {
		pos = norm(level, pos);
		BlockState s = level.getBlockState(pos);
		int hp = maxHp(s);
		if (hp <= 0) return false;
		Settlement st = SettlementData.of(level);
		int d = st.damage.getOrDefault(pos.asLong(), 0) + amount;
		boolean metal = s.getBlock() instanceof GateBlock g ? g.material != GateMaterial.WOOD : s.is(Blocks.IRON_DOOR) || s.getBlock() instanceof ReinforcedDoorBlock r && r.metal;
		level.playSound(null, pos, metal ? SoundEvents.ZOMBIE_ATTACK_IRON_DOOR : SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.8f, 0.9f + level.getRandom().nextFloat() * 0.2f);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
		if (d >= hp) {
			st.damage.remove(pos.asLong());
			level.destroyBlockProgress(pos.hashCode(), pos, -1);
			level.playSound(null, pos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1f, metal ? 0.6f : 1f);
			level.destroyBlock(pos, false);
			if (s.getBlock() instanceof GateBlock) {
				// проламывается вся «колонна» секций — чтобы образовался проход
				for (int dy = -3; dy <= 3; dy++) {
					if (dy == 0) continue;
					BlockPos q = pos.offset(0, dy, 0);
					if (level.getBlockState(q).getBlock() == s.getBlock()) {
						st.damage.remove(q.asLong());
						level.destroyBlock(q, false);
					}
				}
			}
			if (s.getBlock() instanceof GateBlock && st.founded) {
				st.announce(level, "Зомби пробили ворота у " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + "!", ChatFormatting.RED);
			}
			SettlementData.dirty(level.getServer());
			return true;
		}
		st.damage.put(pos.asLong(), d);
		level.destroyBlockProgress(pos.hashCode(), pos, Math.min(9, d * 10 / hp));
		SettlementData.dirty(level.getServer());
		return false;
	}

	/** Починить. Возвращает, сколько урона снято. */
	public static int repair(ServerLevel level, BlockPos pos, int amount) {
		pos = norm(level, pos);
		Settlement st = SettlementData.of(level);
		int d = st.damage.getOrDefault(pos.asLong(), 0);
		if (d <= 0) return 0;
		int nd = Math.max(0, d - amount);
		if (nd == 0) st.damage.remove(pos.asLong());
		else st.damage.put(pos.asLong(), nd);
		int hp = Math.max(1, maxHp(level.getBlockState(pos)));
		level.destroyBlockProgress(pos.hashCode(), pos, nd == 0 ? -1 : Math.min(9, nd * 10 / hp));
		level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4f, 1.4f);
		SettlementData.dirty(level.getServer());
		return d - nd;
	}
}
