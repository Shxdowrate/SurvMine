package ru.survmine.core;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import ru.survmine.SurvMine;

public final class ModTab {
	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, SurvMine.id("main"),
		FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.survmine.main"))
			.icon(() -> new ItemStack(ModBlocks.BUILDING_FLAG))
			.displayItems((params, out) -> {
				out.accept(ModBlocks.BUILDING_FLAG);
				out.accept(ModItems.SETTLEMENT_LEDGER);
				out.accept(ModItems.BLUEPRINT_TOOL);
				ModBlocks.GATES.values().forEach(out::accept);
				out.accept(ModBlocks.REINFORCED_WOODEN_DOOR);
				out.accept(ModBlocks.STEEL_DOOR);
				out.accept(ModBlocks.PALISADE);
				out.accept(ModBlocks.BARBED_WIRE);
				out.accept(ModBlocks.TURRET_SLOT);
				out.accept(ModBlocks.TURRET_MG);
				out.accept(ModBlocks.TURRET_FLAME);
				out.accept(ModBlocks.HEATER);
				out.accept(ModBlocks.TENT);
				for (var it : ModItems.ALL) {
					if (it == ModItems.SETTLEMENT_LEDGER || it == ModItems.BLUEPRINT_TOOL) continue;
					out.accept(it);
				}
				out.accept(ModEntities.SETTLER_EGG);
			})
			.build());

	public static void init() {
	}
}
