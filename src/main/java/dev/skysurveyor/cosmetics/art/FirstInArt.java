package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Metals.VANGUARD;
import static dev.skysurveyor.cosmetics.art.Shades.add;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.clamp;
import static dev.skysurveyor.cosmetics.art.Shades.gradient;
import static dev.skysurveyor.cosmetics.art.Shades.length;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
import static dev.skysurveyor.cosmetics.art.Shades.noise;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;

// steel wings and the Vanguard helmet
final class FirstInArt implements Art {
	private static final Ramp STEEL = Ramp.shiny(0.5, 22, 0x07121a, 0x12262f, 0x264654, 0x46717f, 0x7fa9b4, 0xc4e0e4, 0xffffff);
	private static final Ramp DARK_STEEL = Ramp.shiny(0.25, 22, 0x040b10, 0x0a1a22, 0x143039, 0x245059, 0x3f7a82, 0x7cc0c4);
	private static final int CYAN = 0x55ffff;

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		double middle = w / 2.0;
		double pulse = 0.5 + 0.5 * c.wave(1);
		wing(c, -1, pulse);
		wing(c, 1, pulse);
		c.field((x, y) -> {
			double stripe = mod(x + y, 8);
			double shine = mod(x * 0.5 - y * 0.2 - c.time * 48, 48);
			double[] base = mix(mix(0x081920, 0x0f2830, noise(x * 0.25, y * 2.5, 4, 32, 16)), stripe < 0.6 ? 0x1d4a55 : 0x0b2028, 0.5);
			return shine < 5 ? add(base, 1 - Math.abs(shine - 2.5) / 2.5, 10, 46, 50) : base;
		});
		frame(c);
		helmetWings(c, middle);
		helmet(c, middle, -7, pulse);
		for (double x : new double[]{-1.2, w + 1.2}) {
			c.glowing(x - 2, 2.6, x + 2, 6.8, (px, py) -> {
				double away = Math.abs(px - x) / 1.7 + Math.abs(py - 4.7) / 2;
				return away > 1 ? null : gradient(away * 1.1 - (px + py < x + 4.2 ? 0.2 : 0), 0xffffff, 0xa8ffff, 0x2fd6de, 0x0b7f8c);
			});
			c.glow(x, 4.7, 8, CYAN, 0.34 + 0.26 * pulse);
		}
		for (int i = 0; i < 14; i++) {
			double age = mod(c.time + chance(i, 3), 1);
			int side = i % 2 == 0 ? 1 : -1;
			c.dot((side < 0 ? -2 : w + 2) + side * age * (12 + 14 * chance(i, 6)), 3 - 16 * chance(i, 9) * age + age * age * 4, 1, 0xc8ffff, (1 - age) * 0.8);
		}
	}

	private static void wing(Canvas c, int side, double pulse) {
		double x = side < 0 ? -1 : c.width + 1;
		double flap = 0.07 * c.wave(1);
		double[][] tips = new double[8][];
		for (int i = 0; i < 8; i++) {
			double angle = -1.32 + i * 0.235 + flap * (1.5 - i * 0.13);
			tips[i] = feather(c, x, 4.6 + i * 0.25, side, angle, 22 - i * 1.65, 3.5 - i * 0.12, -0.05);
		}
		for (int i = 0; i < 6; i++) feather(c, x, 4.8 + i * 0.25, side, -1.22 + i * 0.3 + flap * (1.1 - i * 0.1), 12.5 - i * 0.85, 3, 0.03);
		for (int i = 0; i < 4; i++) feather(c, x, 5, side, -1.02 + i * 0.42 + flap * 0.6, 7.4 - i * 0.4, 2.6, 0.1);
		c.light(x + side * 3, 3, 3, CYAN, 15, 0.75 + 0.35 * pulse);
		c.flush();
		for (int i = 0; i < 8; i++) {
			double lit = smooth(0.35, 0, Math.abs(mod(c.time * 2 + i * 0.07, 1) - 0.5));
			c.dot(tips[i][0] - 0.25, tips[i][1] - 0.25, 1, 0xffffff, 0.9);
			c.glow(tips[i][0], tips[i][1], 2.4, CYAN, 0.25 + 0.6 * lit);
		}
	}

	private static double[] feather(Canvas c, double x, double y, int side, double angle, double size, double thick, double lighter) {
		Axis way = Axis.turned(x + side * 1.5, y, side < 0 ? Math.PI - angle : angle);
		double faceX = -way.sin() * side;
		double faceY = way.cos() * side;
		double[] root = way.at(0, 0);
		double[] tip = way.at(size, 0);
		int id = c.newShape();
		c.facet(id, STEEL, faceX * 0.7 - 0.25, faceY * 0.7 - 0.2, 0.7, lighter + 0.12, way.at(0, side * thick * 0.5), way.at(size * 0.7, side * thick * 0.62), tip, root);
		c.facet(id, STEEL, -faceX * 0.9, -faceY * 0.9, 0.75, lighter - 0.06, root, tip, way.at(size * 0.72, -side * thick * 0.55), way.at(0, -side * thick * 0.5));
		return tip;
	}

	private static double seams(double x, double y) {
		double at = mod(x, 16);
		return at < 0.55 ? -0.35 : at < 1.05 ? 0.16 : 0;
	}

	private static void frame(Canvas c) {
		int w = c.width;
		double middle = w / 2.0;
		c.slab(-0.2, -1.8, w + 0.2, 1, 0.55, STEEL, 0, FirstInArt::seams);
		c.slab(-0.2, 9.1, w + 0.2, 11.1, 0.5, STEEL, -0.05, FirstInArt::seams);
		c.slab(-1.2, -1.8, 1.7, 11.1, 0.6, STEEL);
		c.slab(w - 1.7, -1.8, w + 1.2, 11.1, 0.6, STEEL);
		for (int x = 8; x < w - 4; x += 16) {
			c.ball(x, -0.4, 0.85, 0.85, DARK_STEEL);
			c.ball(x, 10.1, 0.8, 0.8, DARK_STEEL);
		}
		for (int i = 0; i < 4; i++) c.light(mod(w * (i / 2.0) + w * c.time, w * 2) - w * 0.25, -2, 2, CYAN, 16, 0.6);
		for (double x : new double[]{-1.2, w + 1.2}) {
			c.ball(x, 4.7, 5.2, 5.6, STEEL, -0.04, (a, b) -> {
				double away = length(a, b);
				return away > 0.62 && away < 0.72 ? -0.4 : away > 0.9 ? -0.08 : 0;
			});
			c.ball(x, 4.7, 3, 3.2, DARK_STEEL, -0.12);
			c.light(x, 4.7, 3, CYAN, 8, 1.2);
		}
		for (double x : new double[]{-1.2, w + 1.2}) c.light(x, 4.7, 3, CYAN, 8, 0.4);
		c.flush();
		c.glowing(2, -0.75, w - 2, -0.2, (x, y) -> mix(0x0d5a66, 0xe8ffff, runs(c, x, middle)));
		c.glowing(2, 9.9, w - 2, 10.4, (x, y) -> mix(0x0b4650, 0x9affff, runs(c, x, middle)));
	}

	// a pulse from the helmet to both ends
	private static double runs(Canvas c, double x, double middle) {
		return smooth(0.22, 0, Math.abs(mod(Math.abs(x - middle) / middle - c.time, 1) - 0.5));
	}

	private static void helmetWings(Canvas c, double middle) {
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 5; i++) {
				double angle = (side < 0 ? Math.PI + 1.02 - i * 0.3 : -1.02 + i * 0.3) - side * 0.05 * c.wave(1);
				double size = 14.5 - i * 1.9;
				double thick = 3.1 - i * 0.2;
				Axis way = Axis.turned(middle + side * 5, -7 + i * 0.8, angle);
				double[] root = way.at(0, 0);
				double[] tip = way.at(size, 0);
				int id = c.newShape();
				c.facet(id, STEEL, side * -0.1 - 0.3, -0.7, 0.65, 0.08, way.at(0, -side * thick * 0.5), way.at(size * 0.62, -side * thick * 0.62), tip, root);
				c.facet(id, STEEL, side * 0.2, 0.6, 0.7, -0.04, root, tip, way.at(size * 0.7, side * thick * 0.5), way.at(0, side * thick * 0.5));
			}
		}
	}

	private static boolean slot(double a, double b) {
		return b > -0.16 && b < 0.14 && Math.abs(a) < 0.86 || b >= 0.1 && Math.abs(a) < 0.2;
	}

	private static double cheek(double b) {
		return b > 0.45 ? 1 - (b - 0.45) * 0.42 : 1;
	}

	private static void helmet(Canvas c, double x, double y, double pulse) {
		double halfWide = 7.2;
		double halfHigh = 7.8;
		int id = c.newShape();
		c.each(x - halfWide, y - halfHigh, x + halfWide, y + halfHigh, (px, py, pixel) -> {
			double a = (px - x) / halfWide;
			double b = (py - y) / halfHigh;
			double side = Math.abs(a);
			if (side > (b < -0.55 ? 1 - Math.pow((-0.55 - b) / 0.45, 2) * 0.36 : cheek(b)) || slot(a, b)) return;
			double grain = (chance((int) Math.floor(px + 400), (int) Math.floor(py + 90)) - 0.5) * 0.1;
			double lighter = 0.13 - (b + 1) * 0.1 + grain;
			if (side < 0.17 && b < -0.16) lighter += 0.1;
			if (slot(a, b + 0.12) && b < 0) lighter += 0.16;
			else if (slot(a, b + 0.13) || slot(a + (a < 0 ? 0.13 : -0.13), b)) lighter -= 0.12;
			c.face(pixel, VANGUARD, a * 1.05, b * 0.55 - 0.1, 0.95 - 0.35 * side, lighter, id);
		});
		double top = y - halfHigh;
		c.facet(c.newShape(), VANGUARD, 0, -0.2, 1, 0.12, p(x - 1.1, top + 0.6), p(x, top - 1.6), p(x + 1.1, top + 0.6), p(x + 0.8, y - 2.4), p(x - 0.8, y - 2.4));
		for (int side = -1; side <= 1; side += 2) {
			c.ball(x + side * halfWide * 0.8, y - halfHigh * 0.62, 0.7, 0.7, VANGUARD, 0.25);
			c.ball(x + side * halfWide * 0.8, y + halfHigh * 0.5, 0.7, 0.7, VANGUARD, 0.25);
		}
		c.light(x, top, 6, 0x7af4ff, 12, 0.35 + 0.25 * pulse);
		c.flush();
		c.glowing(x - halfWide, top, x + halfWide, y + halfHigh, (px, py) -> {
			double a = (px - x) / halfWide;
			double b = (py - y) / halfHigh;
			if (!slot(a, b) || Math.abs(a) > cheek(b)) return null;
			return mix(0x01060f, 0x0a2a4c, b < 0.14 ? clamp(1 - Math.abs(Math.abs(a) - 0.45) * 2.4) * (0.3 + 0.6 * pulse) : 0.1);
		});
	}
}
