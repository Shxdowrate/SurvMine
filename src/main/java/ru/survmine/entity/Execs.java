package ru.survmine.entity;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import ru.survmine.block.GateBlock;
import ru.survmine.block.GateMaterial;
import ru.survmine.item.GunItem;
import ru.survmine.settlement.*;
import ru.survmine.task.*;

/** Реализации задач и потребностей жителей. */
public final class Execs {
	private Execs() {
	}

	public static Exec forTask(SettlerEntity e, Resident r, Task t) {
		return switch (t.type) {
			case WORK -> new Work(e, r, t);
			case GATHER -> new Gather(e, r, t);
			case DELIVER -> new Deliver(e, r, t);
			case BUILD -> new Build(e, r, t);
			case CRAFT -> new Craft(e, r, t);
			case GUARD -> new Guard(e, r, t);
			case FOLLOW -> new Follow(e, r, t);
			case LOOT -> new Loot(e, r, t);
			case MOVE -> new Move(e, r, t);
			case REPAIR -> new Repair(e, r, t);
			case DEPOSIT -> new DepositTask(e, r, t);
			case REST -> new Rest(e, r, t);
		};
	}

	/** Можно ли выполнять задачу ночью (не возвращаясь спать). */
	public static boolean nightOk(Settlement s, @Nullable Task t) {
		if (t == null) return false;
		return switch (t.type) {
			case FOLLOW, GUARD -> true;
			case LOOT -> true;
			case GATHER -> t.p.getBooleanOr("convoy", false);
			case WORK -> {
				Building b = s.buildings.get(t.p.getIntOr("building", -1));
				yield b != null && (b.type == BuildingType.GUARDHOUSE || b.type == BuildingType.VESTIBULE);
			}
			default -> false;
		};
	}

	@Nullable
	static ServerPlayer findPlayer(Exec x, String uuid) {
		try {
			return x.level.getServer().getPlayerList().getPlayer(UUID.fromString(uuid));
		} catch (Exception ex) {
			return null;
		}
	}

	// =============================================================== потребности

	public static final class Idle extends Exec {
		private BlockPos spot;

		public Idle(SettlerEntity e, Resident r) {
			super(e, r);
		}

		@Override
		public boolean tick() {
			ticks++;
			status = "Свободен";
			if (spot == null || ticks % 300 == 0) {
				BlockPos h = home();
				spot = h.offset(e.getRandom().nextInt(13) - 6, 0, e.getRandom().nextInt(13) - 6);
				BlockPos st = e.findStandable(spot);
				spot = st != null ? st : h;
			}
			e.walkTo(spot, 2.0, 0.6);
			return false;
		}
	}

	public static boolean isFood(ItemStack st) {
		return st.has(DataComponents.FOOD) && !st.is(Items.ROTTEN_FLESH) && !st.is(Items.SPIDER_EYE) && !st.is(Items.POISONOUS_POTATO) && !st.is(Items.PUFFERFISH);
	}

	public static final class Eat extends Exec {
		private final Deposit dummy = new Deposit();
		private BlockPos storage;

		public Eat(SettlerEntity e, Resident r) {
			super(e, r);
		}

		@Override
		public boolean tick() {
			ticks++;
			for (int i = 0; i < e.inventory.getContainerSize(); i++) {
				ItemStack st = e.inventory.getItem(i);
				if (isFood(st)) {
					FoodProperties fp = st.get(DataComponents.FOOD);
					r.hunger = Math.min(100, r.hunger + (fp == null ? 4 : fp.nutrition()) * 9);
					st.shrink(1);
					e.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT.value(), 0.8f, 1f);
					status = "Ест";
					return true;
				}
			}
			if (storage == null) storage = Warehouse.nearestStorage(level, s, e.blockPosition());
			if (storage == null) {
				status = "Голоден, но склада нет!";
				return true;
			}
			status = "Идёт за едой";
			if (!e.walkTo(storage, 2.5)) return ticks > 1200;
			List<ItemStack> food = Warehouse.extract(level, s, Execs::isFood, 3);
			if (food.isEmpty()) {
				status = "На складе нет еды!";
				return true;
			}
			for (ItemStack f : food) e.giveOrDrop(f);
			return false;
		}
	}

	public static final class Sleep extends Exec {
		public Sleep(SettlerEntity e, Resident r) {
			super(e, r);
		}

		@Override
		public boolean tick() {
			ticks++;
			if (r.bed == null || !(level.getBlockState(r.bed).getBlock() instanceof BedBlock)) {
				if (ticks % 200 == 1) SettlementService.assignBed(level, s, r);
			}
			if (r.bed == null) {
				status = "Негде спать";
				List<Building> d = s.ofType(BuildingType.DWELLING);
				BlockPos target = d.isEmpty() ? home() : d.get(0).center();
				e.walkTo(target, 3.0, 0.7);
				return false;
			}
			status = "Идёт спать";
			if (e.walkTo(r.bed, 1.8, 0.8)) {
				if (!e.isSleeping()) {
					BlockState bs = level.getBlockState(r.bed);
					if (bs.getBlock() instanceof BedBlock && !bs.getValue(BedBlock.OCCUPIED)) {
						e.startSleeping(r.bed);
					}
				}
				status = "Спит";
			}
			return false;
		}
	}

	// =============================================================== задачи

	/** Работа в здании. */
	public static final class Work extends Exec {
		private final Task t;
		private BlockPos spot;
		private int cycle;
		private final Deposit deposit = new Deposit();
		private boolean depositing;
		@Nullable
		private Breaker breaker;
		private BlockPos patrol;
		private int patrolWait;
		private ItemEntity pickTarget;

		public Work(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			ticks++;
			Building b = s.buildings.get(t.p.getIntOr("building", -1));
			if (b == null) {
				status = "Здание исчезло";
				return true;
			}
			int dur = t.p.getIntOr("duration", 0);
			int worked = t.p.getIntOr("worked_" + r.id.toString().substring(0, 8), 0);
			if (dur > 0 && worked >= dur) return true;
			if (ticks % 20 == 0) t.p.putInt("worked_" + r.id.toString().substring(0, 8), worked + 20);

			if (depositing) {
				if (deposit.tick(this, true)) depositing = false;
				return false;
			}
			switch (b.type) {
				case FARM -> farm(b);
				case WAREHOUSE -> collect(b);
				case GUARDHOUSE -> patrol(b);
				default -> stayAndProduce(b);
			}
			return false;
		}

		private void goSpot(Building b) {
			if (spot == null || ticks % 600 == 0) {
				var bx = b.box;
				BlockPos c = new BlockPos(bx.minX() + 1 + e.getRandom().nextInt(Math.max(1, bx.getXSpan() - 2)), b.flag.getY(),
					bx.minZ() + 1 + e.getRandom().nextInt(Math.max(1, bx.getZSpan() - 2)));
				BlockPos st = e.findStandable(c);
				spot = st != null ? st : b.flag;
			}
			e.walkTo(spot, 1.5, 0.8);
		}

		private void stayAndProduce(Building b) {
			goSpot(b);
			if (!b.contains(e.blockPosition()) && e.distanceToSqr(Vec3.atCenterOf(b.flag)) > 64) {
				status = "Идёт на работу: " + b.displayName();
				return;
			}
			if (++cycle >= Production.cycleTicks(b, r)) {
				cycle = 0;
				status = Production.cycle(level, s, b, r, e);
				if (e.inventoryFull()) depositing = true;
			} else if (status.isEmpty() || ticks % 400 == 0) {
				status = b.type.title + ": работает";
			}
		}

		private void farm(Building b) {
			if (breaker != null) {
				if (breaker.tick(this, r.skillMul(Skill.FARMING))) {
					// пересадка
					BlockPos p = breaker.pos;
					BlockState below = level.getBlockState(p.below());
					if (below.getBlock() instanceof FarmlandBlock) {
						Item seed = seedFor(t.p.getStringOr("last_crop", "minecraft:wheat"));
						if (takeSeed(seed)) {
							Block crop = cropFor(seed);
							if (crop != null) level.setBlock(p, crop.defaultBlockState(), 3);
						}
					}
					r.addXp(Skill.FARMING, 2);
					breaker = null;
					if (e.inventoryFull()) depositing = true;
				}
				return;
			}
			if (ticks % 20 != 0) {
				if (spot != null) e.walkTo(spot, 1.5, 0.8);
				return;
			}
			// ищем созревший урожай
			BlockPos best = null;
			double bd = Double.MAX_VALUE;
			for (BlockPos p : BlockPos.betweenClosed(b.box.minX(), b.box.minY(), b.box.minZ(), b.box.maxX(), b.box.maxY(), b.box.maxZ())) {
				BlockState st = level.getBlockState(p);
				boolean ripe = st.getBlock() instanceof CropBlock c && c.isMaxAge(st) || st.is(Blocks.PUMPKIN) || st.is(Blocks.MELON);
				if (ripe) {
					double d = p.distSqr(e.blockPosition());
					if (d < bd) {
						bd = d;
						best = p.immutable();
					}
				}
			}
			if (best == null) {
				status = "Ферма: ждёт урожай";
				if (e.countItem(st -> !isGear(st)) > 16) depositing = true;
				goSpot(b);
				return;
			}
			status = "Собирает урожай";
			spot = best;
			if (e.walkTo(best, 2.2, 0.9)) {
				BlockState st = level.getBlockState(best);
				t.p.putString("last_crop", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString());
				breaker = new Breaker(best);
			}
		}

		private Item seedFor(String cropId) {
			if (cropId.contains("carrot")) return Items.CARROT;
			if (cropId.contains("potato")) return Items.POTATO;
			if (cropId.contains("beetroot")) return Items.BEETROOT_SEEDS;
			if (cropId.contains("pumpkin") || cropId.contains("melon")) return Items.AIR;
			return Items.WHEAT_SEEDS;
		}

		@Nullable
		private Block cropFor(Item seed) {
			if (seed == Items.CARROT) return Blocks.CARROTS;
			if (seed == Items.POTATO) return Blocks.POTATOES;
			if (seed == Items.BEETROOT_SEEDS) return Blocks.BEETROOTS;
			if (seed == Items.WHEAT_SEEDS) return Blocks.WHEAT;
			return null;
		}

		private boolean takeSeed(Item seed) {
			if (seed == Items.AIR) return false;
			for (int i = 0; i < e.inventory.getContainerSize(); i++) {
				ItemStack st = e.inventory.getItem(i);
				if (st.is(seed)) {
					st.shrink(1);
					return true;
				}
			}
			return Warehouse.extractCount(level, s, seed, 1) > 0;
		}

		private void collect(Building b) {
			e.pickupEnabled = true;
			if (pickTarget == null || !pickTarget.isAlive() || ticks % 100 == 0) {
				pickTarget = null;
				if (s.territory != null) {
					AABB area = new AABB(s.territory.minX, e.getY() - 12, s.territory.minZ, s.territory.minX + s.territory.w, e.getY() + 12, s.territory.minZ + s.territory.h);
					double bd = Double.MAX_VALUE;
					for (ItemEntity ie : level.getEntitiesOfClass(ItemEntity.class, area, ie -> ie.isAlive() && s.inTerritory(ie.blockPosition()))) {
						double d = ie.distanceToSqr(e);
						if (d < bd) {
							bd = d;
							pickTarget = ie;
						}
					}
				}
			}
			if (pickTarget != null) {
				status = "Подбирает вещи";
				e.walkTo(pickTarget.blockPosition(), 1.0, 1.0);
				return;
			}
			if (e.countItem(st -> !isGear(st)) > 0) {
				depositing = true;
				return;
			}
			status = "Кладовщик: порядок на складе";
			goSpot(b);
			if (++cycle > 2400) {
				cycle = 0;
				r.addXp(Skill.GATHERING, 1);
			}
		}

		private void patrol(Building b) {
			if (patrol == null || patrolWait > 160) {
				patrolWait = 0;
				List<Long> g = new ArrayList<>(s.gates);
				if (!g.isEmpty() && e.getRandom().nextInt(3) > 0) {
					patrol = BlockPos.of(g.get(e.getRandom().nextInt(g.size())));
				} else {
					patrol = b.center();
				}
			}
			status = "Патрулирует";
			if (e.walkTo(patrol, 3.5, 0.8)) {
				patrolWait++;
				if (patrolWait % 80 == 0) r.addXp(Skill.COMBAT, 1);
			}
		}
	}

	/** Добыча ресурса рядом с поселением (или рядом с игроком в конвое). */
	public static final class Gather extends Exec {
		private final Task t;
		private final Resource res;
		private final boolean convoy;
		@Nullable
		private BlockPos target;
		@Nullable
		private Breaker breaker;
		@Nullable
		private LivingEntity prey;
		private final Deposit deposit = new Deposit();
		private boolean depositing;
		private int searchCooldown;
		private int failedSearches;
		private final Set<Long> blacklist = new HashSet<>();

		public Gather(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
			this.res = Resource.byName(t.p.getStringOr("res", "WOOD"));
			this.convoy = t.p.getBooleanOr("convoy", false);
		}

		private int carried() {
			return e.countItem(res.counts);
		}

		private BlockPos center() {
			if (convoy) {
				ServerPlayer p = findPlayer(this, t.p.getStringOr("player", ""));
				if (p != null) return p.blockPosition();
			}
			return s.founded ? s.center : e.blockPosition();
		}

		private int radius() {
			if (convoy) return 18;
			int base = 24;
			if (s.territory != null) base = Math.max(s.territory.w, s.territory.h) / 2 + 20;
			return Math.min(56, base);
		}

		@Override
		public boolean tick() {
			ticks++;
			int total = t.progress + carried();
			if (depositing) {
				int before = carried();
				if (deposit.tick(this, true)) {
					depositing = false;
					t.progress += before - carried();
					if (t.progress >= t.goal) {
						t.state = "Выполнено";
						return true;
					}
				}
				return false;
			}
			if (total >= t.goal) {
				if (convoy) {
					t.progress = t.goal;
					status = "Добыто, несёт с собой";
					return true;
				}
				depositing = true;
				return false;
			}
			if (e.inventoryFull()) {
				if (convoy) {
					status = "Рюкзак полон";
					return true;
				}
				depositing = true;
				return false;
			}
			t.state = "Добыто " + total + "/" + t.goal;
			e.pickupEnabled = true;
			if (res.isHunt()) return hunt();
			if (breaker != null) {
				if (breaker.tick(this, r.skillMul(res.skill))) {
					r.addXp(res.skill, 2);
					breaker = null;
					target = null;
				}
				return false;
			}
			if (target == null || !res.blocks.test(level.getBlockState(target))) {
				target = null;
				if (--searchCooldown > 0) return false;
				searchCooldown = 40;
				target = search();
				if (target == null) {
					failedSearches++;
					status = "Не может найти: " + res.title;
					if (failedSearches > 6) {
						t.state = "Поблизости нет ресурса";
						if (carried() > 0 && !convoy) depositing = true;
						else return true;
					}
					return false;
				}
				failedSearches = 0;
			}
			status = "Добывает: " + res.title;
			BlockPos stand = target;
			if (e.walkTo(stand, 3.2, 1.0)) {
				breaker = new Breaker(target);
			} else if (ticks % 400 == 0 && e.distanceToSqr(Vec3.atCenterOf(target)) > 9) {
				// не можем подойти — пропускаем
				blacklist.add(target.asLong());
				target = null;
			}
			return false;
		}

		private boolean natural(BlockPos p, BlockState st) {
			if (s.buildingContaining(p) != null) return false;
			if (res == Resource.WOOD) {
				// дерево должно иметь листву поблизости
				for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, 0, -3), p.offset(3, 6, 3))) {
					BlockState ls = level.getBlockState(q);
					if (ls.getBlock() instanceof LeavesBlock && !ls.getValue(LeavesBlock.PERSISTENT)) return true;
				}
				return false;
			}
			if (res == Resource.PLANTS) return true;
			// землю и камень не копаем на территории поселения
			if (s.inTerritory(p)) return false;
			// блок должен быть открыт хотя бы с одной стороны
			for (var d : net.minecraft.core.Direction.values()) {
				if (level.getBlockState(p.relative(d)).isAir()) return true;
			}
			return false;
		}

		@Nullable
		private BlockPos search() {
			BlockPos c = center();
			int rad = radius();
			BlockPos me = e.blockPosition();
			BlockPos best = null;
			double bd = Double.MAX_VALUE;
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			int yLo = -6, yHi = 10;
			// поиск по спирали слоями от самого жителя, но в пределах радиуса от центра
			for (int dx = -rad; dx <= rad; dx += 1) {
				for (int dz = -rad; dz <= rad; dz += 1) {
					int x = c.getX() + dx, z = c.getZ() + dz;
					if (!level.isLoaded(m.set(x, me.getY(), z))) continue;
					int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
					for (int y = Math.max(top + yLo, level.getMinY()); y <= top + yHi && y <= top + 1; y++) {
						m.set(x, y, z);
						BlockState st = level.getBlockState(m);
						if (!res.blocks.test(st)) continue;
						if (blacklist.contains(m.asLong())) continue;
						double d = m.distSqr(me);
						if (d < bd && natural(m, st)) {
							bd = d;
							best = m.immutable();
						}
					}
					if (res == Resource.WOOD || res == Resource.PLANTS) {
						// брёвна могут быть выше вершины (листва перекрывает) — проверим ствол вниз от вершины
						for (int y = top; y > top - 12; y--) {
							m.set(x, y, z);
							BlockState st = level.getBlockState(m);
							if (res.blocks.test(st) && !blacklist.contains(m.asLong())) {
								double d = m.distSqr(me);
								if (d < bd && natural(m, st)) {
									bd = d;
									best = m.immutable();
								}
								break;
							}
						}
					}
				}
			}
			return best;
		}

		private boolean hunt() {
			if (prey == null || !prey.isAlive() || ticks % 100 == 0) {
				BlockPos c = center();
				AABB box = new AABB(c).inflate(radius(), 12, radius());
				prey = null;
				double bd = Double.MAX_VALUE;
				for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, box, Resource::isPrey)) {
					if (le instanceof net.minecraft.world.entity.AgeableMob am && am.isBaby()) continue;
					if (s.inTerritory(le.blockPosition()) && !convoy) continue; // свой скот на территории не трогаем
					double d = le.distanceToSqr(e);
					if (d < bd) {
						bd = d;
						prey = le;
					}
				}
			}
			if (prey == null) {
				status = "Не видит дичи";
				if (ticks > 2400 && carried() > 0 && !convoy) depositing = true;
				else if (ticks > 3600) return true;
				return false;
			}
			status = "Охотится";
			ItemStack hand = e.getMainHandItem();
			double d = e.distanceTo(prey);
			if (hand.getItem() instanceof GunItem g && (GunItem.ammo(hand) > 0 || e.hasItem(g.ammoItem())) && d < 20 && e.getSensing().hasLineOfSight(prey)) {
				e.getLookControl().setLookAt(prey);
				if (ticks % Math.max(10, g.stats.fireInterval() * 2) == 0) {
					if (GunItem.ammo(hand) <= 0) g.reloadFrom(hand, e.inventory);
					Vec3 dir = prey.getBoundingBox().getCenter().subtract(e.getEyePosition()).normalize();
					g.fireFrom(hand, level, e, e.getEyePosition(), dir);
				}
				if (d > 10) e.getNavigation().moveTo(prey, 1.0);
				else e.getNavigation().stop();
			} else {
				e.getNavigation().moveTo(prey, 1.2);
				if (d < 2.2 && ticks % 15 == 0) {
					e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
					e.doHurtTarget(level, prey);
				}
			}
			if (!prey.isAlive()) r.addXp(Skill.HUNTING, 5);
			return false;
		}
	}

	/** Принести предметы со склада игроку или в здание. */
	public static final class Deliver extends Exec {
		private final Task t;
		private int phase;
		private BlockPos storage;

		public Deliver(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			ticks++;
			Item item = Production.item(t.p.getStringOr("item", ""));
			if (item == Items.AIR) return true;
			int have = e.countItem(st -> st.is(item));
			if (phase == 0) {
				if (have >= t.goal - t.progress) {
					phase = 1;
					return false;
				}
				if (storage == null) storage = Warehouse.nearestStorage(level, s, e.blockPosition());
				if (storage == null) {
					t.state = "Нет склада";
					return true;
				}
				status = "Берёт со склада: " + ru.survmine.core.Names.item(item);
				if (!e.walkTo(storage, 2.5)) return false;
				int need = t.goal - t.progress - have;
				for (ItemStack st : Warehouse.extract(level, s, x -> x.is(item), need)) e.giveOrDrop(st);
				int now = e.countItem(st -> st.is(item));
				if (now == 0) {
					t.state = "На складе нет: " + ru.survmine.core.Names.item(item);
					s.log(r.name + ": на складе нет «" + ru.survmine.core.Names.item(item) + "»");
					return true;
				}
				if (now < need + have) t.state = "Нашлось только " + now;
				phase = 1;
				return false;
			}
			// фаза доставки
			String to = t.p.getStringOr("to", "player");
			if (to.equals("player")) {
				ServerPlayer p = findPlayer(this, t.p.getStringOr("player", ""));
				if (p == null || p.level() != level) {
					status = "Ждёт, когда игрок вернётся";
					return ticks > 6000;
				}
				status = "Несёт " + ru.survmine.core.Names.item(item) + " → " + p.getName().getString();
				if (!e.walkTo(p.blockPosition(), 2.5, 1.1)) return false;
				int given = 0;
				for (int i = 0; i < e.inventory.getContainerSize(); i++) {
					ItemStack st = e.inventory.getItem(i);
					if (st.is(item)) {
						given += st.getCount();
						if (!p.getInventory().add(st.copy())) p.drop(st.copy(), false);
						e.inventory.setItem(i, ItemStack.EMPTY);
					}
				}
				t.progress += given;
				p.sendSystemMessage(ru.survmine.core.Names.toComponent("§a" + r.name + " принёс(ла) вам: " + ru.survmine.core.Names.item(item) + " ×" + given));
				return true;
			} else {
				Building b = s.buildings.get(t.p.getIntOr("building", -1));
				if (b == null) return true;
				status = "Несёт в " + b.displayName();
				if (!e.walkTo(b.center(), 2.5)) return false;
				// положить в контейнеры здания
				for (BlockPos p : BlockPos.betweenClosed(b.box.minX(), b.box.minY(), b.box.minZ(), b.box.maxX(), b.box.maxY(), b.box.maxZ())) {
					BlockEntity be = level.getBlockEntity(p);
					if (!(be instanceof Container c)) continue;
					for (int i = 0; i < e.inventory.getContainerSize(); i++) {
						ItemStack st = e.inventory.getItem(i);
						if (!st.is(item)) continue;
						for (int j = 0; j < c.getContainerSize() && !st.isEmpty(); j++) {
							ItemStack cs = c.getItem(j);
							if (cs.isEmpty()) {
								c.setItem(j, st.copy());
								t.progress += st.getCount();
								st.setCount(0);
							} else if (ItemStack.isSameItemSameComponents(cs, st) && cs.getCount() < cs.getMaxStackSize()) {
								int n = Math.min(st.getCount(), cs.getMaxStackSize() - cs.getCount());
								cs.grow(n);
								st.shrink(n);
								t.progress += n;
							}
						}
						c.setChanged();
					}
				}
				return true;
			}
		}
	}

	/** Постройка по чертежу. */
	public static final class Build extends Exec {
		private final Task t;
		private int current = -1;
		@Nullable
		private Breaker breaker;
		private BlockPos storage;
		private int waitTicks;
		private final Deposit deposit = new Deposit();
		private boolean depositing;
		private int craftTimer;
		private static final Map<Integer, int[]> ORDERS = new HashMap<>();

		public Build(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		private int[] order(Blueprint bp) {
			return ORDERS.computeIfAbsent(t.id, k -> {
				List<Integer> air = new ArrayList<>(), solid = new ArrayList<>(), attached = new ArrayList<>();
				for (int y = 0; y < bp.sy; y++)
					for (int z = 0; z < bp.sz; z++)
						for (int x = 0; x < bp.sx; x++) {
							BlockState st = bp.get(x, y, z);
							int idx = bp.index(x, y, z);
							if (st.isAir()) air.add(idx);
							else if (st.isCollisionShapeFullBlock(level, BlockPos.ZERO) || st.getBlock() instanceof StairBlock || st.getBlock() instanceof SlabBlock) solid.add(idx);
							else attached.add(idx);
						}
				Collections.reverse(air);
				int[] o = new int[air.size() + solid.size() + attached.size()];
				int i = 0;
				for (int v : air) o[i++] = v;
				for (int v : solid) o[i++] = v;
				for (int v : attached) o[i++] = v;
				return o;
			});
		}

		@Override
		public void stop() {
			super.stop();
		}

		@Override
		public boolean tick() {
			ticks++;
			Blueprint bp = s.blueprints.get(t.p.getStringOr("bp", ""));
			if (bp == null) {
				t.state = "Чертёж удалён";
				return true;
			}
			if (depositing) {
				if (deposit.tick(this, true)) depositing = false;
				return false;
			}
			if (e.inventoryFull()) {
				depositing = true;
				return false;
			}
			int[] order = order(bp);
			BlockPos origin = BlockPos.of(t.p.getLongOr("origin", 0));
			int rot = t.p.getIntOr("rot", 0);
			if (waitTicks > 0) {
				waitTicks--;
				return false;
			}
			if (current < 0) {
				// ищем следующий блок, требующий работы
				while (t.progress < order.length) {
					int idx = order[t.progress];
					t.progress++;
					int x = idx % bp.sx, z = (idx / bp.sx) % bp.sz, y = idx / (bp.sx * bp.sz);
					BlockPos wp = bp.worldPos(origin, rot, x, y, z);
					BlockState want = bp.palette.get(bp.data[idx]).rotate(Blueprint.rotation(rot));
					BlockState have = level.getBlockState(wp);
					if (have.equals(want)) continue;
					if (want.isAir() && have.isAir()) continue;
					if (want.isAir() && (have.getBlock() instanceof net.minecraft.world.level.block.BushBlock || have.canBeReplaced())) {
						level.destroyBlock(wp, true, e);
						continue;
					}
					current = idx;
					break;
				}
				if (current < 0) {
					if (t.progress >= order.length) {
						t.done = true;
						t.state = "Построено";
						ORDERS.remove(t.id);
						s.announce(level, "Постройка «" + bp.name + "» завершена!", ChatFormatting.GREEN);
						return true;
					}
					return false;
				}
			}
			int x = current % bp.sx, z = (current / bp.sx) % bp.sz, y = current / (bp.sx * bp.sz);
			BlockPos wp = bp.worldPos(origin, rot, x, y, z);
			BlockState want = bp.palette.get(bp.data[current]).rotate(Blueprint.rotation(rot));
			BlockState have = level.getBlockState(wp);
			t.state = "Строит: " + t.progress + "/" + order.length;
			if (have.equals(want)) {
				current = -1;
				return false;
			}
			// сначала убрать мешающий блок
			if (!have.isAir() && !have.canBeReplaced() && !(have.getBlock() == want.getBlock())) {
				if (breaker == null || !breaker.pos.equals(wp)) breaker = new Breaker(wp);
				status = "Расчищает место";
				if (e.walkTo(wp, 4.0)) {
					if (breaker.tick(this, r.skillMul(Skill.BUILDING))) breaker = null;
				}
				return false;
			}
			if (want.isAir()) {
				current = -1;
				return false;
			}
			// нужен ли предмет
			Item need = want.getBlock().asItem();
			boolean secondHalf = want.hasProperty(DoorBlock.HALF) && want.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER
				|| want.getBlock() instanceof BedBlock && want.getValue(BedBlock.PART) == BedPart.HEAD
				|| want.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
				&& want.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
			if (need != Items.AIR && !secondHalf && e.countItem(st -> st.is(need)) == 0) {
				if (!fetch(need, bp, order, origin, rot)) return false;
			}
			status = "Строит «" + bp.name + "»";
			if (!e.walkTo(wp, 4.5)) return false;
			if (need != Items.AIR && !secondHalf) {
				for (int i = 0; i < e.inventory.getContainerSize(); i++) {
					ItemStack st = e.inventory.getItem(i);
					if (st.is(need)) {
						st.shrink(1);
						break;
					}
				}
			}
			e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			level.setBlock(wp, want, 2 | 16);
			var snd = want.getSoundType();
			level.playSound(null, wp, snd.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, snd.getPitch());
			r.addXp(Skill.BUILDING, 1);
			current = -1;
			waitTicks = Math.max(2, (int)(10 / r.skillMul(Skill.BUILDING)));
			return false;
		}

		/** Принести со склада материалы на ближайшие блоки. */
		private boolean fetch(Item need, Blueprint bp, int[] order, BlockPos origin, int rot) {
			int inStock = Warehouse.count(level, s, need);
			if (inStock <= 0) {
				// попробовать заказать в цехе
				String key = "missing_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(need).getPath();
				boolean craftable = Crafting.craftable(level, need);
				List<Building> shops = s.ofType(BuildingType.WORKSHOP);
				if (craftable && !shops.isEmpty()) {
					// строитель сам идёт в цех и крафтит нужное из запасов склада
					Building shop = shops.get(0);
					status = "Крафтит в цехе: " + ru.survmine.core.Names.item(need);
					t.state = status;
					if (!e.walkTo(shop.center(), 3.0)) return false;
					if (++craftTimer < Math.max(15, (int)(40 / Math.max(0.2f, shop.efficiency)))) return false;
					craftTimer = 0;
					if (Crafting.craftOnce(level, s, need, 2)) {
						e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
						r.addXp(Skill.CRAFTING, 2);
						return false;
					}
					String miss = Crafting.describeMissing(level, s, need);
					if (!t.p.getBooleanOr(key, false)) {
						t.p.putBoolean(key, true);
						s.announce(level, "Стройке «" + bp.name + "» не хватает: " + ru.survmine.core.Names.item(need) + " — нет сырья (" + miss + "). Привезите на склад.", ChatFormatting.YELLOW);
					}
					t.state = "Нет сырья для: " + ru.survmine.core.Names.item(need);
				} else {
					if (!t.p.getBooleanOr(key, false)) {
						t.p.putBoolean(key, true);
						s.announce(level, "Стройке «" + bp.name + "» не хватает: " + ru.survmine.core.Names.item(need) + " ×" + countRemaining(need, bp, order, origin, rot)
							+ (craftable ? " (постройте производственный цех, чтобы его скрафтить)" : " — привезите на склад"), ChatFormatting.YELLOW);
					}
					t.state = "Не хватает: " + ru.survmine.core.Names.item(need);
				}
				status = "Ждёт материалы: " + ru.survmine.core.Names.item(need);
				waitTicks = 100;
				e.walkTo(home(), 4, 0.6);
				return false;
			}
			if (storage == null) storage = Warehouse.nearestStorage(level, s, e.blockPosition());
			if (storage == null) return false;
			status = "Берёт материалы: " + ru.survmine.core.Names.item(need);
			if (!e.walkTo(storage, 2.5)) return false;
			int want = Math.min(64, Math.max(1, countRemaining(need, bp, order, origin, rot)));
			for (ItemStack st : Warehouse.extract(level, s, x -> x.is(need), want)) e.giveOrDrop(st);
			storage = null;
			t.p.remove("missing_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(need).getPath());
			return true;
		}

		private int countRemaining(Item need, Blueprint bp, int[] order, BlockPos origin, int rot) {
			int c = 0;
			for (int i = Math.max(0, t.progress - 1); i < order.length; i++) {
				BlockState st = bp.palette.get(bp.data[order[i]]);
				if (st.getBlock().asItem() == need) c++;
			}
			if (need instanceof BlockItem bi && (bi.getBlock() instanceof DoorBlock || bi.getBlock() instanceof BedBlock)) c = (c + 1) / 2;
			return c;
		}
	}

	/** Крафт в производственном цехе. */
	public static final class Craft extends Exec {
		private final Task t;
		private int cycle;

		public Craft(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			ticks++;
			List<Building> ws = s.ofType(BuildingType.WORKSHOP);
			if (ws.isEmpty()) {
				t.state = "Нет производственного цеха";
				status = "Нужен производственный цех";
				return ticks > 200;
			}
			Building b = ws.get(0);
			Item it = Production.item(t.p.getStringOr("item", ""));
			if (it == Items.AIR) return true;
			if (t.progress >= t.goal || t.done) {
				t.done = true;
				return true;
			}
			if (!e.walkTo(b.center(), 3.0)) {
				status = "Идёт в цех";
				return false;
			}
			status = "Крафтит: " + ru.survmine.core.Names.item(it);
			int need = Math.max(30, (int)(80 / Math.max(0.2f, b.efficiency) / r.skillMul(Skill.CRAFTING)));
			if (++cycle >= need) {
				cycle = 0;
				if (Crafting.craftOnce(level, s, it, 2)) {
					t.progress++;
					r.addXp(Skill.CRAFTING, 3);
					e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
					t.state = "Изготовлено " + t.progress + "/" + t.goal;
					if (t.progress >= t.goal) {
						t.done = true;
						s.log("Цех изготовил: " + ru.survmine.core.Names.item(it) + " ×" + t.goal);
						return true;
					}
				} else {
					t.state = "Не хватает: " + Crafting.describeMissing(level, s, it);
					status = t.state;
					if (ticks > 2400 && t.progress == 0) return true;
				}
			}
			return false;
		}
	}

	public static final class Guard extends Exec {
		private final Task t;

		public Guard(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			ticks++;
			BlockPos p = BlockPos.of(t.p.getLongOr("pos", e.blockPosition().asLong()));
			status = "На посту";
			e.walkTo(p, 2.5, 0.9);
			if (ticks % 200 == 0) r.addXp(Skill.COMBAT, 1);
			return false;
		}
	}

	public static final class Follow extends Exec {
		private final Task t;

		public Follow(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			ticks++;
			ServerPlayer p = findPlayer(this, t.p.getStringOr("player", ""));
			if (p == null || p.level() != level || !p.isAlive()) {
				status = "Ждёт игрока";
				return false;
			}
			status = "Конвой: " + p.getName().getString();
			double d = e.distanceTo(p);
			if (d > 40 && p.onGround()) {
				BlockPos st = e.findStandable(p.blockPosition());
				if (st != null) e.teleportTo(st.getX() + 0.5, st.getY(), st.getZ() + 0.5);
			} else if (d > 4.5) {
				e.getNavigation().moveTo(p, d > 10 ? 1.25 : 1.0);
			} else {
				e.getNavigation().stop();
				e.getLookControl().setLookAt(p);
			}
			return false;
		}
	}

	/** Собрать лут из контейнеров поблизости. */
	public static final class Loot extends Exec {
		private final Task t;
		private BlockPos target;
		private final Set<Long> done = new HashSet<>();
		private int empty;

		public Loot(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			ticks++;
			if (e.inventoryFull()) {
				status = "Рюкзак полон";
				t.state = "Рюкзак полон";
				return true;
			}
			e.pickupEnabled = true;
			if (target == null) {
				int rad = t.p.getIntOr("radius", 12);
				BlockPos c = e.blockPosition();
				ServerPlayer p = findPlayer(this, t.p.getStringOr("player", ""));
				if (p != null && p.level() == level) c = p.blockPosition();
				double bd = Double.MAX_VALUE;
				for (BlockPos q : BlockPos.betweenClosed(c.offset(-rad, -6, -rad), c.offset(rad, 6, rad))) {
					if (done.contains(q.asLong())) continue;
					BlockEntity be = level.getBlockEntity(q);
					if (!(be instanceof Container ct) || be instanceof ru.survmine.block.TurretBlockEntity) continue;
					if (s.inTerritory(q)) continue;
					if (ct.isEmpty() && !(be instanceof net.minecraft.world.RandomizableContainer rc && rc.getLootTable() != null)) continue;
					double d = q.distSqr(e.blockPosition());
					if (d < bd) {
						bd = d;
						target = q.immutable();
					}
				}
				if (target == null) {
					t.state = "Лута больше нет";
					status = t.state;
					return true;
				}
			}
			status = "Обыскивает контейнер";
			if (!e.walkTo(target, 2.3, 1.1)) {
				if (ticks % 600 == 0) {
					done.add(target.asLong());
					target = null;
				}
				return false;
			}
			BlockEntity be = level.getBlockEntity(target);
			if (be instanceof net.minecraft.world.RandomizableContainer rc) rc.unpackLootTable(null);
			if (be instanceof Container ct) {
				for (int i = 0; i < ct.getContainerSize(); i++) {
					ItemStack st = ct.getItem(i);
					if (st.isEmpty()) continue;
					ItemStack rem = e.inventory.addItem(st.copy());
					ct.setItem(i, rem);
				}
				ct.setChanged();
			}
			level.playSound(null, target, net.minecraft.sounds.SoundEvents.BARREL_OPEN, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1f);
			r.addXp(Skill.GATHERING, 2);
			done.add(target.asLong());
			target = null;
			t.progress++;
			return false;
		}
	}

	public static final class Move extends Exec {
		private final Task t;
		private int waited;

		public Move(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			BlockPos p = BlockPos.of(t.p.getLongOr("pos", e.blockPosition().asLong()));
			status = "Идёт к точке";
			if (e.walkTo(p, 2.0, 1.0)) {
				status = "Ждёт на месте";
				waited++;
				int w = t.p.getIntOr("wait", 200);
				return w > 0 && waited >= w;
			}
			return false;
		}
	}

	/** Починка ворот и дверей со склада. */
	public static final class Repair extends Exec {
		private final Task t;
		private BlockPos target;
		private int cooldown;

		public Repair(SettlerEntity e, Resident r, Task t) {
			super(e, r);
			this.t = t;
		}

		@Override
		public boolean tick() {
			ticks++;
			if (target == null || !s.damage.containsKey(target.asLong())) {
				target = null;
				double bd = Double.MAX_VALUE;
				for (long l : s.damage.keySet()) {
					BlockPos p = BlockPos.of(l);
					double d = p.distSqr(e.blockPosition());
					if (d < bd) {
						bd = d;
						target = p;
					}
				}
				if (target == null) {
					t.state = "Всё цело";
					return true;
				}
			}
			BlockState st = level.getBlockState(target);
			if (!BlockDamage.breachable(st)) {
				s.damage.remove(target.asLong());
				target = null;
				return false;
			}
			boolean metal = st.getBlock() instanceof GateBlock g && g.material != GateMaterial.WOOD
				|| st.getBlock() instanceof ru.survmine.block.ReinforcedDoorBlock d && d.metal || st.is(Blocks.IRON_DOOR);
			Item mat = metal ? Items.IRON_INGOT : Items.OAK_PLANKS;
			java.util.function.Predicate<ItemStack> matP = metal ? x -> x.is(Items.IRON_INGOT) : x -> x.is(net.minecraft.tags.ItemTags.PLANKS);
			if (e.countItem(matP) == 0) {
				BlockPos sp = Warehouse.nearestStorage(level, s, e.blockPosition());
				if (sp == null || Warehouse.count(level, s, matP) == 0) {
					t.state = "Нет материалов: " + ru.survmine.core.Names.item(mat);
					status = t.state;
					return ticks > 1200;
				}
				status = "Берёт материалы для ремонта";
				if (e.walkTo(sp, 2.5)) for (ItemStack x : Warehouse.extract(level, s, matP, 16)) e.giveOrDrop(x);
				return false;
			}
			status = "Чинит ворота";
			if (!e.walkTo(target, 2.8)) return false;
			if (--cooldown > 0) return false;
			cooldown = 20;
			e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			for (int i = 0; i < e.inventory.getContainerSize(); i++) {
				ItemStack x = e.inventory.getItem(i);
				if (matP.test(x)) {
					x.shrink(1);
					break;
				}
			}
			BlockDamage.repair(level, target, metal ? 40 : 20);
			r.addXp(Skill.BUILDING, 1);
			return false;
		}
	}

	public static final class DepositTask extends Exec {
		private final Deposit d = new Deposit();

		public DepositTask(SettlerEntity e, Resident r, Task t) {
			super(e, r);
		}

		@Override
		public boolean tick() {
			return d.tick(this, true);
		}
	}

	public static final class Rest extends Exec {
		public Rest(SettlerEntity e, Resident r, Task t) {
			super(e, r);
		}

		@Override
		public boolean tick() {
			status = "Отдыхает";
			BlockPos h = r.bed != null ? r.bed : home();
			e.walkTo(h, 2.5, 0.6);
			return false;
		}
	}

	static boolean isPlayerNear(Exec x, Player p, double d) {
		return p.distanceToSqr(x.e) < d * d;
	}
}
