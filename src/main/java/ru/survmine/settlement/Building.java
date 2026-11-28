package ru.survmine.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Здание, отмеченное флагом. */
public class Building {
	public final int id;
	public BuildingType type;
	public final BlockPos flag;
	public BoundingBox box;
	public float efficiency;
	public List<String> notes = new ArrayList<>();
	public int beds;
	public boolean indoor;
	public String customName = "";

	public Building(int id, BuildingType type, BlockPos flag) {
		this.id = id;
		this.type = type;
		this.flag = flag;
		this.box = new BoundingBox(flag);
	}

	public String displayName() {
		return customName.isEmpty() ? type.title + " #" + id : customName;
	}

	public int maxWorkers() {
		if (!type.isWorkplace()) return 0;
		return Math.max(1, Math.round(type.baseWorkers * Math.max(0.5f, efficiency) + (indoor ? 0 : 0)));
	}

	public boolean contains(BlockPos p) {
		return box.isInside(p);
	}

	public BlockPos center() {
		return box.getCenter();
	}

	/** Пересканировать здание: найти внутренний объём и проверить требования. */
	public void rescan(ServerLevel level) {
		// 1) заливка воздуха от флага
		Set<BlockPos> inside = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		BlockPos start = flag;
		queue.add(start);
		inside.add(start);
		boolean leaked = false;
		final int LIMIT = 2500;
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				if (inside.contains(n) || level.isOutsideBuildHeight(n)) continue;
				if (Math.abs(n.getX() - flag.getX()) > 24 || Math.abs(n.getZ() - flag.getZ()) > 24 || Math.abs(n.getY() - flag.getY()) > 12) {
					leaked = true;
					break;
				}
				BlockState s = level.getBlockState(n);
				if (s.getCollisionShape(level, n).isEmpty() && !s.liquid()) {
					inside.add(n);
					queue.add(n);
					if (inside.size() > LIMIT) {
						leaked = true;
						break;
					}
				}
			}
			if (leaked) break;
		}
		if (leaked) {
			indoor = false;
			box = new BoundingBox(flag.getX() - 6, flag.getY() - 2, flag.getZ() - 6, flag.getX() + 6, flag.getY() + 4, flag.getZ() + 6);
		} else {
			indoor = true;
			int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
			for (BlockPos p : inside) {
				x0 = Math.min(x0, p.getX());
				y0 = Math.min(y0, p.getY());
				z0 = Math.min(z0, p.getZ());
				x1 = Math.max(x1, p.getX());
				y1 = Math.max(y1, p.getY());
				z1 = Math.max(z1, p.getZ());
			}
			box = new BoundingBox(x0 - 1, y0 - 1, z0 - 1, x1 + 1, y1 + 1, z1 + 1);
		}

		// 2) подсчёт блоков
		List<BlockState> states = new ArrayList<>();
		int light = 0;
		beds = 0;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = box.minX(); x <= box.maxX(); x++)
			for (int y = box.minY(); y <= box.maxY(); y++)
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					m.set(x, y, z);
					BlockState s = level.getBlockState(m);
					if (s.isAir()) continue;
					states.add(s);
					if (s.getLightEmission() > 7) light++;
					if (s.getBlock() instanceof net.minecraft.world.level.block.BedBlock
						&& s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD) beds++;
				}

		// 3) крыша — доля «воздушных» клеток с твёрдым блоком сверху
		int roofed = 0, sampled = 0;
		if (indoor) {
			for (BlockPos p : inside) {
				if (++sampled > 400) break;
				for (int dy = 1; dy <= 8; dy++) {
					BlockPos up = p.above(dy);
					if (!level.getBlockState(up).getCollisionShape(level, up).isEmpty()) {
						roofed++;
						break;
					}
				}
			}
		} else {
			for (int i = 0; i < 25; i++) {
				BlockPos p = flag.offset(i % 5 * 3 - 6, 1, i / 5 * 3 - 6);
				sampled++;
				if (!level.canSeeSky(p)) roofed++;
			}
		}
		float roofFrac = sampled == 0 ? 0 : roofed / (float)sampled;
		boolean underground = !level.canSeeSky(flag.above());

		float eff = 0;
		notes = new ArrayList<>();
		for (BuildingType.Req r : type.requirements) {
			float f;
			switch (r.kind()) {
				case ROOF -> f = roofFrac >= 0.9f ? 1 : roofFrac;
				case UNDERGROUND -> f = underground ? 1 : 0;
				case LIGHT -> f = Math.min(1f, light / (float)r.min());
				default -> {
					int c = 0;
					for (BlockState s : states) if (r.predicate().test(s)) c++;
					if (r.label().startsWith("Кровати") || r.label().startsWith("Кровать")) c = Math.max(c / 2, Math.min(c, 1));
					f = Math.min(1f, c / (float)r.min());
				}
			}
			eff += f * r.weight();
			notes.add((f >= 0.999f ? "§a✔ " : f > 0 ? "§e◐ " : "§c✘ ") + r.label());
		}
		efficiency = Math.max(0.05f, Math.min(1f, eff));
		if (!indoor && type != BuildingType.FARM && type != BuildingType.MINE) {
			notes.add("§7Помещение не замкнуто — учтена область 13×13 вокруг флага");
		}
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("id", id);
		t.putString("type", type.name());
		t.putLong("flag", flag.asLong());
		t.putIntArray("box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
		t.putFloat("eff", efficiency);
		t.putInt("beds", beds);
		t.putBoolean("indoor", indoor);
		t.putString("name", customName);
		ListTag n = new ListTag();
		for (String s : notes) n.add(StringTag.valueOf(s));
		t.put("notes", n);
		return t;
	}

	public static Building load(CompoundTag t) {
		Building b = new Building(t.getIntOr("id", 0), BuildingType.byName(t.getStringOr("type", "DWELLING")), BlockPos.of(t.getLongOr("flag", 0)));
		int[] a = t.getIntArray("box").orElse(null);
		if (a != null && a.length == 6) b.box = new BoundingBox(a[0], a[1], a[2], a[3], a[4], a[5]);
		b.efficiency = t.getFloatOr("eff", 0.1f);
		b.beds = t.getIntOr("beds", 0);
		b.indoor = t.getBooleanOr("indoor", false);
		b.customName = t.getStringOr("name", "");
		ListTag n = t.getListOrEmpty("notes");
		for (int i = 0; i < n.size(); i++) b.notes.add(n.getStringOr(i, ""));
		return b;
	}
}
