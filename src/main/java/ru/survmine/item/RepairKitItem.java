package ru.survmine.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import ru.survmine.core.SMWorld;
import ru.survmine.settlement.BlockDamage;

/** Ремкомплект: чинит ворота и двери, повреждённые зомби. */
public class RepairKitItem extends Item {
	public RepairKitItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
		var st = sl.getBlockState(ctx.getClickedPos());
		if (!BlockDamage.breachable(st) || !SMWorld.isSettlementLevel(sl)) return InteractionResult.PASS;
		int fixed = BlockDamage.repair(sl, ctx.getClickedPos(), 80);
		if (ctx.getPlayer() != null) {
			ctx.getPlayer().sendOverlayMessage(Component.literal(fixed > 0 ? "Починено: +" + fixed + " прочности" : "Не требует ремонта"));
		}
		if (fixed > 0 && ctx.getPlayer() != null && !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}
}
