package ru.survmine.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import ru.survmine.net.Net;

/** Книга учёта: открывает компактную панель поселения (то же, что клавиша K). */
public class LedgerItem extends Item {
	public LedgerItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) Net.openPanel(sp, false);
		return InteractionResult.SUCCESS;
	}
}
