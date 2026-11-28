package ru.survmine.settlement;

import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Территория поселения: набор колонок (x,z), ограниченных забором. */
public class Territory {
	public final int minX, minZ, w, h;
	public final BitSet cells;
	public int count;

	public Territory(int minX, int minZ, int w, int h, BitSet cells) {
		this.minX = minX;
		this.minZ = minZ;
		this.w = w;
		this.h = h;
		this.cells = cells;
		this.count = cells.cardinality();
	}

	public boolean contains(int x, int z) {
		int lx = x - minX, lz = z - minZ;
		if (lx < 0 || lz < 0 || lx >= w || lz >= h) return false;
		return cells.get(lz * w + lx);
	}

	public boolean contains(BlockPos pos) {
		return contains(pos.getX(), pos.getZ());
	}

	public boolean containsNear(BlockPos pos, int margin) {
		for (int dx = -margin; dx <= margin; dx += Math.max(1, margin)) {
			for (int dz = -margin; dz <= margin; dz += Math.max(1, margin)) {
				if (contains(pos.getX() + dx, pos.getZ() + dz)) return true;
			}
		}
		return false;
	}

	public double centerX() {
		return minX + w / 2.0;
	}

	public double centerZ() {
		return minZ + h / 2.0;
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("x", minX);
		t.putInt("z", minZ);
		t.putInt("w", w);
		t.putInt("h", h);
		t.putLongArray("c", cells.toLongArray());
		return t;
	}

	public static Territory load(CompoundTag t) {
		return new Territory(t.getIntOr("x", 0), t.getIntOr("z", 0), t.getIntOr("w", 0), t.getIntOr("h", 0),
			BitSet.valueOf(t.getLongArray("c").orElse(new long[0])));
	}
}
