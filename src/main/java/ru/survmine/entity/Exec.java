package ru.survmine.entity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import ru.survmine.item.GunItem;
import ru.survmine.settlement.*;

/** Исполнитель действия жителя (задача, потребность или безделье). */
public abstract class Exec {
	protected final SettlerEntity e;
	protected final ServerLevel level;
	protected final Settlement s;
	protected final Resident r;
	protected String status = "";
	protected int ticks;

	protected Exec(SettlerEntity e, Resident r) {
		this.e = e;
		this.level = e.serverLevel();
		this.s = SettlementData.of(level);
		this.r = r;
	}

	/** @return true, когда действие завершено. */
	public abstract boolean tick();

	public void stop() {
		e.getNavigation().stop();
		e.pickupEnabled = false;
		level.destroyBlockProgress(e.getId(), BlockPos.ZERO, -1);
	}

	public String status() {
		return status;
	}

	// ---------- общие помощники ----------

	protected BlockPos home() {
		Building t = s.tavern();
		if (t != null) return t.flag;
		return s.center;
	}

	/** Сдача вещей на склад; хранит своё состояние. */
	public static final class Deposit {
		@Nullable
		private BlockPos target;
		private int wait;

		/** @return true — всё сдано (или сдать некуда). */
		public boolean tick(Exec x, boolean keepGear) {
			if (target == null) {
				target = Warehouse.nearestStorage(x.level, x.s, x.e.blockPosition());
				if (target == null) {
					x.status = "Нет склада — некуда сдать вещи";
					return true;
				}
			}
			x.status = "Несёт вещи на склад";
			if (!x.e.walkTo(target, 2.5)) return false;
			if (++wait < 10) return false;
			boolean full = false;
			for (int i = 0; i < x.e.inventory.getContainerSize(); i++) {
				ItemStack st = x.e.inventory.getItem(i);
				if (st.isEmpty()) continue;
				if (keepGear && isGear(st)) continue;
				ItemStack rem = Warehouse.insert(x.level, x.s, st.copy());
				x.e.inventory.setItem(i, rem);
				if (!rem.isEmpty()) full = true;
			}
			if (full) x.s.log("Склад переполнен! " + x.r.name + " не смог(ла) всё сдать");
			target = null;
			wait = 0;
			return true;
		}
	}

	public static boolean isGear(ItemStack st) {
		return st.getItem() instanceof GunItem || st.is(ru.survmine.core.ModItems.PISTOL_AMMO) || st.is(ru.survmine.core.ModItems.RIFLE_AMMO)
			|| st.is(ru.survmine.core.ModItems.SHOTGUN_SHELL) || st.has(DataComponents.WEAPON) || st.has(DataComponents.TOOL) || st.has(DataComponents.FOOD)
			|| st.is(ru.survmine.core.ModItems.BANDAGE);
	}

	/** Ломание блока жителем с анимацией трещин. */
	public static final class Breaker {
		public BlockPos pos;
		private int progress;
		private int needed;

		public Breaker(BlockPos pos) {
			this.pos = pos;
		}

		public boolean tick(Exec x, float skillMul) {
			BlockState st = x.level.getBlockState(pos);
			if (st.isAir()) return true;
			if (needed == 0) {
				float hard = Math.max(0.2f, st.getDestroySpeed(x.level, pos));
				float speed = Math.max(1f, x.e.getMainHandItem().getDestroySpeed(st));
				needed = Math.max(8, (int)(hard * 30f / speed / skillMul));
			}
			x.e.getLookControl().setLookAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			if (progress % 6 == 0) x.e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			progress++;
			x.level.destroyBlockProgress(x.e.getId(), pos, Math.min(9, progress * 10 / needed));
			if (progress >= needed) {
				var be = x.level.getBlockEntity(pos);
				List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(st, x.level, pos, be, x.e, x.e.getMainHandItem());
				x.level.destroyBlockProgress(x.e.getId(), pos, -1);
				x.level.destroyBlock(pos, false, x.e);
				for (ItemStack d : drops) x.e.giveOrDrop(d);
				return true;
			}
			return false;
		}
	}
}
