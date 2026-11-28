package ru.survmine.menu;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.survmine.block.TurretBlock;
import ru.survmine.block.TurretBlockEntity;
import ru.survmine.core.ModItems;
import ru.survmine.core.ModMenus;
import ru.survmine.item.GunItem;

public class TurretMenu extends AbstractContainerMenu {
	public final Container container;
	public final TurretBlock.Kind kind;

	public TurretMenu(int id, Inventory inv, Integer kind) {
		this(id, inv, new SimpleContainer(TurretBlockEntity.SIZE), kind);
	}

	public TurretMenu(int id, Inventory inv, Container c, int kind) {
		super(ModMenus.TURRET, id);
		this.container = c;
		this.kind = TurretBlock.Kind.values()[Math.max(0, Math.min(2, kind))];
		c.startOpen(inv.player);
		// слот 0 — крупный слот слева, 1..9 — сетка 3x3
		addSlot(new Filtered(c, 0, 26, 35));
		for (int i = 0; i < 9; i++) addSlot(new Filtered(c, 1 + i, 62 + (i % 3) * 18, 17 + (i / 3) * 18));
		for (int r = 0; r < 3; r++)
			for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + r * 9 + 9, 8 + col * 18, 84 + r * 18));
		for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 142));
	}

	public static boolean allowed(TurretBlock.Kind kind, int slot, ItemStack st) {
		return switch (kind) {
			case SLOT -> slot == 0 ? st.getItem() instanceof GunItem : st.is(ModItems.PISTOL_AMMO) || st.is(ModItems.RIFLE_AMMO) || st.is(ModItems.SHOTGUN_SHELL);
			case MG -> st.is(ModItems.RIFLE_AMMO);
			case FLAME -> st.is(Items.COAL) || st.is(Items.CHARCOAL) || st.is(Items.BLAZE_ROD) || st.is(Items.COAL_BLOCK);
		};
	}

	private class Filtered extends Slot {
		Filtered(Container c, int idx, int x, int y) {
			super(c, idx, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack st) {
			return allowed(kind, getContainerSlot(), st);
		}

		@Override
		public int getMaxStackSize() {
			return kind == TurretBlock.Kind.SLOT && getContainerSlot() == 0 ? 1 : 64;
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack st = slot.getItem();
		ItemStack copy = st.copy();
		if (index < TurretBlockEntity.SIZE) {
			if (!moveItemStackTo(st, TurretBlockEntity.SIZE, slots.size(), true)) return ItemStack.EMPTY;
		} else {
			if (!moveItemStackTo(st, 0, TurretBlockEntity.SIZE, false)) return ItemStack.EMPTY;
		}
		if (st.isEmpty()) slot.set(ItemStack.EMPTY);
		else slot.setChanged();
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}
}
