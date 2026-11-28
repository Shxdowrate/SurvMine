package ru.survmine.block;

import java.util.List;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import ru.survmine.core.ModBlockEntities;
import ru.survmine.core.ModItems;
import ru.survmine.core.ModSounds;
import ru.survmine.item.GunItem;
import ru.survmine.menu.TurretMenu;

public class TurretBlockEntity extends BaseContainerBlockEntity implements ExtendedMenuProvider<Integer> {
	public static final int SIZE = 10;
	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private int cooldown;
	private int burn;
	/** Цель (id сущности), синхронизируется на клиент для поворота головы. */
	public int targetId = -1;
	/** Клиентский угол головы для плавного поворота. */
	public float clientYaw, clientPitch, prevYaw, prevPitch;
	@Nullable
	private LivingEntity target;

	public TurretBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TURRET, pos, state);
	}

	public TurretBlock.Kind kind() {
		return getBlockState().getBlock() instanceof TurretBlock t ? t.kind : TurretBlock.Kind.MG;
	}

	@Override
	protected Component getDefaultName() {
		return Component.literal(kind().title);
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> list) {
		items = list;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return TurretMenu.allowed(kind(), slot, stack);
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inv) {
		return new TurretMenu(id, inv, this, kind().ordinal());
	}

	@Override
	public Integer getScreenOpeningData(ServerPlayer player) {
		return kind().ordinal();
	}

	public Vec3 head() {
		return Vec3.atCenterOf(worldPosition).add(0, 0.55, 0);
	}

	private double range() {
		return switch (kind()) {
			case SLOT -> items.get(0).getItem() instanceof GunItem g ? Math.min(32, g.stats.range()) : 0;
			case MG -> 28;
			case FLAME -> 9;
		};
	}

	private boolean visible(ServerLevel level, LivingEntity e) {
		Vec3 from = head();
		Vec3 to = e.getBoundingBox().getCenter();
		var hit = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(worldPosition);
	}

	public void serverTick() {
		if (!(level instanceof ServerLevel sl)) return;
		if (cooldown > 0) cooldown--;
		if (burn > 0 && kind() == TurretBlock.Kind.FLAME) burn--;
		double range = range();
		if (range <= 0) {
			setTarget(null);
			return;
		}
		if (sl.getGameTime() % 5 == 0) {
			if (target == null || !target.isAlive() || target.distanceToSqr(head()) > range * range || !visible(sl, target)) {
				LivingEntity best = null;
				double bd = Double.MAX_VALUE;
				List<LivingEntity> list = sl.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(range), x -> x instanceof Enemy && x.isAlive());
				for (LivingEntity x : list) {
					double d = x.distanceToSqr(head());
					if (d < bd && d <= range * range && visible(sl, x)) {
						bd = d;
						best = x;
					}
				}
				setTarget(best);
			}
		}
		if (target == null || cooldown > 0) return;
		Vec3 from = head();
		Vec3 dir = target.getBoundingBox().getCenter().subtract(from).normalize();
		switch (kind()) {
			case SLOT -> {
				ItemStack gun = items.get(0);
				if (!(gun.getItem() instanceof GunItem g)) return;
				if (GunItem.ammo(gun) <= 0) {
					if (g.reloadFrom(gun, this)) {
						cooldown = g.stats.reloadTicks();
						sl.playSound(null, worldPosition, ModSounds.RELOAD, SoundSource.BLOCKS, 0.8f, 1f);
					} else cooldown = 40;
					return;
				}
				g.fireFrom(gun, sl, null, from.add(dir.scale(0.4)), dir);
				cooldown = g.stats.fireInterval() + 1;
				setChanged();
			}
			case MG -> {
				if (!consume(s -> s.is(ModItems.RIFLE_AMMO))) {
					cooldown = 40;
					return;
				}
				GunItem.shoot(sl, null, from.add(dir.scale(0.5)), dir, 5f, 1, 2.5f, 30);
				sl.playSound(null, worldPosition, ModSounds.SMG_SHOT, SoundSource.BLOCKS, 2f, 0.8f + sl.getRandom().nextFloat() * 0.1f);
				cooldown = 3;
			}
			case FLAME -> {
				if (burn <= 0) {
					if (!consume(s -> s.is(Items.COAL) || s.is(Items.CHARCOAL) || s.is(Items.BLAZE_ROD) || s.is(Items.COAL_BLOCK))) {
						cooldown = 40;
						return;
					}
					burn = 400;
				}
				for (LivingEntity x : sl.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(9), x -> x instanceof Enemy && x.isAlive())) {
					Vec3 to = x.getBoundingBox().getCenter().subtract(from);
					if (to.length() > 9.5) continue;
					if (to.normalize().dot(dir) < 0.85) continue;
					x.invulnerableTime = 0;
					x.hurtServer(sl, sl.damageSources().inFire(), 2.5f);
					x.igniteForSeconds(5);
				}
				for (int i = 1; i <= 8; i++) {
					Vec3 p = from.add(dir.scale(i));
					sl.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 3, 0.15 * i / 4, 0.15 * i / 4, 0.15 * i / 4, 0.02);
				}
				if (sl.getGameTime() % 10 == 0) sl.playSound(null, worldPosition, ModSounds.FLAME, SoundSource.BLOCKS, 1.2f, 1f);
				cooldown = 4;
			}
		}
	}

	private boolean consume(java.util.function.Predicate<ItemStack> p) {
		for (int i = 0; i < SIZE; i++) {
			ItemStack s = items.get(i);
			if (!s.isEmpty() && p.test(s)) {
				s.shrink(1);
				setChanged();
				return true;
			}
		}
		return false;
	}

	private void setTarget(@Nullable LivingEntity t) {
		target = t;
		int id = t == null ? -1 : t.getId();
		if (id != targetId) {
			targetId = id;
			setChanged();
			if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		ContainerHelper.saveAllItems(out, items);
		out.putInt("burn", burn);
		out.putInt("target", targetId);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(in, items);
		burn = in.getIntOr("burn", 0);
		targetId = in.getIntOr("target", -1);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
