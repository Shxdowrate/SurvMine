package ru.survmine.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import ru.survmine.block.GateBlock;

/** Жители сами открывают модульные ворота на своём пути и закрывают их за собой. */
public class OpenGateGoal extends Goal {
	private final SettlerEntity e;
	private final List<BlockPos> opened = new ArrayList<>();
	private int closeTimer;

	public OpenGateGoal(SettlerEntity e) {
		this.e = e;
	}

	@Override
	public boolean canUse() {
		return !e.level().isClientSide() && (e.tickCount % 5 == 0 || !opened.isEmpty());
	}

	@Override
	public boolean canContinueToUse() {
		return false;
	}

	@Override
	public void start() {
		Path path = e.getNavigation().getPath();
		if (path != null && !path.isDone()) {
			int from = path.getNextNodeIndex();
			for (int i = from; i < Math.min(path.getNodeCount(), from + 3); i++) {
				BlockPos n = path.getNode(i).asBlockPos();
				for (BlockPos p : new BlockPos[]{n, n.above()}) {
					if (p.distSqr(e.blockPosition()) > 9) continue;
					var st = e.level().getBlockState(p);
					if (st.getBlock() instanceof GateBlock && !st.getValue(GateBlock.OPEN)) {
						GateBlock.toggle(e.level(), p, true);
						opened.add(p.immutable());
						closeTimer = 40;
					}
				}
			}
		}
		if (!opened.isEmpty() && --closeTimer <= 0) {
			boolean far = true;
			for (BlockPos p : opened) {
				if (p.distSqr(e.blockPosition()) < 9) far = false;
				for (Player pl : e.level().players()) if (pl.blockPosition().distSqr(p) < 16) far = false;
			}
			if (far) {
				for (BlockPos p : opened) if (GateBlock.isOpen(e.level(), p)) GateBlock.toggle(e.level(), p, false);
				opened.clear();
			} else {
				closeTimer = 20;
			}
		}
	}
}
