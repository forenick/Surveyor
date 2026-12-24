package dev.skysurveyor.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Util;

import dev.skysurveyor.cosmetics.art.Drawing;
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

	static void draw(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, PlatePictures pictures) {
		Look look = state.getData(LOOK);
		if (look == null || state.nameTag == null || state.nameTagAttachment == null) return;
		int name = state.scoreText == null ? 0 : 1;
		Pen pen = new Pen(state, pose, collector, camera);
		Font font = Minecraft.getInstance().font;
		boolean picture = false;
		if (look.plate() != Plate.NONE) {
			// over the game's own name, which has its grey background on it, so the name goes on top again
			int width = font.width(state.nameTag);
			picture = look.plate().drawing != null && pen.picture(look.plate().drawing, pictures, width, name);
			if (!picture) pen.draw(PlateText.tag(look.plate(), width), width, name, LAYER, 0);
			pen.draw(state.nameTag, width, name, 2 * LAYER, 0);
			// what hangs down from the plate would be over the line under the name
			if (picture && state.scoreText != null) pen.draw(state.scoreText, font.width(state.scoreText), 0, 2 * LAYER, 0);
		}
		if (look.title() != Title.NONE) {
			Component line = LiveCosmetics.line(look.title());
			float opacity = Minecraft.getInstance().gameRenderer.gameRenderState().optionsRenderState.getBackgroundOpacity(0.25f);
			float up = picture ? look.plate().above() * SCALE / LINE : 0;
			pen.draw(line, font.width(line), name + 1 + up, picture ? 2 * LAYER : 0, ARGB.color(opacity, 0xFF000000));
		}
	}

	private record Pen(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		private int light() {
			return state.isDiscrete ? state.lightCoords : LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, 2);
		}

		private int colour() {
			return state.isDiscrete ? 0x80FFFFFF : 0xFFFFFFFF;
		}

		private int top() {
			return state.showExtraEars ? -10 : 0;
		}

		void draw(Component text, int width, float line, float layer, int background) {
			// text over a plate has smooth edges in some fonts, so the plate has to be there first
			at(line, layer, () -> collector.order(layer > LAYER ? 2 : 0).submitText(pose, -width / 2f, top(), text.getVisualOrderText(), false,
					Font.DisplayMode.NORMAL, light(), colour(), background, 0));
		}

		// false while it's still being drawn
		boolean picture(Drawing drawing, PlatePictures pictures, int width, int line) {
			long now = Util.getMillis();
			PlatePictures.Picture picture = pictures.get(drawing, width - 1 + 2 * PlateText.TAG_ROOM, now);
			if (picture == null) return false;
			int frame = Drawing.frame(now);
			float wide = Drawing.wide(picture.width());
			float left = (-1 - wide) / 2;
			float top = top() - 1 - Drawing.ABOVE;
			float u = Drawing.left(picture.width(), frame) / (float) Drawing.sheetWide(picture.width());
			float v = Drawing.top(frame) / (float) Drawing.sheetHigh();
			float u1 = u + wide * Drawing.DETAIL / Drawing.sheetWide(picture.width());
			float v1 = v + Drawing.HIGH * Drawing.DETAIL / (float) Drawing.sheetHigh();
			int light = light();
			int colour = colour();
			at(line, LAYER, () -> collector.order(1).submitCustomGeometry(pose, RenderTypes.text(picture.texture()), (at, out) -> {
				out.addVertex(at, left, top, 0).setColor(colour).setUv(u, v).setLight(light);
				out.addVertex(at, left, top + Drawing.HIGH, 0).setColor(colour).setUv(u, v1).setLight(light);
				out.addVertex(at, left + wide, top + Drawing.HIGH, 0).setColor(colour).setUv(u1, v1).setLight(light);
				out.addVertex(at, left + wide, top, 0).setColor(colour).setUv(u1, v).setLight(light);
			}));
			return true;
		}

		private void at(float line, float layer, Runnable draw) {
			pose.pushPose();
			// Guard catches an error in here, and a pose left behind would crash the game after it
			try {
				pose.translate(state.nameTagAttachment.x, state.nameTagAttachment.y + 0.5 + line * LINE, state.nameTagAttachment.z);
				McCompat.rotate(pose, camera.orientation);
				pose.scale(SCALE, -SCALE, SCALE);
				pose.translate(0, 0, layer);
				draw.run();
			} finally {
				pose.popPose();
			}
		}
	}
}
