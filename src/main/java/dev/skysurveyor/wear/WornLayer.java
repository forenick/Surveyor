package dev.skysurveyor.wear;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

import dev.skysurveyor.util.Guard;

// the hat and what's on the back, they move with the head and the body
final class WornLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	// the shapes fit a bare skin. a helmet or a head item sticks out further, a chestplate a bit less than a pixel
	private static final float OVER_HELMET = 1.12f;
	private static final float OVER_CHESTPLATE = 0.75f / 16;

	private final LiveWear wear;

	WornLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, LiveWear wear) {
		super(parent);
		this.wear = wear;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		Outfit outfit = LiveWear.worn(state);
		if (outfit == null) return;
		Guard.run("hat draw", () -> hat(outfit, pose, collector, light, state));
		Guard.run("back item draw", () -> back(outfit, pose, collector, light, state));
	}

	private void hat(Outfit outfit, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
		pose.pushPose();
		try {
			getParentModel().root().translateAndRotate(pose);
			getParentModel().translateToHead(pose);
			boolean helmet = !state.headEquipment.isEmpty() || !state.headItem.isEmpty() || state.wornHeadType != null;
			if (helmet) pose.scale(OVER_HELMET, OVER_HELMET, OVER_HELMET);
			draw(outfit.hat(), outfit.gem(), pose, collector, light, state);
		} finally {
			pose.popPose();
		}
	}

	private void back(Outfit outfit, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
		pose.pushPose();
		try {
			getParentModel().root().translateAndRotate(pose);
			getParentModel().body.translateAndRotate(pose);
			if (!state.chestEquipment.isEmpty()) pose.translate(0, 0, OVER_CHESTPLATE);
			draw(outfit.back(), outfit.gem(), pose, collector, light, state);
		} finally {
			pose.popPose();
		}
	}

	private void draw(Wearable wearable, Gem gem, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
		Shape shape = wear.shape(wearable);
		if (shape == null) return;
		// the game's models have y down and the front at -z
		float pixel = shape.scale / 16;
		pose.scale(pixel, -pixel, -pixel);
		ShapeDraw.draw(shape, wearable.picture(gem), shape.pose(state.ageInTicks / 20.0), pose, collector, light);
	}
}
