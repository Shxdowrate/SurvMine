package ru.survmine.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.jetbrains.annotations.Nullable;

/** Последний снимок поселения, присланный сервером. */
public final class ClientState {
	private ClientState() {
	}

	public static CompoundTag snap = new CompoundTag();
	public static long version;

	public static void set(CompoundTag t) {
		snap = (CompoundTag)localize(t);
		version++;
	}

	/** Заменяет метки ⟦id⟧ на локализованные названия предметов. */
	public static String loc(String s) {
		if (s.indexOf('⟦') < 0) return s;
		java.util.regex.Matcher m = ru.survmine.core.Names.TOKEN.matcher(s);
		StringBuilder sb = new StringBuilder();
		while (m.find()) {
			net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(m.group(1));
			var it = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).orElse(null);
			String name = it == null ? m.group(1) : new net.minecraft.world.item.ItemStack(it).getHoverName().getString();
			m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(name));
		}
		m.appendTail(sb);
		return sb.toString();
	}

	private static net.minecraft.nbt.Tag localize(net.minecraft.nbt.Tag t) {
		if (t instanceof net.minecraft.nbt.StringTag st) return net.minecraft.nbt.StringTag.valueOf(loc(st.value()));
		if (t instanceof CompoundTag c) {
			CompoundTag out = new CompoundTag();
			for (String k : c.keySet()) out.put(k, localize(c.get(k)));
			return out;
		}
		if (t instanceof ListTag l) {
			ListTag out = new ListTag();
			for (int i = 0; i < l.size(); i++) out.add(localize(l.get(i)));
			return out;
		}
		return t;
	}

	public static List<CompoundTag> list(String key) {
		List<CompoundTag> out = new ArrayList<>();
		ListTag l = snap.getListOrEmpty(key);
		for (int i = 0; i < l.size(); i++) out.add(l.getCompoundOrEmpty(i));
		return out;
	}

	public static List<String> strings(CompoundTag t, String key) {
		List<String> out = new ArrayList<>();
		ListTag l = t.getListOrEmpty(key);
		for (int i = 0; i < l.size(); i++) out.add(l.getStringOr(i, ""));
		return out;
	}

	@Nullable
	public static CompoundTag resident(String uuid) {
		for (CompoundTag t : list("residents")) if (t.getStringOr("id", "").equals(uuid)) return t;
		for (CompoundTag t : list("applicants")) if (t.getStringOr("id", "").equals(uuid)) return t;
		return null;
	}

	@Nullable
	public static CompoundTag building(int id) {
		for (CompoundTag t : list("buildings")) if (t.getIntOr("id", -1) == id) return t;
		return null;
	}

	@Nullable
	public static CompoundTag buildingAt(long flag) {
		for (CompoundTag t : list("buildings")) if (t.getLongOr("flag", 0) == flag) return t;
		return null;
	}

	@Nullable
	public static int[] blueprintSize(String name) {
		for (CompoundTag t : list("blueprints")) if (t.getStringOr("name", "").equals(name)) return t.getIntArray("size").orElse(null);
		return null;
	}
}
