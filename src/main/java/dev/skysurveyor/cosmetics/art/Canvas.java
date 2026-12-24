package dev.skysurveyor.cosmetics.art;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.skysurveyor.cosmetics.art.Shades.clamp;
import static dev.skysurveyor.cosmetics.art.Shades.length;
import static dev.skysurveyor.cosmetics.art.Shades.lerp;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.rgb;

// one moment of a plate. shapes are put down with the way they face, flush() lights all of them at once
// units are pixels of the game's text: 0, 0 is the plate's top left corner and the name is on rows 1 to 8
final class Canvas {
	// pictures have twice the pixels of the game's text
	static final int DETAIL = 2;
	static final int BESIDE = 36;
	static final int ABOVE = 22;
	static final int BELOW = 13;
	static final int ROWS = 10;
	static final int HIGH = (ROWS + ABOVE + BELOW) * DETAIL;

	// brighter than this behind the letters and a grey rank gets hard to read
	private static final double BEHIND_LETTERS = 0.026;
	private static final double[] SUN = unit(-0.52, -0.68, 0.52);
	private static final double[] HALFWAY = unit(SUN[0], SUN[1], SUN[2] + 1);

	interface Spot {
		void at(double x, double y, int pixel);
	}

	// how much lighter or darker, NaN for a hole. a tube gives along and across, a ball -1 to 1, the rest x and y
	interface Grain {
		double at(double a, double b);
	}

	interface Pick {
		Ramp at(double a, double b);
	}

	// null for nothing here
	interface Colour {
		double[] at(double x, double y);
	}

	private record Light(double x, double y, double z, double[] colour, double range, double strength) {
	}

	final int width;
	// how far the loop is, from 0 to 1
	final double time;
	private final int wide;
	private final float[] out;
	private final int[] shape;
	private final Ramp[] ramp;
	private final float[] faceX;
	private final float[] faceY;
	private final float[] faceZ;
	private final float[] shade;
	private final List<Light> lights = new ArrayList<>();
	private int shapes;

	Canvas(int width, double time) {
		this.width = width;
		this.time = time;
		wide = wide(width);
		int pixels = wide * HIGH;
		out = new float[pixels * 4];
		shape = new int[pixels];
		ramp = new Ramp[pixels];
		faceX = new float[pixels];
		faceY = new float[pixels];
		faceZ = new float[pixels];
		shade = new float[pixels];
	}

	static int wide(int width) {
		return (width + 2 * BESIDE) * DETAIL;
	}

	private static double[] unit(double x, double y, double z) {
		double size = Math.sqrt(x * x + y * y + z * z);
		return new double[]{x / size, y / size, z / size};
	}

	// lights up once per loop, a higher sharp makes it shorter
	double twinkle(double later, double sharp) {
		return Shades.clamp(1 - Math.abs(Shades.mod(time + later, 1) - 0.5) * sharp);
	}

	double wave(int times) {
		return wave(times, 0);
	}

	double wave(int times, double later) {
		return Math.sin(Shades.TURN * (time * times + later));
	}

	int newShape() {
		return ++shapes;
	}

	void each(double left, double top, double right, double bottom, Spot spot) {
		int x0 = Math.max(0, (int) Math.floor((left + BESIDE) * DETAIL));
		int x1 = Math.min(wide, (int) Math.ceil((right + BESIDE) * DETAIL));
		int y0 = Math.max(0, (int) Math.floor((top + ABOVE) * DETAIL));
		int y1 = Math.min(HIGH, (int) Math.ceil((bottom + ABOVE) * DETAIL));
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) spot.at((x + 0.5) / DETAIL - BESIDE, (y + 0.5) / DETAIL - ABOVE, y * wide + x);
		}
	}

	void face(int pixel, Ramp material, double x, double y, double z, double lighter, int id) {
		double size = Math.sqrt(x * x + y * y + z * z);
		if (size == 0) size = 1;
		shape[pixel] = id;
		ramp[pixel] = material;
		faceX[pixel] = (float) (x / size);
		faceY[pixel] = (float) (y / size);
		faceZ[pixel] = (float) (z / size);
		shade[pixel] = (float) lighter;
	}

	void tube(Ramp material, double[]... points) {
		tube(material, 0, null, points);
	}

	void tube(Ramp material, double lighter, double[]... points) {
		tube(material, lighter, null, points);
	}

	void tube(Ramp material, double lighter, Grain grain, double[]... points) {
		tube((a, b) -> material, lighter, grain, points);
	}

	void tube(Pick material, double lighter, Grain grain, double[]... points) {
		int id = newShape();
		double left = Double.MAX_VALUE;
		double top = Double.MAX_VALUE;
		double right = -Double.MAX_VALUE;
		double bottom = -Double.MAX_VALUE;
		double[] start = new double[points.length];
		for (int i = 0; i < points.length; i++) {
			double[] p = points[i];
			if (i > 0) start[i] = start[i - 1] + length(p[0] - points[i - 1][0], p[1] - points[i - 1][1]);
			left = Math.min(left, p[0] - p[2]);
			top = Math.min(top, p[1] - p[2]);
			right = Math.max(right, p[0] + p[2]);
			bottom = Math.max(bottom, p[1] + p[2]);
		}
		each(left, top, right, bottom, (x, y, pixel) -> tubePixel(material, lighter, grain, points, start, x, y, pixel, id));
	}

	private void tubePixel(Pick material, double lighter, Grain grain, double[][] points, double[] start, double x, double y, int pixel, int id) {
		double best = 0;
		double sideX = 0;
		double sideY = 0;
		double up = 0;
		double along = 0;
		double across = 0;
		for (int k = 0; k < points.length - 1; k++) {
			double[] a = points[k];
			double[] b = points[k + 1];
			double wayX = b[0] - a[0];
			double wayY = b[1] - a[1];
			double square = wayX * wayX + wayY * wayY;
			if (square == 0) square = 1e-6;
			double part = clamp(((x - a[0]) * wayX + (y - a[1]) * wayY) / square);
			double offX = x - a[0] - wayX * part;
			double offY = y - a[1] - wayY * part;
			double thick = lerp(a[2], b[2], part);
			double depth = thick * thick - offX * offX - offY * offY;
			if (depth <= best) continue;
			best = depth;
			sideX = offX / thick;
			sideY = offY / thick;
			up = Math.sqrt(depth) / thick;
			along = start[k] + part * (start[k + 1] - start[k]);
			across = (offX * wayY - offY * wayX) / Math.sqrt(square) / thick;
		}
		if (best > 0) put(pixel, material.at(along, across), sideX, sideY, up, lighter, grain, along, across, id);
	}

	private void put(int pixel, Ramp material, double x, double y, double z, double lighter, Grain grain, double a, double b, int id) {
		double more = grain == null ? 0 : grain.at(a, b);
		if (!Double.isNaN(more)) face(pixel, material, x, y, z, lighter + more, id);
	}

	void ball(double x, double y, double halfWide, double halfHigh, Ramp material) {
		ball(x, y, halfWide, halfHigh, material, 0, null);
	}

	void ball(double x, double y, double halfWide, double halfHigh, Ramp material, double lighter) {
		ball(x, y, halfWide, halfHigh, material, lighter, null);
	}

	void ball(double x, double y, double halfWide, double halfHigh, Ramp material, double lighter, Grain grain) {
		int id = newShape();
		each(x - halfWide, y - halfHigh, x + halfWide, y + halfHigh, (px, py, pixel) -> {
			double a = (px - x) / halfWide;
			double b = (py - y) / halfHigh;
			double depth = 1 - a * a - b * b;
			if (depth > 0) put(pixel, material, a, b, Math.sqrt(depth), lighter, grain, a, b, id);
		});
	}

	void facet(int id, Ramp material, double faceX, double faceY, double faceZ, double lighter, double[]... corners) {
		double left = Double.MAX_VALUE;
		double top = Double.MAX_VALUE;
		double right = -Double.MAX_VALUE;
		double bottom = -Double.MAX_VALUE;
		for (double[] c : corners) {
			left = Math.min(left, c[0]);
			top = Math.min(top, c[1]);
			right = Math.max(right, c[0]);
			bottom = Math.max(bottom, c[1]);
		}
		each(left, top, right, bottom, (x, y, pixel) -> {
			if (inside(corners, x, y)) face(pixel, material, faceX, faceY, faceZ, lighter, id);
		});
	}

	private static boolean inside(double[][] corners, double x, double y) {
		boolean in = false;
		for (int k = 0, j = corners.length - 1; k < corners.length; j = k++) {
			double[] a = corners[k];
			double[] b = corners[j];
			if (a[1] > y != b[1] > y && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]) in = !in;
		}
		return in;
	}

	void slab(double left, double top, double right, double bottom, double edge, Ramp material) {
		slab(left, top, right, bottom, edge, material, 0, null);
	}

	void slab(double left, double top, double right, double bottom, double edge, Ramp material, double lighter) {
		slab(left, top, right, bottom, edge, material, lighter, null);
	}

	void slab(double left, double top, double right, double bottom, double edge, Ramp material, double lighter, Grain grain) {
		int id = newShape();
		each(left, top, right, bottom, (x, y, pixel) -> {
			double toLeft = x - left;
			double toRight = right - x;
			double toTop = y - top;
			double toBottom = bottom - y;
			double near = Math.min(Math.min(toLeft, toRight), Math.min(toTop, toBottom));
			double faceX = 0;
			double faceY = 0;
			if (near < edge) {
				if (near == toTop) faceY = -1;
				else if (near == toBottom) faceY = 1;
				else faceX = near == toLeft ? -1 : 1;
			}
			put(pixel, material, faceX, faceY, near < edge ? 0.7 : 1, lighter, grain, x, y, id);
		});
	}

	// gives the place of its tip
	double[] crystal(double x, double y, double angle, double size, double thick, Ramp material, double lighter) {
		Axis way = Axis.turned(x, y, angle);
		int id = newShape();
		double neck = size * 0.72;
		double half = thick / 2;
		double ridge = -half * 0.18;
		double low = half * 0.55;
		double[] tip = way.at(size, -half * 0.1);
		side(way, id, material, -1, 0.55, lighter + 0.02, way.at(0, -half), way.at(0, ridge), way.at(neck + thick * 0.1, ridge), way.at(neck - thick * 0.12, -half));
		side(way, id, material, 0.05, 1, lighter + 0.1, way.at(0, ridge), way.at(0, low), way.at(neck, low), way.at(neck + thick * 0.1, ridge));
		side(way, id, material, 1, 0.5, lighter - 0.05, way.at(0, low), way.at(0, half), way.at(neck - thick * 0.2, half), way.at(neck, low));
		side(way, id, material, -0.8, 0.6, lighter + 0.24, way.at(neck - thick * 0.12, -half), way.at(neck + thick * 0.1, ridge), tip);
		side(way, id, material, 0.1, 0.9, lighter + 0.34, way.at(neck + thick * 0.1, ridge), way.at(neck, low), tip);
		side(way, id, material, 1, 0.5, lighter + 0.08, way.at(neck, low), way.at(neck - thick * 0.2, half), tip);
		return tip;
	}

	private void side(Axis way, int id, Ramp material, double across, double up, double lighter, double[]... corners) {
		facet(id, material, -way.sin() * across, way.cos() * across, up, lighter, corners);
	}

	void light(double x, double y, double z, int colour, double range, double strength) {
		lights.add(new Light(x, y, z, rgb(colour), range, strength));
	}

	void flush() {
		flush(true, 0.16);
	}

	void flush(boolean outline, double dark) {
		for (int y = 0; y < HIGH; y++) {
			for (int x = 0; x < wide; x++) {
				if (shape[y * wide + x] != 0) shine(x, y, outline, dark);
			}
		}
		Arrays.fill(shape, 0);
		lights.clear();
	}

	private void shine(int column, int row, boolean outline, double dark) {
		int pixel = row * wide + column;
		double fx = faceX[pixel];
		double fy = faceY[pixel];
		double fz = faceZ[pixel];
		Ramp material = ramp[pixel];
		double light = dark + 0.72 * Math.max(0, fx * SUN[0] + fy * SUN[1] + fz * SUN[2]) + shade[pixel] - shadow(column, row);
		boolean edge = open(column - 1, row) || open(column + 1, row) || open(column, row - 1) || open(column, row + 1);
		if (edge && outline) light = Math.min(light * 0.55, 0.42);
		double[] base = material.step(light);
		double shine = 0;
		if (material.shine() > 0 && !edge) {
			double facing = Math.max(0, fx * HALFWAY[0] + fy * HALFWAY[1] + fz * HALFWAY[2]);
			shine = Math.pow(facing, material.sharpness()) * material.shine() * 255;
		}
		double red = base[0] + shine;
		double green = base[1] + shine;
		double blue = base[2] + shine;
		double x = (column + 0.5) / DETAIL - BESIDE;
		double y = (row + 0.5) / DETAIL - ABOVE;
		for (Light l : lights) {
			double dx = l.x - x;
			double dy = l.y - y;
			double away = length(dx, dy);
			if (away > l.range) continue;
			double facing = Math.max(0, (fx * dx + fy * dy + fz * l.z) / Math.sqrt(dx * dx + dy * dy + l.z * l.z));
			double left = 1 - away / l.range;
			double part = Math.floor(left * left * (0.25 + 0.75 * facing) * l.strength * 12 + 0.5) / 12;
			red += l.colour[0] * part * (0.35 + red / 200);
			green += l.colour[1] * part * (0.35 + green / 200);
			blue += l.colour[2] * part * (0.35 + blue / 200);
		}
		set(pixel, red, green, blue, 1);
	}

	// the light comes from the top left, what stands in front there throws a shadow
	private double shadow(int column, int row) {
		int pixel = row * wide + column;
		int own = shape[pixel];
		int above = row > 0 ? shape[pixel - wide] : 0;
		int corner = row > 0 && column > 0 ? shape[pixel - wide - 1] : 0;
		if (above > own || corner > own) return 0.2;
		return row > 1 && column > 1 && shape[pixel - 2 * wide - 2] > own ? 0.1 : 0;
	}

	private boolean open(int column, int row) {
		if (column < 0 || row < 0 || column >= wide || row >= HIGH) return true;
		int pixel = row * wide + column;
		return shape[pixel] == 0 && out[pixel * 4 + 3] < 0.5;
	}

	private void set(int pixel, double red, double green, double blue, double alpha) {
		out[pixel * 4] = (float) Math.min(255, red);
		out[pixel * 4 + 1] = (float) Math.min(255, green);
		out[pixel * 4 + 2] = (float) Math.min(255, blue);
		out[pixel * 4 + 3] = (float) alpha;
	}

	void cover(int pixel, double[] colour, double alpha) {
		if (alpha <= 0) return;
		double over = Math.min(1, alpha);
		int i = pixel * 4;
		double under = out[i + 3] * (1 - over);
		double all = over + under;
		set(pixel, (colour[0] * over + out[i] * under) / all, (colour[1] * over + out[i + 1] * under) / all, (colour[2] * over + out[i + 2] * under) / all, all);
	}

	boolean isEmpty(double x, double y) {
		return out[((int) Math.floor((y + ABOVE) * DETAIL) * wide + (int) Math.floor((x + BESIDE) * DETAIL)) * 4 + 3] == 0;
	}

	// gives light itself, so no shading
	void glowing(double left, double top, double right, double bottom, Colour colour) {
		each(left, top, right, bottom, (x, y, pixel) -> {
			double[] c = colour.at(x, y);
			if (c != null) cover(pixel, c, c.length > 3 ? c[3] : 1);
		});
	}

	void dot(double x, double y, int size, int colour, double alpha) {
		dot(x, y, size, rgb(colour), alpha);
	}

	void dot(double x, double y, int size, double[] colour, double alpha) {
		int left = (int) Math.floor((x + BESIDE) * DETAIL + 0.5);
		int top = (int) Math.floor((y + ABOVE) * DETAIL + 0.5);
		for (int j = top; j < top + size; j++) {
			for (int i = left; i < left + size; i++) {
				if (i >= 0 && i < wide && j >= 0 && j < HIGH) cover(j * wide + i, colour, alpha);
			}
		}
	}

	void glow(double x, double y, double size, int colour, double strength) {
		glow(x, y, size, rgb(colour), strength);
	}

	void glow(double x, double y, double size, double[] c, double strength) {
		each(x - size, y - size, x + size, y + size, (px, py, pixel) -> {
			double near = 1 - length(px - x, py - y) / size;
			if (near <= 0) return;
			double part = Math.floor(near * near * strength * 14 + 0.5) / 14 * 0.8;
			if (part <= 0) return;
			int i = pixel * 4;
			if (out[i + 3] > 0.9) set(pixel, out[i] + c[0] * part, out[i + 1] + c[1] * part, out[i + 2] + c[2] * part, out[i + 3]);
			else cover(pixel, c, part);
		});
	}

	void star(double x, double y, double size, int colour, double strength) {
		star(x, y, size, rgb(colour), strength);
	}

	void star(double x, double y, double size, double[] colour, double strength) {
		if (strength <= 0.05) return;
		int arm = (int) Math.floor(size * DETAIL * strength + 0.5);
		glow(x + 0.25, y + 0.25, size * 1.4 * strength, colour, 0.45 * strength);
		for (int i = -arm; i <= arm; i++) {
			double part = 1 - Math.abs(i) / (arm + 1.0);
			double[] c = mix(colour, 0xFFFFFF, part);
			dot(x + i / (double) DETAIL, y, 1, c, part);
			dot(x, y + i / (double) DETAIL, 1, c, part);
		}
		if (arm <= 2) return;
		double corner = 1.0 / DETAIL;
		dot(x + corner, y + corner, 1, colour, 0.6);
		dot(x + corner, y - corner, 1, colour, 0.6);
		dot(x - corner, y + corner, 1, colour, 0.6);
		dot(x - corner, y - corner, 1, colour, 0.6);
	}

	// what is behind the letters
	void field(Colour colour) {
		each(0, 0, width, ROWS, (x, y, pixel) -> {
			double[] c = colour.at(x, y);
			double edge = Math.min(Math.min(x, width - x), Math.min(y, ROWS - y));
			double part = edge < 1.1 ? 0.45 + 0.5 * edge : 1;
			double[] dark = {c[0] * part, c[1] * part, c[2] * part};
			double bright = Shades.brightness(dark);
			double less = bright > BEHIND_LETTERS ? Math.pow(BEHIND_LETTERS / bright, 1 / 2.25) : 1;
			cover(pixel, new double[]{dark[0] * less, dark[1] * less, dark[2] * less}, 1);
			shape[pixel] = 0;
		});
	}

	int argb(int x, int y) {
		int i = (y * wide + x) * 4;
		return (int) (out[i + 3] * 255) << 24 | (int) out[i] << 16 | (int) out[i + 1] << 8 | (int) out[i + 2];
	}
}
