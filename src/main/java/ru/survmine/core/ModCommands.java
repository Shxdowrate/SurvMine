package ru.survmine.core;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import ru.survmine.settlement.Settlement;
import ru.survmine.settlement.SettlementData;
import ru.survmine.settlement.SettlementTicker;
import ru.survmine.zombie.HordeManager;

/** /survmine — справка и отладочные команды. */
public final class ModCommands {
	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> dispatcher.register(Commands.literal("survmine")
			.executes(c -> {
				ServerLevel level = c.getSource().getServer().overworld();
				boolean active = SMWorld.isActive(c.getSource().getServer());
				Settlement s = SettlementData.of(level);
				c.getSource().sendSuccess(() -> Component.literal("§6SurvMine§r: механики " + (active ? "§aактивны" : "§cвыключены (обычный мир)")
					+ "§r\nПоселение: " + (s.founded ? "«" + s.name + "», день " + s.dayCount + ", жителей " + s.residents.size() + ", зданий " + s.buildings.size() : "не основано")
					+ "\nКлавиша K — компактная панель, ПКМ по флагу таверны — полная панель."), false);
				return 1;
			})
			.then(Commands.literal("horde").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
				ServerLevel level = c.getSource().getServer().overworld();
				int n = HordeManager.spawnGroup(level, SettlementData.of(level), 6);
				c.getSource().sendSuccess(() -> Component.literal("Призвано зомби: " + n), true);
				return n;
			}))
			.then(Commands.literal("applicant").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
				ServerLevel level = c.getSource().getServer().overworld();
				SettlementTicker.spawnApplicant(level, SettlementData.of(level), null);
				return 1;
			}))
			.then(Commands.literal("selftest").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
				ServerLevel level = c.getSource().getServer().overworld();
				String r = SelfTest.run(level, net.minecraft.core.BlockPos.containing(c.getSource().getPosition()));
				c.getSource().sendSuccess(() -> Component.literal(r), true);
				return 1;
			}))
			.then(Commands.literal("zombies").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
				SelfTest.zombies(c.getSource().getServer().overworld(), net.minecraft.core.BlockPos.containing(c.getSource().getPosition()), 5);
				return 1;
			}))
			.then(Commands.literal("report").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
				SelfTest.report(c.getSource().getServer().overworld());
				return 1;
			}))
			.then(Commands.literal("trader").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
				ServerLevel level = c.getSource().getServer().overworld();
				SettlementTicker.spawnTrader(level, SettlementData.of(level));
				return 1;
			}))));
	}
}
