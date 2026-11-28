package ru.survmine.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;
import ru.survmine.SurvMine;
import ru.survmine.client.render.SettlerRenderer;
import ru.survmine.client.render.TurretRenderer;
import ru.survmine.client.screen.*;
import ru.survmine.core.ModBlockEntities;
import ru.survmine.core.ModEntities;
import ru.survmine.core.ModMenus;
import ru.survmine.core.SMWorld;
import ru.survmine.item.BlueprintToolItem;
import ru.survmine.net.Net;

public class SurvMineClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(SurvMine.id("main"));
	public static KeyMapping PANEL;
	public static KeyMapping RELOAD;

	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.SETTLER, SettlerRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.TURRET, TurretRenderer::new);
		MenuScreens.register(ModMenus.SETTLER, SettlerScreen::new);
		MenuScreens.register(ModMenus.TURRET, TurretScreen::new);

		PANEL = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.survmine.panel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY));
		RELOAD = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.survmine.reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));

		HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR, SurvMine.id("cold"), ColdHud::extract);

		ClientPlayNetworking.registerGlobalReceiver(Net.WorldInfo.TYPE, (p, ctx) -> SMWorld.clientActive = p.active());
		ClientPlayNetworking.registerGlobalReceiver(Net.Snapshot.TYPE, (p, ctx) -> {
			ClientState.set(p.data());
			openScreen(p.screen(), p.data().getCompoundOrEmpty("extra"));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
			SMWorld.clientActive = false;
			ClientState.set(new CompoundTag());
		});

		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private static void openScreen(String screen, CompoundTag extra) {
		Minecraft mc = Minecraft.getInstance();
		switch (screen) {
			case "tavern" -> {
				if (!(mc.screen instanceof TavernScreen)) mc.setScreen(new TavernScreen(null));
			}
			case "compact" -> {
				if (!(mc.screen instanceof CompactScreen)) mc.setScreen(new CompactScreen(null));
			}
			case "flag" -> {
				long pos = extra.getLongOr("pos", 0);
				if (ClientState.buildingAt(pos) != null && ClientState.buildingAt(pos).getStringOr("type", "").equals("TAVERN")) {
					mc.setScreen(new TavernScreen(null));
				} else {
					mc.setScreen(new FlagScreen(null, pos));
				}
			}
			case "dossier" -> mc.setScreen(new DossierScreen(null, extra.getStringOr("uuid", "")));
			case "blueprint" -> mc.setScreen(new BlueprintScreen(null, extra.getStringOr("hand", "MAIN_HAND"), extra.getCompoundOrEmpty("tool")));
			default -> {
			}
		}
	}

	private void tick(Minecraft mc) {
		if (mc.player == null) return;
		while (PANEL.consumeClick()) {
			if (mc.screen == null) SmScreen.send("open_panel", new CompoundTag());
		}
		while (RELOAD.consumeClick()) {
			if (mc.screen == null) SmScreen.send("reload");
		}
		// предпросмотр стройки: контур из частиц
		if (mc.player.tickCount % 8 == 0 && mc.level != null) {
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack st = mc.player.getItemInHand(hand);
				if (!(st.getItem() instanceof BlueprintToolItem)) continue;
				CompoundTag t = BlueprintToolItem.data(st);
				if (t.getBooleanOr("paste", false)) {
					int[] size = ClientState.blueprintSize(t.getStringOr("sel", ""));
					if (size == null || !(mc.hitResult instanceof BlockHitResult bh) || bh.getType() != HitResult.Type.BLOCK) continue;
					BlockPos o = bh.getBlockPos().relative(bh.getDirection());
					int rot = t.getIntOr("rot", 0);
					int sx = rot % 2 == 0 ? size[0] : size[2], sz = rot % 2 == 0 ? size[2] : size[0];
					outline(mc, o, o.offset(sx, size[1], sz), 0x40E0FF);
				} else if (t.contains("a") || t.contains("b")) {
					BlockPos a = BlockPos.of(t.getLongOr("a", t.getLongOr("b", 0))), b = BlockPos.of(t.getLongOr("b", t.getLongOr("a", 0)));
					BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
					BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1);
					outline(mc, min, max, 0xFFB040);
				}
				break;
			}
		}
	}

	private static void outline(Minecraft mc, BlockPos min, BlockPos max, int color) {
		var p = new DustParticleOptions(color, 0.8f);
		int dx = max.getX() - min.getX(), dy = max.getY() - min.getY(), dz = max.getZ() - min.getZ();
		int step = Math.max(1, Math.max(dx, Math.max(dy, dz)) / 16);
		for (int i = 0; i <= dx; i += step) for (int y : new int[]{0, dy}) for (int z : new int[]{0, dz})
			mc.level.addParticle(p, min.getX() + i, min.getY() + y, min.getZ() + z, 0, 0, 0);
		for (int i = 0; i <= dy; i += step) for (int x : new int[]{0, dx}) for (int z : new int[]{0, dz})
			mc.level.addParticle(p, min.getX() + x, min.getY() + i, min.getZ() + z, 0, 0, 0);
		for (int i = 0; i <= dz; i += step) for (int x : new int[]{0, dx}) for (int y : new int[]{0, dy})
			mc.level.addParticle(p, min.getX() + x, min.getY() + y, min.getZ() + i, 0, 0, 0);
	}
}
