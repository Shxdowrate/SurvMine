package ru.survmine.client.render;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import ru.survmine.SurvMine;
import ru.survmine.entity.SettlerEntity;

/** Житель: модель игрока со своими скинами. */
public class SettlerRenderer extends HumanoidMobRenderer<SettlerEntity, AvatarRenderState, PlayerModel> {
	public static class State extends AvatarRenderState {
		public int skinIndex;
	}

	private static final Identifier[] SKINS = new Identifier[11];

	static {
		for (int i = 0; i < SKINS.length; i++) SKINS[i] = SurvMine.id("textures/entity/settler/skin_" + i + ".png");
	}

	public SettlerRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new PlayerModel(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		this.addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, ctx.getModelSet(), part -> new PlayerModel(part, false)),
			ctx.getEquipmentRenderer()));
	}

	@Override
	public AvatarRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SettlerEntity e, AvatarRenderState s, float pt) {
		super.extractRenderState(e, s, pt);
		if (s instanceof State st) st.skinIndex = e.skin();
		s.showCape = false;
	}

	@Override
	public Identifier getTextureLocation(AvatarRenderState s) {
		return SKINS[Math.floorMod(s instanceof State st ? st.skinIndex : 0, SKINS.length)];
	}
}
