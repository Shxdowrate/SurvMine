package ru.survmine.block;

import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/** Укреплённая дверь: держит больше ударов зомби. */
public class ReinforcedDoorBlock extends DoorBlock {
	public final int hp;
	public final boolean metal;

	public ReinforcedDoorBlock(BlockSetType type, int hp, boolean metal, Properties props) {
		super(type, props);
		this.hp = hp;
		this.metal = metal;
	}
}
