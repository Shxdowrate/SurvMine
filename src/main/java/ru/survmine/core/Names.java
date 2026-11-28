package ru.survmine.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/**
 * Имена предметов в серверных сообщениях. Сервер не знает русских названий ванильных предметов,
 * поэтому в строках используется метка ⟦id⟧, которую клиент (или чат) превращает в локализованное имя.
 */
public final class Names {
	private Names() {
	}

	public static final Pattern TOKEN = Pattern.compile("⟦([a-z0-9_.\\-]+:[a-z0-9_./\\-]+)⟧");

	public static String item(Item item) {
		return "⟦" + BuiltInRegistries.ITEM.getKey(item) + "⟧";
	}

	/** Строка с метками → компонент чата с переводимыми именами. */
	public static MutableComponent toComponent(String s) {
		MutableComponent out = Component.empty();
		Matcher m = TOKEN.matcher(s);
		int last = 0;
		while (m.find()) {
			if (m.start() > last) out.append(Component.literal(s.substring(last, m.start())));
			Identifier id = Identifier.tryParse(m.group(1));
			var it = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
			out.append(it == null ? Component.literal(m.group(1)) : Component.translatable(it.getDescriptionId()));
			last = m.end();
		}
		if (last < s.length()) out.append(Component.literal(s.substring(last)));
		return out;
	}
}
