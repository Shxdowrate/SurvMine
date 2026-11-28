package ru.survmine.settlement;

import com.mojang.serialization.Codec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import ru.survmine.SurvMine;

/** Сохранение поселения в мире. */
public class SettlementData extends SavedData {
	public static final Codec<SettlementData> CODEC = CompoundTag.CODEC.xmap(SettlementData::fromTag, SettlementData::toTag);
	public static final SavedDataType<SettlementData> TYPE = new SavedDataType<>(SurvMine.id("settlement"), SettlementData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	public final Settlement settlement = new Settlement();

	public SettlementData() {
	}

	private static SettlementData fromTag(CompoundTag tag) {
		SettlementData d = new SettlementData();
		try {
			d.settlement.load(tag, BuiltInRegistries.BLOCK);
		} catch (Exception e) {
			SurvMine.LOGGER.error("Не удалось загрузить поселение", e);
		}
		return d;
	}

	private CompoundTag toTag() {
		return settlement.save();
	}

	public static SettlementData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public static Settlement of(ServerLevel level) {
		return get(level.getServer()).settlement;
	}

	public static Settlement of(MinecraftServer server) {
		return get(server).settlement;
	}

	public static void dirty(MinecraftServer server) {
		get(server).setDirty();
	}
}
