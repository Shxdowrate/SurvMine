package ru.survmine.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import org.jetbrains.annotations.Nullable;
import ru.survmine.core.ModComponents;
import ru.survmine.core.ModItems;
import ru.survmine.core.ModSounds;

/** Огнестрельное оружие: стрельба мгновенным лучом, магазин, перезарядка (клавиша R или ПКМ с пустым магазином). */
public class GunItem extends Item {
	public final GunStats stats;

	public GunItem(GunStats stats, Properties props) {
		super(props.stacksTo(1));
		this.stats = stats;
	}

	public static int ammo(ItemStack s) {
		return s.getOrDefault(ModComponents.GUN_AMMO, 0);
	}

	public static void setAmmo(ItemStack s, int v) {
		s.set(ModComponents.GUN_AMMO, v);
	}

	public Item ammoItem() {
		return switch (stats.ammo()) {
			case PISTOL -> ModItems.PISTOL_AMMO;
			case RIFLE -> ModItems.RIFLE_AMMO;
			case SHELL -> ModItems.SHOTGUN_SHELL;
		};
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
		if (ammo(stack) <= 0) {
			if (!level.isClientSide()) {
				if (!reload(stack, player)) {
					level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.EMPTY_CLICK, SoundSource.PLAYERS, 0.8f, 1.2f);
					player.sendOverlayMessage(ru.survmine.core.Names.toComponent("Нет патронов: " + ru.survmine.core.Names.item(ammoItem())).withStyle(ChatFormatting.RED));
				}
			}
			return InteractionResult.FAIL;
		}
		if (stats.automatic()) {
			player.startUsingItem(hand);
			if (!level.isClientSide()) fire(stack, player, (ServerLevel)level);
			return InteractionResult.CONSUME;
		}
		if (!level.isClientSide()) fire(stack, player, (ServerLevel)level);
		player.getCooldowns().addCooldown(stack, stats.fireInterval());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		if (!stats.automatic() || level.isClientSide()) return;
		int used = getUseDuration(stack, entity) - remaining;
		if (used > 0 && used % stats.fireInterval() == 0) {
			if (ammo(stack) <= 0) {
				entity.stopUsingItem();
				return;
			}
			fire(stack, entity, (ServerLevel)level);
		}
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return stats.automatic() ? ItemUseAnimation.BOW : ItemUseAnimation.NONE;
	}

	/** Перезарядка из инвентаря игрока. */
	public boolean reload(ItemStack stack, Player player) {
		int have = ammo(stack);
		int need = stats.magazine() - have;
		if (need <= 0) return false;
		int got = 0;
		if (player.getAbilities().instabuild) {
			got = need;
		} else {
			for (int i = 0; i < player.getInventory().getContainerSize() && got < need; i++) {
				ItemStack s = player.getInventory().getItem(i);
				if (s.is(ammoItem())) {
					int n = Math.min(need - got, s.getCount());
					s.shrink(n);
					got += n;
				}
			}
		}
		if (got <= 0) return false;
		setAmmo(stack, have + got);
		player.getCooldowns().addCooldown(stack, stats.reloadTicks());
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.RELOAD, SoundSource.PLAYERS, 0.9f, 1f);
		player.sendOverlayMessage(Component.literal("Перезарядка… " + (have + got) + "/" + stats.magazine()).withStyle(ChatFormatting.GRAY));
		return true;
	}

	/** Перезарядка из контейнера (для жителей и турелей). */
	public boolean reloadFrom(ItemStack stack, Container inv) {
		int have = ammo(stack);
		int need = stats.magazine() - have;
		if (need <= 0) return false;
		int got = 0;
		for (int i = 0; i < inv.getContainerSize() && got < need; i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(ammoItem())) {
				int n = Math.min(need - got, s.getCount());
				s.shrink(n);
				got += n;
			}
		}
		if (got <= 0) return false;
		setAmmo(stack, have + got);
		inv.setChanged();
		return true;
	}

	/** Выстрел от лица сущности по направлению её взгляда. */
	public void fire(ItemStack stack, LivingEntity shooter, ServerLevel level) {
		Vec3 eye = shooter.getEyePosition();
		Vec3 look = shooter.getViewVector(1f);
		fireFrom(stack, level, shooter, eye, look);
	}

	public void fireFrom(ItemStack stack, ServerLevel level, @Nullable LivingEntity shooter, Vec3 from, Vec3 dir) {
		int a = ammo(stack);
		if (a <= 0) return;
		setAmmo(stack, a - 1);
		shoot(level, shooter, from, dir, stats.damage(), stats.pellets(), stats.spread(), stats.range());
		SoundEvent snd = switch (stats.sound()) {
			case PISTOL -> ModSounds.PISTOL_SHOT;
			case RIFLE -> ModSounds.RIFLE_SHOT;
			case SHOTGUN -> ModSounds.SHOTGUN_SHOT;
			case SMG -> ModSounds.SMG_SHOT;
		};
		level.playSound(null, from.x, from.y, from.z, snd, shooter instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL, 2.5f, 0.95f + level.getRandom().nextFloat() * 0.1f);
	}

	/** Общая логика пули (используется и турелями). */
	public static void shoot(ServerLevel level, @Nullable Entity shooter, Vec3 from, Vec3 dir, float damage, int pellets, float spread, double range) {
		var rnd = level.getRandom();
		Vec3 muzzle = from.add(dir.scale(0.6));
		level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 2, 0.02, 0.02, 0.02, 0.01);
		level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 1, 0.01, 0.01, 0.01, 0.0);
		for (int p = 0; p < pellets; p++) {
			float yawJ = (rnd.nextFloat() - 0.5f) * spread * 2f;
			float pitchJ = (rnd.nextFloat() - 0.5f) * spread * 2f;
			Vec3 d = rotate(dir, yawJ, pitchJ).normalize();
			Vec3 to = from.add(d.scale(range));
			BlockHitResult bh = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, shooter == null ? net.minecraft.world.phys.shapes.CollisionContext.empty() : net.minecraft.world.phys.shapes.CollisionContext.of(shooter)));
			Vec3 end = bh.getType() == HitResult.Type.MISS ? to : bh.getLocation();
			AABB area = new AABB(from, end).inflate(1.0);
			EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, shooter == null ? null : shooter, from, end, area,
				e -> e.isAlive() && e.isPickable() && !e.isSpectator() && e != shooter && !(shooter != null && e.isPassengerOfSameVehicle(shooter)) && !isFriendly(shooter, e), 0.3f);
			if (eh != null) {
				end = eh.getLocation();
				Entity target = eh.getEntity();
				DamageSource src = shooter instanceof Player pl ? level.damageSources().playerAttack(pl)
					: shooter instanceof LivingEntity le ? level.damageSources().mobAttack(le) : level.damageSources().generic();
				float dmg = damage;
				// попадание в голову — +50%
				if (target instanceof LivingEntity le && end.y > le.getEyeY() - 0.25) dmg *= 1.5f;
				target.invulnerableTime = 0;
				target.hurtServer(level, src, dmg);
				if (target instanceof LivingEntity le) le.knockback(0.15, -d.x, -d.z);
				level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, end.x, end.y, end.z, 2, 0.1, 0.1, 0.1, 0.1);
			} else if (bh.getType() == HitResult.Type.BLOCK) {
				BlockState bs = level.getBlockState(bh.getBlockPos());
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bs), end.x, end.y, end.z, 4, 0.05, 0.05, 0.05, 0.05);
				if (bs.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock || bs.is(net.minecraft.world.level.block.Blocks.GLASS_PANE) || bs.is(net.minecraft.world.level.block.Blocks.GLASS)) {
					level.destroyBlock(bh.getBlockPos(), false);
				}
			}
			// трассер
			double len = end.distanceTo(from);
			int steps = (int)Math.min(40, len / 1.5);
			for (int i = 2; i < steps; i++) {
				Vec3 pt = from.add(d.scale(i * 1.5));
				level.sendParticles(new DustParticleOptions(0xFFE9B0, 0.45f), pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
			}
		}
	}

	private static boolean isFriendly(@Nullable Entity shooter, Entity target) {
		if (shooter == null) return target instanceof Player || target instanceof ru.survmine.entity.SettlerEntity;
		boolean shooterFriendly = shooter instanceof Player || shooter instanceof ru.survmine.entity.SettlerEntity;
		boolean targetFriendly = target instanceof Player || target instanceof ru.survmine.entity.SettlerEntity
			|| target instanceof net.minecraft.world.entity.animal.Animal && !(shooter instanceof Player);
		return shooterFriendly && targetFriendly && !(shooter instanceof Player && target instanceof net.minecraft.world.entity.animal.Animal);
	}

	private static Vec3 rotate(Vec3 v, float yawDeg, float pitchDeg) {
		double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
		double cy = Math.cos(yaw), sy = Math.sin(yaw);
		double x = v.x * cy - v.z * sy, z = v.x * sy + v.z * cy;
		double y = v.y + Math.sin(pitch);
		return new Vec3(x, y, z);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13f * ammo(stack) / stats.magazine());
	}

	@Override
	public int getBarColor(ItemStack stack) {
		float f = ammo(stack) / (float)stats.magazine();
		return Mth.hsvToRgb(f / 3f, 1f, 1f);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		out.accept(Component.literal("Патроны: " + ammo(stack) + "/" + stats.magazine() + " (" + stats.ammo().title + ")").withStyle(ChatFormatting.GRAY));
		out.accept(Component.literal("Урон: " + fmt(stats.damage()) + (stats.pellets() > 1 ? " × " + stats.pellets() : "") + ", дальность " + (int)stats.range()).withStyle(ChatFormatting.DARK_GRAY));
		out.accept(Component.literal((stats.automatic() ? "Автоматический огонь" : "Одиночный огонь") + " • R — перезарядка").withStyle(ChatFormatting.DARK_GRAY));
	}

	private static String fmt(float f) {
		return f == (int)f ? String.valueOf((int)f) : String.format("%.1f", f);
	}
}
