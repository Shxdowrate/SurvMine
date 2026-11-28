package ru.survmine.menu;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;
import org.jetbrains.annotations.Nullable;
import ru.survmine.core.ModMenus;
import ru.survmine.entity.SettlerEntity;

/** Инвентарь и снаряжение жителя. */
public class SettlerMenu extends AbstractContainerMenu {
	public static final EquipmentSlot[] EQUIP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
	public final int entityId;
	@Nullable
	public final SettlerEntity settler;
	private final Container inv;
	private final Container equip;

	public SettlerMenu(int id, Inventory playerInv, Integer entityId) {
		this(id, playerInv, entityId, resolve(playerInv.player, entityId));
	}

	@Nullable
	private static SettlerEntity resolve(Player p, int id) {
		Entity e = p.level().getEntity(id);
		return e instanceof SettlerEntity s ? s : null;
	}

	public SettlerMenu(int id, Inventory playerInv, int entityId, @Nullable SettlerEntity settler) {
		super(ModMenus.SETTLER, id);
		this.entityId = entityId;
		this.settler = settler;
		this.inv = settler != null ? settler.inventory : new SimpleContainer(18);
		this.equip = settler != null ? new EquipContainer(settler) : new SimpleContainer(6);
		// снаряжение: колонка слева
		for (int i = 0; i < 4; i++) addSlot(new EquipSlot(equip, i, 8, 18 + i * 18, EQUIP[i]));
		addSlot(new EquipSlot(equip, 4, 30, 72, EQUIP[4]));
		addSlot(new EquipSlot(equip, 5, 30, 54, EQUIP[5]));
		// рюкзак 2x9
		for (int r = 0; r < 2; r++)
			for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9, 8 + c * 18, 100 + r * 18));
		for (int r = 0; r < 3; r++)
			for (int c = 0; c < 9; c++) addSlot(new Slot(playerInv, c + r * 9 + 9, 8 + c * 18, 148 + r * 18));
		for (int c = 0; c < 9; c++) addSlot(new Slot(playerInv, c, 8 + c * 18, 206));
	}

	private static class EquipContainer extends SimpleContainer {
		private final SettlerEntity s;

		EquipContainer(SettlerEntity s) {
			super(6);
			this.s = s;
		}

		@Override
		public ItemStack getItem(int slot) {
			return s.getItemBySlot(EQUIP[slot]);
		}

		@Override
		public void setItem(int slot, ItemStack st) {
			s.setItemSlot(EQUIP[slot], st);
		}

		@Override
		public ItemStack removeItem(int slot, int count) {
			ItemStack cur = s.getItemBySlot(EQUIP[slot]);
			ItemStack out = cur.split(count);
			s.setItemSlot(EQUIP[slot], cur.isEmpty() ? ItemStack.EMPTY : cur);
			return out;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			ItemStack cur = s.getItemBySlot(EQUIP[slot]);
			s.setItemSlot(EQUIP[slot], ItemStack.EMPTY);
			return cur;
		}

		@Override
		public boolean isEmpty() {
			for (EquipmentSlot e : EQUIP) if (!s.getItemBySlot(e).isEmpty()) return false;
			return true;
		}
	}

	private static class EquipSlot extends Slot {
		private final EquipmentSlot type;

		EquipSlot(Container c, int idx, int x, int y, EquipmentSlot type) {
			super(c, idx, x, y);
			this.type = type;
		}

		@Override
		public boolean mayPlace(ItemStack st) {
			if (type == EquipmentSlot.MAINHAND || type == EquipmentSlot.OFFHAND) return true;
			Equippable eq = st.get(DataComponents.EQUIPPABLE);
			return eq != null && eq.slot() == type;
		}

		@Override
		public int getMaxStackSize() {
			return type.isArmor() ? 1 : 64;
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack st = slot.getItem();
		ItemStack copy = st.copy();
		int own = 6 + 18;
		if (index < own) {
			if (!moveItemStackTo(st, own, slots.size(), true)) return ItemStack.EMPTY;
		} else {
			if (!moveItemStackTo(st, 0, own, false)) return ItemStack.EMPTY;
		}
		if (st.isEmpty()) slot.set(ItemStack.EMPTY);
		else slot.setChanged();
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return settler != null && settler.isAlive() && settler.distanceToSqr(player) < 100 || settler == null && player.level().isClientSide();
	}
}
