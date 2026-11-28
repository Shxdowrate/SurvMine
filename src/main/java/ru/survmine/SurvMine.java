package ru.survmine;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.survmine.cold.ColdSystem;
import ru.survmine.core.*;
import ru.survmine.net.Net;
import ru.survmine.settlement.SettlementTicker;
import ru.survmine.zombie.HordeManager;

public class SurvMine implements ModInitializer {
	public static final String MOD_ID = "survmine";
	public static final Logger LOGGER = LoggerFactory.getLogger("SurvMine");

	@Nullable
	private static MinecraftServer server;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Nullable
	public static MinecraftServer server() {
		return server;
	}

	@Override
	public void onInitialize() {
		ModSounds.init();
		ModComponents.init();
		ModBlocks.init();
		ModItems.init();
		ModEntities.init();
		ModBlockEntities.init();
		ModMenus.init();
		ModAttachments.init();
		ModTab.init();
		WorldTypes.init();
		Net.init();
		SettlementTicker.init();
		ColdSystem.init();
		HordeManager.init();
		ModCommands.init();

		ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			server = null;
			SMWorld.reset();
		});
		LOGGER.info("SurvMine загружен");
	}
}
