package dev.skysurveyor.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;

import dev.skysurveyor.util.McCompat;

// vanilla's submitNameTag also draws through walls, so everything here is text of our own
final class NametagLook {
	private static final RenderStateDataKey<Look> LOOK = RenderStateDataKey.create(() -> "surveyor look");
	private static final float SCALE = 0.025f;
	// the distance vanilla puts between the name and the line under it
	private static final float LINE = 9 * 1.15f * SCALE;
	// just enough to lie over what's behind it, from far away too
	private static final float LAYER = 0.2f;

	private NametagLook() {
	}

	static void set(AvatarRenderState state, Look look) {
		state.setData(LOOK, Look.NONE.equals(look) ? null : look);
	}

	static void draw(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Look look = state.getData(LOOK);
		if (look == null || state.nameTag == null || state.nameTagAttachment == null) return;
		int name = state.scoreText == null ? 0 : 1;
		Pen pen = new Pen(state, pose, collector, camera);
		if (look.plate() != Plate.NONE) {
			// over the game's own name, which has its grey background on it, so the name goes on top again
			int width = Minecraft.getInstance().font.width(state.nameTag);
			pen.draw(PlateText.tag(look.plate(), width), width, name, LAYER, 0);
			pen.draw(state.nameTag, width, name, 2 * LAYER, 0);
		}
		if (look.title() != Title.NONE) {
			Component line = LiveCosmetics.line(look.title());
			float opacity = Minecraft.getInstance().gameRenderer.gameRenderState().optionsRenderState.getBackgroundOpacity(0.25f);
			pen.draw(line, Minecraft.getInstance().font.width(line), name + 1, 0, ARGB.color(opacity, 0xFF000000));
		}
	}

	private record Pen(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		void draw(Component text, int width, int line, float layer, int background) {
			int light = state.isDiscrete ? state.lightCoords : LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, 2);
			pose.pushPose();
			// Guard catches an error in here, and a pose left behind would crash the game after it
			try {
				pose.translate(state.nameTagAttachment.x, state.nameTagAttachment.y + 0.5 + line * LINE, state.nameTagAttachment.z);
				McCompat.rotate(pose, camera.orientation);
				pose.scale(SCALE, -SCALE, SCALE);
				pose.translate(0, 0, layer);
				collector.submitText(pose, -width / 2f, state.showExtraEars ? -10 : 0, text.getVisualOrderText(), false, Font.DisplayMode.NORMAL,
						light, state.isDiscrete ? 0x80FFFFFF : 0xFFFFFFFF, background, 0);
			} finally {
				pose.popPose();
			}
		}
	}
}
