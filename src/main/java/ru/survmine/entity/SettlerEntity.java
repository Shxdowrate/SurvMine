package ru.survmine.entity;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import ru.survmine.core.SMWorld;
import ru.survmine.item.GunItem;
import ru.survmine.net.Net;
import ru.survmine.settlement.*;
import ru.survmine.task.*;

/** Житель поселения / кандидат / торговец. Данные жителя хранятся в поселении (Resident), здесь — «тело». */
public class SettlerEntity extends PathfinderMob implements Merchant {
	public enum Role { WANDERER, APPLICANT, RESIDENT, LEAVING, TRADER }

	private static final EntityDataAccessor<Integer> DATA_ROLE = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SKIN = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<String> DATA_STATUS = SynchedEntityData.defineId(SettlerEntity.class, EntityDataSerializers.STRING);

	public final SimpleContainer inventory = new SimpleContainer(18);

	// --- транзиентное состояние ИИ ---
	public boolean combatActive;
	public boolean pickupEnabled;
	@Nullable
	Exec exec;
	String execKey = "";
	private BlockPos walkTarget;
	private double lastDist = Double.MAX_VALUE;
	int leavingTicks;
	int traderTicks;

	// --- торговля ---
	@Nullable
	private MerchantOffers offers;
	@Nullable
	private Player tradingPlayer;
	public boolean goldOnly;

	public SettlerEntity(EntityType<? extends SettlerEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setCanPickUpLoot(true);
		if (getNavigation() instanceof GroundPathNavigation nav) {
			nav.setCanOpenDoors(true);
		}
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 24)
			.add(Attributes.MOVEMENT_SPEED, 0.33)
			.add(Attributes.ATTACK_DAMAGE, 2)
			.add(Attributes.FOLLOW_RANGE, 48)
			.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(DATA_ROLE, Role.WANDERER.ordinal());
		b.define(DATA_SKIN, 0);
		b.define(DATA_STATUS, "");
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new SettlerCombatGoal(this));
		goalSelector.addGoal(2, new OpenDoorGoal(this, true));
		goalSelector.addGoal(2, new OpenGateGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	// ===================== свойства =====================

	public Role role() {
		int i = entityData.get(DATA_ROLE);
		return i >= 0 && i < Role.values().length ? Role.values()[i] : Role.WANDERER;
	}

	public void setRole(Role r) {
		entityData.set(DATA_ROLE, r.ordinal());
		exec = null;
		execKey = "";
		leavingTicks = 0;
	}

	public int skin() {
		return entityData.get(DATA_SKIN);
	}

	public void setSkin(int s) {
		entityData.set(DATA_SKIN, s);
	}

	public String statusText() {
		return entityData.get(DATA_STATUS);
	}

	public void setStatus(String s) {
		if (!s.equals(entityData.get(DATA_STATUS))) entityData.set(DATA_STATUS, s);
	}

	@Nullable
	public Resident record() {
		if (!(level() instanceof ServerLevel sl)) return null;
		Settlement s = SettlementData.of(sl);
		Resident r = s.residents.get(getUUID());
		return r != null ? r : s.applicants.get(getUUID());
	}

	public ServerLevel serverLevel() {
		return (ServerLevel)level();
	}

	public Settlement settlement() {
		return SettlementData.of(serverLevel());
	}

	public boolean isArmed() {
		ItemStack h = getMainHandItem();
		if (h.getItem() instanceof GunItem g) return GunItem.ammo(h) > 0 || hasItem(g.ammoItem());
		return h.has(DataComponents.WEAPON) || h.is(net.minecraft.tags.ItemTags.AXES) || h.is(net.minecraft.tags.ItemTags.SWORDS);
	}

	public boolean hasItem(net.minecraft.world.item.Item it) {
		for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(it)) return true;
		return false;
	}

	public int countItem(java.util.function.Predicate<ItemStack> p) {
		int c = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (!s.isEmpty() && p.test(s)) c += s.getCount();
		}
		return c;
	}

	/** Положить в рюкзак, остаток бросить под ноги. */
	public void giveOrDrop(ItemStack st) {
		ItemStack rem = inventory.addItem(st);
		if (!rem.isEmpty() && level() instanceof ServerLevel sl) spawnAtLocation(sl, rem);
	}

	public boolean inventoryFull() {
		for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).isEmpty()) return false;
		return true;
	}

	public void dropInventory() {
		if (!(level() instanceof ServerLevel sl)) return;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.removeItemNoUpdate(i);
			if (!s.isEmpty()) spawnAtLocation(sl, s);
		}
	}

	// ===================== движение =====================

	private BlockPos stuckRef;
	private int stuckWindow;
	@Nullable
	private BlockPos gateToClose;
	private int gateCloseTimer;

	/** Идти к точке. true — дошли (в пределах reach). Сам проходит через ворота поселения. */
	public boolean walkTo(BlockPos target, double reach, double speed) {
		double d = Math.sqrt(distanceToSqr(target.getX() + 0.5, target.getY(), target.getZ() + 0.5));
		if (d <= reach) {
			getNavigation().stop();
			stuckWindow = 0;
			walkTarget = null;
			return true;
		}
		// выход/вход через ворота: сначала дойти до ворот и открыть их
		BlockPos dest = target;
		if (level() instanceof ServerLevel sl && SMWorld.isSettlementLevel(sl)) {
			Settlement s = SettlementData.of(sl);
			if (s.founded && s.territory != null && !s.gates.isEmpty()) {
				boolean meIn = s.inTerritory(blockPosition()), tIn = s.inTerritory(target);
				if (meIn != tIn) {
					BlockPos gate = null;
					double best = Double.MAX_VALUE;
					for (long g : s.gates) {
						BlockPos gp = BlockPos.of(g);
						double c = Math.sqrt(gp.distSqr(blockPosition())) + Math.sqrt(gp.distSqr(target));
						if (c < best) {
							best = c;
							gate = gp;
						}
					}
					if (gate != null) {
						var gs = sl.getBlockState(gate);
						boolean isGate = gs.getBlock() instanceof ru.survmine.block.GateBlock;
						double gd = Math.sqrt(distanceToSqr(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5));
						if (isGate && !gs.getValue(ru.survmine.block.GateBlock.OPEN)) {
							if (gd <= 2.8) {
								ru.survmine.block.GateBlock.toggle(sl, gate, true);
								gateToClose = gate;
								gateCloseTimer = 60;
							} else {
								dest = gate;
							}
						} else if (isGate && gd < 3) {
							gateToClose = gate;
							gateCloseTimer = 60;
						}
					}
				}
			}
		}
		if (!dest.equals(walkTarget) || getNavigation().isDone() || tickCount % 60 == 0) {
			walkTarget = dest;
			getNavigation().moveTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, speed);
		}
		// застревание: если за 10 секунд не приблизились хотя бы на блок — «пробираемся»
		if (tickCount % 200 == 0) {
			if (stuckRef != null && stuckRef.equals(target) && d > lastDist - 1.0) {
				if (++stuckWindow >= 2) {
					stuckWindow = 0;
					BlockPos safe = findStandable(target);
					if (safe != null && level().isLoaded(safe)) {
						teleportTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
						getNavigation().stop();
					}
				}
			} else stuckWindow = 0;
			stuckRef = target;
			lastDist = d;
		}
		return false;
	}

	/** Закрыть ворота за собой, когда отошли. */
	void tickGateClose() {
		if (gateToClose == null) return;
		if (--gateCloseTimer > 0) return;
		if (gateToClose.distSqr(blockPosition()) < 12) {
			gateCloseTimer = 20;
			return;
		}
		for (Player p : level().players()) if (p.blockPosition().distSqr(gateToClose) < 16) {
			gateCloseTimer = 20;
			return;
		}
		if (ru.survmine.block.GateBlock.isOpen(level(), gateToClose)) ru.survmine.block.GateBlock.toggle(level(), gateToClose, false);
		gateToClose = null;
	}

	public boolean walkTo(BlockPos target, double reach) {
		return walkTo(target, reach, 1.0);
	}

	@Nullable
	public BlockPos findStandable(BlockPos near) {
		Level l = level();
		for (int r = 0; r <= 3; r++) {
			for (int dx = -r; dx <= r; dx++)
				for (int dz = -r; dz <= r; dz++)
					for (int dy = -2; dy <= 2; dy++) {
						BlockPos p = near.offset(dx, dy, dz);
						if (l.getBlockState(p).getCollisionShape(l, p).isEmpty() && l.getBlockState(p.above()).getCollisionShape(l, p.above()).isEmpty()
							&& !l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty()) return p;
					}
		}
		return null;
	}

	// ===================== тик ИИ =====================

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		tickGateClose();
		try {
			SettlerBrain.tick(this, level);
		} catch (Exception e) {
			if (tickCount % 200 == 0) ru.survmine.SurvMine.LOGGER.warn("Ошибка ИИ жителя {}", getName().getString(), e);
		}
	}

	@Override
	public boolean wantsToPickUp(ServerLevel level, ItemStack stack) {
		return pickupEnabled && inventory.canAddItem(stack) && role() == Role.RESIDENT;
	}

	@Override
	protected void pickUpItem(ServerLevel level, ItemEntity entity) {
		ItemStack st = entity.getItem();
		ItemStack rem = inventory.addItem(st.copy());
		onItemPickup(entity);
		int taken = st.getCount() - rem.getCount();
		if (taken > 0) take(entity, taken);
		if (rem.isEmpty()) entity.discard();
		else entity.setItem(rem);
	}

	@Override
	public boolean removeWhenFarAway(double dist) {
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (level().isClientSide()) return InteractionResult.SUCCESS;
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
		ItemStack held = player.getItemInHand(hand);
		if (held.getItem() instanceof ru.survmine.item.BandageItem) return InteractionResult.PASS;
		switch (role()) {
			case TRADER -> {
				if (getTradingPlayer() == null) {
					setTradingPlayer(player);
					openTradingScreen(player, Component.literal(getName().getString() + (goldOnly ? " (только золото)" : "")), 1);
				}
			}
			case APPLICANT -> Net.openDossier(sp, this);
			case RESIDENT -> Net.openSettler(sp, this);
			default -> sp.sendOverlayMessage(Component.literal(getName().getString() + ": «Мы просто проходим мимо…»"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		// дружественный огонь игроков по жителям отключён
		if (source.getEntity() instanceof Player && role() != Role.WANDERER) return false;
		if (source.getEntity() instanceof SettlerEntity) return false;
		if (isSleeping()) stopSleeping();
		return super.hurtServer(level, source, amount);
	}

	@Override
	public void die(DamageSource source) {
		if (level() instanceof ServerLevel sl && SMWorld.isSettlementLevel(sl)) {
			Settlement s = SettlementData.of(sl);
			Resident r = s.residents.get(getUUID());
			if (r != null) {
				s.removeResident(r.id);
				s.announce(sl, r.name + " погиб(ла)" + (source.getEntity() != null ? " — " + source.getEntity().getName().getString() : "") + ". Покойся с миром.", ChatFormatting.DARK_RED);
				SettlementData.dirty(sl.getServer());
			}
			Resident a = s.applicants.remove(getUUID());
			if (a != null) s.log(a.name + " погиб(ла), не дождавшись решения");
			dropInventory();
		}
		super.die(source);
	}

	// ===================== сохранение =====================

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("sm_role", role().ordinal());
		out.putInt("sm_skin", skin());
		out.putBoolean("sm_gold", goldOnly);
		out.putInt("sm_trader", traderTicks);
		inventory.storeAsItemList(out.list("sm_inv", ItemStack.CODEC));
		if (offers != null) out.store("sm_offers", MerchantOffers.CODEC, offers);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(DATA_ROLE, in.getIntOr("sm_role", 0));
		setSkin(in.getIntOr("sm_skin", 0));
		goldOnly = in.getBooleanOr("sm_gold", false);
		traderTicks = in.getIntOr("sm_trader", 0);
		inventory.fromItemList(in.listOrEmpty("sm_inv", ItemStack.CODEC));
		offers = in.read("sm_offers", MerchantOffers.CODEC).orElse(null);
	}

	// ===================== торговля =====================

	@Override
	public void setTradingPlayer(@Nullable Player player) {
		tradingPlayer = player;
	}

	@Nullable
	@Override
	public Player getTradingPlayer() {
		return tradingPlayer;
	}

	@Override
	public MerchantOffers getOffers() {
		if (offers == null) offers = Trading.createOffers(getRandom(), goldOnly);
		return offers;
	}

	@Override
	public void overrideOffers(MerchantOffers o) {
		offers = o;
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		playSound(SoundEvents.VILLAGER_YES, 1f, 1f);
		if (level() instanceof ServerLevel sl && SMWorld.isSettlementLevel(sl)) {
			// навык торговли не нужен игроку, но запишем в журнал крупные сделки
		}
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return 0;
	}

	@Override
	public void overrideXp(int xp) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.VILLAGER_YES;
	}

	@Override
	public boolean isClientSide() {
		return level().isClientSide();
	}

	@Override
	public boolean stillValid(Player player) {
		return tradingPlayer == player && isAlive() && player.distanceToSqr(this) < 64;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource src) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}

	public Vec3 eye() {
		return getEyePosition();
	}
}
