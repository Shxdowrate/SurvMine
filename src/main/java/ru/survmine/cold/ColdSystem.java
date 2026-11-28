package ru.survmine.cold;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import ru.survmine.block.HeaterBlock;
import ru.survmine.block.TentBlock;
import ru.survmine.core.ModAttachments;
import ru.survmine.core.ModItems;
import ru.survmine.core.SMWorld;
import ru.survmine.settlement.Settlement;
import ru.survmine.settlement.SettlementData;

/** Холод: шкала 0..100. На территории поселения не действует; вне её — растёт. */
public final class ColdSystem {
	private ColdSystem() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!SMWorld.isActive(server)) return;
			boolean second = server.getTickCount() % 20 == 0;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (p.isCreative() || p.isSpectator()) {
					if (second && p.getAttachedOrElse(ModAttachments.COLD, 0f) > 0) p.setAttached(ModAttachments.COLD, 0f);
					continue;
				}
				float cold = p.getAttachedOrElse(ModAttachments.COLD, 0f);
				if (second) {
					ServerLevel level = (ServerLevel)p.level();
					boolean inside = false;
					if (level.dimension() == Level.OVERWORLD) {
						Settlement s = SettlementData.of(level);
						inside = s.inTerritory(p.blockPosition());
					}
					float warm = 0;
					for (EquipmentSlot sl : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) warm += ModItems.warmth(p.getItemBySlot(sl));
					float d = coldDelta(level, p.blockPosition(), inside, warm);
					if (p.isInWater()) d += 1.5f * Math.max(0.3f, 1 - warm * 0.15f);
					float nc = Math.max(0, Math.min(100, cold + d));
					if (nc != cold) p.setAttached(ModAttachments.COLD, nc);
					if (nc >= 100) {
						p.hurtServer(level, level.damageSources().freeze(), 1.0f);
						p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, true, false));
						if (server.getTickCount() % 200 == 0) p.sendOverlayMessage(Component.literal("§bВы замерзаете! Найдите тепло: костёр, палатку, буржуйку или вернитесь в поселение."));
					} else if (nc >= 75) {
						p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false));
					}
					cold = nc;
				}
				// визуальный иней (ниже порога ванильного урона)
				int frozen = (int)(cold / 100f * 130);
				if (cold > 30 && p.getTicksFrozen() < frozen) p.setTicksFrozen(Math.min(139, frozen));
			}
		});
	}

	/** Изменение холода за секунду. */
	public static float coldDelta(ServerLevel level, BlockPos pos, boolean inTerritory, float warmth) {
		if (level.dimension() == Level.NETHER) return -5;
		if (inTerritory) return -4;
		if (heatNear(level, pos)) return -5;
		float t = level.getBiome(pos).value().getBaseTemperature();
		float gain;
		if (t < 0.15f) gain = 2.0f;
		else if (t < 0.5f) gain = 1.2f;
		else if (t < 0.95f) gain = 0.6f;
		else if (t < 1.5f) gain = 0.35f;
		else gain = 0.1f;
		if (level.isDarkOutside()) gain += 0.6f;
		if (level.isRaining()) gain += 0.4f;
		if (pos.getY() > 110) gain += 0.4f;
		if (!level.canSeeSky(pos)) gain *= 0.6f;
		gain *= Math.max(0.15f, 1f - 0.2f * warmth);
		return gain;
	}

	public static boolean isHeat(BlockState s) {
		Block b = s.getBlock();
		if (b instanceof CampfireBlock) return s.getValue(CampfireBlock.LIT);
		if (b instanceof AbstractFurnaceBlock) return s.getValue(AbstractFurnaceBlock.LIT);
		if (b instanceof HeaterBlock) return s.getValue(HeaterBlock.LIT);
		if (b instanceof TentBlock) return true;
		return b instanceof BaseFireBlock || s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK);
	}

	public static boolean heatNear(Level level, BlockPos pos) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int dx = -4; dx <= 4; dx++)
			for (int dy = -2; dy <= 2; dy++)
				for (int dz = -4; dz <= 4; dz++) {
					m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
					if (isHeat(level.getBlockState(m))) return true;
				}
		return false;
	}
}
