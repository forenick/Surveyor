package dev.skysurveyor.wear;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

// a still of a shape for the Locker, painted without the graphics card: that way another thread can do it,
// at exactly the size it's shown at
final class ShapePicture {
	// this many times finer in both directions, then brought back, else the edges have steps
	private static final int FINER = 3;
	private static final float VIEW = (float) Math.tan(Math.toRadians(11));
	private static final float ROOM = 1.16f;
	private static final double MOMENT = 0.4;
	private static final Vector3f SKY = new Vector3f(0.46f, 0.5f, 0.6f);
	private static final Vector3f FLOOR = new Vector3f(0.2f, 0.19f, 0.24f);
	private static final Vector3f LAMP = new Vector3f(0.92f, 0.87f, 0.78f);
	private static final float GLOW = 1.2f;
	private static final double GAMMA = 1 / 2.2;

	record Pixels(int width, int height, int[] argb) {
		// a place from 0 to 1
		int at(float u, float v) {
			return argb[Math.clamp((int) (v * height), 0, height - 1) * width + Math.clamp((int) (u * width), 0, width - 1)];
		}
	}

	// glow is null for a shape that has none
	record Model(Shape shape, Pixels colours, Pixels glow) {
	}

	private record Placed(Model model, Shape.Side side, Matrix4f place) {
	}

	private final int width;
	private final int height;
	private final float[] depth;
	// red, green, blue and how much is covered, the colours already times the cover
	private final float[] paint;
	private final Vector3f eye = new Vector3f();
	private final Vector3f right = new Vector3f();
	private final Vector3f up = new Vector3f();
	private final Vector3f ahead = new Vector3f();
	private final Vector3f lamp = new Vector3f();

	private ShapePicture(int width, int height) {
		this.width = width * FINER;
		this.height = height * FINER;
		depth = new float[this.width * this.height];
		Arrays.fill(depth, Float.POSITIVE_INFINITY);
		paint = new float[depth.length * 4];
	}

	// the models stand together in one place, yaw 0 looks at their front. degrees, argb out
	static int[] of(List<Model> models, float yaw, float pitch, int width, int height) {
		ShapePicture picture = new ShapePicture(width, height);
		picture.draw(models, (float) Math.toRadians(yaw), (float) Math.toRadians(pitch));
		return picture.smaller();
	}

	private void draw(List<Model> models, float yaw, float pitch) {
		Vector3f low = new Vector3f(Float.POSITIVE_INFINITY);
		Vector3f high = new Vector3f(Float.NEGATIVE_INFINITY);
		List<Placed> solid = new ArrayList<>();
		List<Placed> clear = new ArrayList<>();
		for (Model model : models) {
			Shape shape = model.shape();
			Matrix4f[] pose = shape.pose(MOMENT, 0);
			for (Matrix4f part : pose) part.scaleLocal(shape.scale);
			Vector3f[] bounds = shape.bounds(pose);
			low.min(bounds[0]);
			high.max(bounds[1]);
			for (int i = 0; i < pose.length; i++) {
				for (Shape.Side side : shape.parts.get(i).sides()) (side.clear() ? clear : solid).add(new Placed(model, side, pose[i]));
			}
		}
		look(low, high, yaw, pitch);
		for (Placed side : solid) side(side, false);
		// what you see through goes on top of the rest, the farthest first
		clear.sort(Comparator.comparingDouble(p -> -middle(p).distance(eye)));
		for (Placed side : clear) side(side, true);
	}

	private static Vector3f middle(Placed side) {
		float[] c = side.side().corners();
		return side.place().transformPosition(new Vector3f((c[0] + c[10]) / 2, (c[1] + c[11]) / 2, (c[2] + c[12]) / 2));
	}

	// far enough away that all of it is in the picture
	private void look(Vector3f low, Vector3f high, float yaw, float pitch) {
		Vector3f size = new Vector3f(high).sub(low);
		float across = (float) (Math.abs(Math.cos(yaw)) * size.x + Math.abs(Math.sin(yaw)) * size.z);
		float tall = (float) (Math.cos(pitch) * size.y + Math.sin(pitch) * Math.max(size.x, size.z));
		float away = Math.max(tall, across * height / width) / 2 / VIEW * ROOM + size.z / 2;
		ahead.set((float) (-Math.sin(yaw) * Math.cos(pitch)), (float) -Math.sin(pitch), (float) (-Math.cos(yaw) * Math.cos(pitch)));
		eye.set(low).add(high).mul(0.5f).sub(new Vector3f(ahead).mul(away));
		right.set(ahead).cross(0, 1, 0).normalize();
		up.set(right).cross(ahead);
		lamp.set(right).mul(-0.4f).add(new Vector3f(up).mul(0.8f)).sub(new Vector3f(ahead).mul(0.7f)).normalize();
	}

	private void side(Placed placed, boolean through) {
		float[] c = placed.side().corners();
		float[][] corners = new float[4][];
		for (int i = 0; i < 4; i++) {
			Vector3f at = placed.place().transformPosition(new Vector3f(c[i * 5], c[i * 5 + 1], c[i * 5 + 2])).sub(eye);
			float far = at.dot(ahead);
			float scale = height / 2f / VIEW / far;
			corners[i] = new float[] {width / 2f + at.dot(right) * scale, height / 2f - at.dot(up) * scale, 1 / far, c[i * 5 + 3] / far, c[i * 5 + 4] / far};
		}
		Vector3f normal = placed.place().transformDirection(new Vector3f(placed.side().normal())).normalize();
		if (middle(placed).sub(eye).dot(normal) > 0) {
			if (through) return;
			normal.negate();
		}
		float[] light = light(normal);
		// rounding at an edge would take a pixel of the side next to it in the picture
		float[] inside = {Math.min(c[3], c[13]) + 1e-4f, Math.max(c[3], c[13]) - 1e-4f, Math.min(c[4], c[14]) + 1e-4f, Math.max(c[4], c[14]) - 1e-4f};
		triangle(placed.model(), corners[0], corners[1], corners[2], inside, light, through);
		triangle(placed.model(), corners[0], corners[2], corners[3], inside, light, through);
	}

	private float[] light(Vector3f normal) {
		float high = normal.y * 0.5f + 0.5f;
		float lit = Math.max(0, normal.dot(lamp));
		float[] light = new float[3];
		for (int i = 0; i < 3; i++) {
			light[i] = (float) Math.pow(FLOOR.get(i) + (SKY.get(i) - FLOOR.get(i)) * high + LAMP.get(i) * lit, GAMMA);
		}
		return light;
	}

	private void triangle(Model model, float[] a, float[] b, float[] c, float[] inside, float[] light, boolean through) {
		float area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
		if (area == 0) return;
		int left = Math.max(0, (int) Math.min(a[0], Math.min(b[0], c[0])));
		int end = Math.min(width - 1, (int) Math.max(a[0], Math.max(b[0], c[0])));
		int top = Math.max(0, (int) Math.min(a[1], Math.min(b[1], c[1])));
		int under = Math.min(height - 1, (int) Math.max(a[1], Math.max(b[1], c[1])));
		for (int y = top; y <= under; y++) {
			for (int x = left; x <= end; x++) {
				float px = x + 0.5f;
				float py = y + 0.5f;
				float wb = ((px - a[0]) * (c[1] - a[1]) - (py - a[1]) * (c[0] - a[0])) / area;
				float wc = ((b[0] - a[0]) * (py - a[1]) - (b[1] - a[1]) * (px - a[0])) / area;
				float wa = 1 - wb - wc;
				if (wa < 0 || wb < 0 || wc < 0) continue;
				float near = wa * a[2] + wb * b[2] + wc * c[2];
				if (1 / near >= depth[y * width + x]) continue;
				float u = Math.clamp((wa * a[3] + wb * b[3] + wc * c[3]) / near, inside[0], inside[1]);
				float v = Math.clamp((wa * a[4] + wb * b[4] + wc * c[4]) / near, inside[2], inside[3]);
				dot(y * width + x, 1 / near, model, u, v, light, through);
			}
		}
	}

	private void dot(int at, float far, Model model, float u, float v, float[] light, boolean through) {
		int colour = model.colours().at(u, v);
		float cover = (colour >>> 24) / 255f;
		if (cover < 0.05f) return;
		float glow = model.glow() == null ? 0 : (model.glow().at(u, v) >>> 24) / 255f;
		// a side with see-through pixels can have solid ones too, and those do hide what's behind them
		if (!through || cover > 0.98f) {
			cover = 1;
			depth[at] = far;
		}
		for (int i = 0; i < 3; i++) {
			float lit = Math.min(1, (colour >> 16 - 8 * i & 0xFF) / 255f * (light[i] + (GLOW - light[i]) * glow));
			paint[at * 4 + i] = lit * cover + paint[at * 4 + i] * (1 - cover);
		}
		paint[at * 4 + 3] = cover + paint[at * 4 + 3] * (1 - cover);
	}

	private int[] smaller() {
		int wide = width / FINER;
		int[] out = new int[wide * (height / FINER)];
		for (int i = 0; i < out.length; i++) {
			float[] sum = new float[4];
			for (int j = 0; j < FINER * FINER; j++) {
				int from = (i / wide * FINER + j / FINER) * width + i % wide * FINER + j % FINER;
				for (int k = 0; k < 4; k++) sum[k] += paint[from * 4 + k];
			}
			if (sum[3] == 0) continue;
			int argb = Math.round(sum[3] / (FINER * FINER) * 255);
			for (int k = 0; k < 3; k++) argb = argb << 8 | Math.min(255, Math.round(sum[k] / sum[3] * 255));
			out[i] = argb;
		}
		return out;
	}
}
