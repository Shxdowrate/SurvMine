package ru.survmine.settlement;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Чертёж здания: скопированный объём блоков. */
public class Blueprint {
	public static final int MAX_SIZE = 40;
	public String name;
	public int sx, sy, sz;
	public final List<BlockState> palette = new ArrayList<>();
	public int[] data;
	public String author = "";

	public static Blueprint capture(ServerLevel level, String name, BlockPos a, BlockPos b) {
		Blueprint bp = new Blueprint();
		bp.name = name;
		int x0 = Math.min(a.getX(), b.getX()), y0 = Math.min(a.getY(), b.getY()), z0 = Math.min(a.getZ(), b.getZ());
		bp.sx = Math.abs(a.getX() - b.getX()) + 1;
		bp.sy = Math.abs(a.getY() - b.getY()) + 1;
		bp.sz = Math.abs(a.getZ() - b.getZ()) + 1;
		bp.data = new int[bp.sx * bp.sy * bp.sz];
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int y = 0; y < bp.sy; y++)
			for (int z = 0; z < bp.sz; z++)
				for (int x = 0; x < bp.sx; x++) {
					m.set(x0 + x, y0 + y, z0 + z);
					BlockState s = level.getBlockState(m);
					if (s.getBlock() instanceof ru.survmine.block.BuildingFlagBlock) s = Blocks.AIR.defaultBlockState();
					int idx = bp.palette.indexOf(s);
					if (idx < 0) {
						idx = bp.palette.size();
						bp.palette.add(s);
					}
					bp.data[bp.index(x, y, z)] = idx;
				}
		return bp;
	}

	public int index(int x, int y, int z) {
		return (y * sz + z) * sx + x;
	}

	public BlockState get(int x, int y, int z) {
		return palette.get(data[index(x, y, z)]);
	}

	public int volume() {
		return sx * sy * sz;
	}

	public int solidCount() {
		int c = 0;
		for (int v : data) if (!palette.get(v).isAir()) c++;
		return c;
	}

	public static Rotation rotation(int r) {
		return Rotation.values()[Math.floorMod(r, 4)];
	}

	/** Мировая позиция блока чертежа (x,y,z) при данном повороте и начале. */
	public BlockPos worldPos(BlockPos origin, int rot, int x, int y, int z) {
		int rx, rz;
		switch (Math.floorMod(rot, 4)) {
			case 1 -> { rx = sz - 1 - z; rz = x; }
			case 2 -> { rx = sx - 1 - x; rz = sz - 1 - z; }
			case 3 -> { rx = z; rz = sx - 1 - x; }
			default -> { rx = x; rz = z; }
		}
		return origin.offset(rx, y, rz);
	}

	public int rotatedSizeX(int rot) {
		return rot % 2 == 0 ? sx : sz;
	}

	public int rotatedSizeZ(int rot) {
		return rot % 2 == 0 ? sz : sx;
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putString("name", name);
		t.putString("author", author);
		t.putIntArray("size", new int[]{sx, sy, sz});
		ListTag p = new ListTag();
		for (BlockState s : palette) p.add(NbtUtils.writeBlockState(s));
		t.put("palette", p);
		t.putIntArray("data", data);
		return t;
	}

	public static Blueprint load(CompoundTag t, HolderGetter<Block> blocks) {
		Blueprint bp = new Blueprint();
		bp.name = t.getStringOr("name", "?");
		bp.author = t.getStringOr("author", "");
		int[] s = t.getIntArray("size").orElse(new int[]{1, 1, 1});
		bp.sx = s[0];
		bp.sy = s[1];
		bp.sz = s[2];
		ListTag p = t.getListOrEmpty("palette");
		for (int i = 0; i < p.size(); i++) bp.palette.add(NbtUtils.readBlockState(blocks, p.getCompoundOrEmpty(i)));
		if (bp.palette.isEmpty()) bp.palette.add(Blocks.AIR.defaultBlockState());
		bp.data = t.getIntArray("data").orElse(new int[bp.sx * bp.sy * bp.sz]);
		if (bp.data.length != bp.sx * bp.sy * bp.sz) bp.data = new int[bp.sx * bp.sy * bp.sz];
		return bp;
	}
}
