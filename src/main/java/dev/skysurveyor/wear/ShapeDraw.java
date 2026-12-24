package dev.skysurveyor.wear;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

// the shape three times at most: its solid sides, the ones you see through, and what glows on top of both
final class ShapeDraw {
	private ShapeDraw() {
	}

	static void draw(Shape shape, String picture, double seconds, float walk, PoseStack pose, SubmitNodeCollector collector, int light) {
		Matrix4f[] parts = shape.pose(seconds, walk);
		Identifier texture = texture(picture);
		collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (at, buffer) -> sides(shape, parts, Sides.SOLID, at, buffer, light));
		if (shape.clear) {
			collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(texture), (at, buffer) -> sides(shape, parts, Sides.CLEAR, at, buffer, light));
		}
		if (shape.glows) {
			collector.submitCustomGeometry(pose, RenderTypes.eyes(texture(picture + "_glow")),
					(at, buffer) -> sides(shape, parts, Sides.GLOWING, at, buffer, LightCoordsUtil.FULL_BRIGHT));
		}
	}

	private static Identifier texture(String picture) {
		return Identifier.fromNamespaceAndPath("skysurveyor", "textures/cosmetic/" + picture + ".png");
	}

	private enum Sides {
		SOLID, CLEAR, GLOWING;

		boolean has(Shape.Side side) {
			return switch (this) {
				case SOLID -> !side.clear();
				case CLEAR -> side.clear();
				case GLOWING -> side.glows();
			};
		}
	}

	private static void sides(Shape shape, Matrix4f[] parts, Sides which, PoseStack.Pose at, VertexConsumer buffer, int light) {
		Vector3f point = new Vector3f();
		Vector3f normal = new Vector3f();
		for (int i = 0; i < parts.length; i++) {
			Matrix4f place = new Matrix4f(at.pose()).mul(parts[i]);
			Matrix3f turn = place.normal(new Matrix3f());
			for (Shape.Side side : shape.parts.get(i).sides()) {
				if (!which.has(side)) continue;
				turn.transform(side.normal(), normal).normalize();
				float[] c = side.corners();
				for (int v = 0; v < c.length; v += 5) {
					place.transformPosition(c[v], c[v + 1], c[v + 2], point);
					buffer.addVertex(point.x, point.y, point.z, -1, c[v + 3], c[v + 4], OverlayTexture.NO_OVERLAY, light, normal.x, normal.y, normal.z);
				}
			}
		}
	}
}
