package ru.survmine.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import ru.survmine.block.TurretBlock;
import ru.survmine.block.TurretBlockEntity;
import ru.survmine.core.ModItems;

/** Голова турели поворачивается к цели. */
public class TurretRenderer implements BlockEntityRenderer<TurretBlockEntity, TurretRenderer.State> {
	public static class State extends BlockEntityRenderState {
		public final ItemStackRenderState head = new ItemStackRenderState();
		public final ItemStackRenderState gun = new ItemStackRenderState();
		public float yaw, pitch;
	}

	private final ItemModelResolver items;

	public TurretRenderer(BlockEntityRendererProvider.Context ctx) {
		this.items = ctx.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TurretBlockEntity be, State s, float pt, Vec3 cam, @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(be, s, pt, cam, crumbling);
		TurretBlock.Kind kind = be.kind();
		ItemStack head = new ItemStack(switch (kind) {
			case SLOT -> ModItems.TURRET_HEAD_SLOT;
			case MG -> ModItems.TURRET_HEAD_MG;
			case FLAME -> ModItems.TURRET_HEAD_FLAME;
		});
		items.updateForTopItem(s.head, head, ItemDisplayContext.FIXED, be.getLevel(), null, 0);
		ItemStack gun = kind == TurretBlock.Kind.SLOT ? be.getItem(0) : ItemStack.EMPTY;
		items.updateForTopItem(s.gun, gun, ItemDisplayContext.FIXED, be.getLevel(), null, 1);
		// плавный поворот к цели
		float targetYaw = be.clientYaw, targetPitch = 0;
		if (be.getLevel() != null && be.targetId >= 0) {
			Entity t = be.getLevel().getEntity(be.targetId);
			if (t != null) {
				Vec3 d = t.getBoundingBox().getCenter().subtract(be.head());
				targetYaw = (float)(Mth.atan2(d.x, d.z) * Mth.RAD_TO_DEG);
				targetPitch = (float)(-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
			}
		} else if (be.getLevel() != null) {
			targetYaw = be.clientYaw + 0.3f; // медленное «сканирование»
		}
		be.clientYaw = Mth.approachDegrees(be.clientYaw, targetYaw, 12f);
		be.clientPitch = Mth.approach(be.clientPitch, targetPitch, 6f);
		s.yaw = be.clientYaw;
		s.pitch = be.clientPitch;
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5f, 0.78f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(s.yaw));
		pose.mulPose(Axis.XP.rotationDegrees(s.pitch));
		pose.pushPose();
		pose.scale(1.0f, 1.0f, 1.0f);
		s.head.submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		if (!s.gun.isEmpty()) {
			pose.pushPose();
			pose.translate(0, 0.12f, 0.15f);
			pose.mulPose(Axis.YP.rotationDegrees(-90));
			pose.scale(0.8f, 0.8f, 0.8f);
			s.gun.submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
		pose.popPose();
	}
}
