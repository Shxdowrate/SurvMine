package ru.survmine.core;

import java.util.*;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import ru.survmine.SurvMine;
import ru.survmine.block.*;

public final class ModBlocks {
	public static final List<Block> ALL = new ArrayList<>();
	public static final Map<String, GateBlock> GATES = new LinkedHashMap<>();

	public static final BlockSetType STEEL_SET = BlockSetTypeBuilder.copyOf(BlockSetType.IRON).openableByHand(true)
		.doorOpenSound(SoundEvents.IRON_DOOR_OPEN).doorCloseSound(SoundEvents.IRON_DOOR_CLOSE).register(SurvMine.id("steel"));

	public static final BuildingFlagBlock BUILDING_FLAG = reg("building_flag", BuildingFlagBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.DESTROY));
	public static final PalisadeBlock PALISADE = reg("palisade", PalisadeBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f, 4f).sound(SoundType.WOOD).ignitedByLava());
	public static final BarbedWireBlock BARBED_WIRE = reg("barbed_wire", BarbedWireBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f).sound(SoundType.CHAIN).noOcclusion().noCollision());
	public static final TentBlock TENT = reg("tent", TentBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.8f).sound(SoundType.WOOL).noOcclusion());
	public static final HeaterBlock HEATER = reg("heater", HeaterBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3f).sound(SoundType.METAL).noOcclusion()
			.lightLevel(s -> s.getValue(HeaterBlock.LIT) ? 12 : 0));
	public static final ReinforcedDoorBlock REINFORCED_WOODEN_DOOR = regDoor("reinforced_wooden_door",
		p -> new ReinforcedDoorBlock(BlockSetType.OAK, 110, false, p),
		BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(4f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.DESTROY));
	public static final ReinforcedDoorBlock STEEL_DOOR = regDoor("steel_door",
		p -> new ReinforcedDoorBlock(STEEL_SET, 320, true, p),
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6f).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY));
	public static final TurretBlock TURRET_SLOT = reg("turret_slot", p -> new TurretBlock(TurretBlock.Kind.SLOT, p), turretProps());
	public static final TurretBlock TURRET_MG = reg("turret_mg", p -> new TurretBlock(TurretBlock.Kind.MG, p), turretProps());
	public static final TurretBlock TURRET_FLAME = reg("turret_flame", p -> new TurretBlock(TurretBlock.Kind.FLAME, p), turretProps());

	static {
		for (GateType t : GateType.values()) {
			for (GateMaterial m : GateMaterial.values()) {
				String name = "gate_" + t.id + "_" + m.id;
				BlockBehaviour.Properties p = BlockBehaviour.Properties.of()
					.mapColor(m == GateMaterial.WOOD ? MapColor.WOOD : MapColor.METAL)
					.strength(m.hardness, m.hardness * 2)
					.sound(m == GateMaterial.WOOD ? SoundType.WOOD : SoundType.METAL)
					.noOcclusion()
					.pushReaction(PushReaction.BLOCK);
				GATES.put(name, reg(name, props -> new GateBlock(t, m, props), p));
			}
		}
	}

	private static BlockBehaviour.Properties turretProps() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 8f).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops();
	}

	private static <T extends Block> T reg(String name, Function<BlockBehaviour.Properties, T> f, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, SurvMine.id(name));
		T block = f.apply(props.setId(key));
		Registry.register(BuiltInRegistries.BLOCK, key, block);
		ResourceKey<Item> ik = ResourceKey.create(Registries.ITEM, SurvMine.id(name));
		Registry.register(BuiltInRegistries.ITEM, ik, new BlockItem(block, new Item.Properties().setId(ik).useBlockDescriptionPrefix()));
		ALL.add(block);
		return block;
	}

	private static <T extends Block> T regDoor(String name, Function<BlockBehaviour.Properties, T> f, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, SurvMine.id(name));
		T block = f.apply(props.setId(key));
		Registry.register(BuiltInRegistries.BLOCK, key, block);
		ResourceKey<Item> ik = ResourceKey.create(Registries.ITEM, SurvMine.id(name));
		Registry.register(BuiltInRegistries.ITEM, ik, new DoubleHighBlockItem(block, new Item.Properties().setId(ik).useBlockDescriptionPrefix()));
		ALL.add(block);
		return block;
	}

	public static void init() {
	}
}
