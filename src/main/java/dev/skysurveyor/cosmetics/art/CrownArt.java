package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Lines.arc;
import static dev.skysurveyor.cosmetics.art.Lines.curve;
import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Metals.GOLD;
import static dev.skysurveyor.cosmetics.art.Metals.PEARL;
import static dev.skysurveyor.cosmetics.art.Shades.add;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.length;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;

// worked gold with laurel, scrolls and stones
final class CrownArt implements Art {
	private static final Ramp VELVET = Ramp.of(0x1c0208, 0x4c0714, 0x8c1226, 0xcc2c3c, 0xf06a68);
	private static final Ramp RUBY = Ramp.shiny(0.9, 10, 0x3a0208, 0x94081c, 0xea1c3a, 0xff7a80, 0xfff0f0);
	private static final Ramp SAPPHIRE = Ramp.shiny(0.9, 10, 0x04104a, 0x0f3cb0, 0x2f7cff, 0x96c8ff, 0xf4faff);
	private static final Ramp EMERALD = Ramp.shiny(0.9, 10, 0x022a14, 0x067a38, 0x16cc62, 0x8cffb0, 0xf2fff6);
	private static final double FOOT = -2;

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		double middle = w / 2.0;
		c.field((x, y) -> velvet(c, x, y));
		for (int side = -1; side <= 1; side += 2) {
			laurel(c, side < 0 ? 0 : w, side);
			passingLight(c);
			c.flush();
			scrolls(c, side < 0 ? 0 : w, side);
			passingLight(c);
			c.flush();
			seal(c, (side < 0 ? 0 : w) + side * 2.6);
		}
		frame(c, middle);
		passingLight(c);
		c.flush();
		crown(c, middle);
		passingLight(c);
		c.light(middle, FOOT - 14, 6, 0xffe9a8, 14, 0.35);
		c.flush();
		c.glow(middle, FOOT - 5, 17, 0xffcf5a, 0.17 + 0.06 * c.wave(1));
		double[][] stars = {{middle, FOOT - 8.7, 0}, {middle - 11.4, FOOT - 8.9, 0.2}, {middle + 11.4, FOOT - 8.9, 0.45}, {-2.6, 3.6, 0.62}, {w + 2.6, 3.6, 0.8},
				{middle - 5.8, FOOT - 7.7, 0.33}, {-17, -3, 0.1}, {w + 17, -2, 0.55}, {w * 0.22, -2, 0.7}, {w * 0.8, -2, 0.93}};
		for (double[] s : stars) c.star(s[0], s[1], 4.6, 0xfff0b0, c.twinkle(s[2], 6.5));
		for (int i = 0; i < 16; i++) {
			double age = mod(c.time + chance(i, 3), 1);
			c.dot(-18 + (w + 36) * chance(i, 5), 2 - age * 15, 1, 0xffe48a, Math.sin(age * Math.PI) * 0.75);
		}
	}

	private static double[] velvet(Canvas c, double x, double y) {
		int w = c.width;
		double a = mod(x - w / 2.0, 14) - 7;
		double b = y - 5;
		boolean pattern = Math.abs(Math.abs(a) / 7 + Math.abs(b) / 5 - 0.72) < 0.1 || length(a, b) < 1.3 || Math.abs(a) < 0.5 && Math.abs(b) < 2.6;
		double shine = mod(x + y * 0.6 - c.time * (w + 60) + 200, w + 60);
		double[] colour = mix(pattern ? 0x4a0c1c : 0x230410, 0x120208, Math.abs(b) / 9);
		return shine < 9 ? add(colour, 1 - Math.abs(shine - 4.5) / 4.5, 34, 10, 12) : colour;
	}

	private static void passingLight(Canvas c) {
		int way = c.width + 120;
		c.light(c.time * way - 60, -7, 5, 0xfff2c0, 24, 0.7);
		c.light(mod(c.time + 0.5, 1) * way - 60, -7, 5, 0xfff2c0, 22, 0.6);
	}

	private static void laurel(Canvas c, double x, int side) {
		for (int half = -1; half <= 1; half += 2) {
			double[][] branch = curve(0.75, 0.3, 20, p(4, 5 + half * 2), p(13, 5 + half), p(17.5, 5 + half * 5), p(15, 5 + half * (half < 0 ? 13 : 9.5)));
			for (int i = 0; i < 8; i++) {
				int at = (int) ((0.2 + i * 0.115) * 20);
				double[] from = branch[Math.min(19, at)];
				double[] to = branch[Math.min(20, at + 1)];
				double angle = Math.atan2(to[1] - from[1], to[0] - from[0]);
				double size = 6.3 - i * 0.36;
				double lighter = half < 0 ? 0.04 : 0.024;
				if (i == 7) {
					leaf(c, x, side, Axis.turned(from[0], from[1], angle), size, lighter);
					continue;
				}
				leaf(c, x, side, Axis.turned(from[0], from[1], angle - 0.72), size, lighter);
				leaf(c, x, side, Axis.turned(from[0], from[1], angle + 0.72), size, lighter);
			}
			for (double[] point : branch) point[0] = x + side * point[0];
			c.tube(GOLD, -0.12, branch);
		}
	}

	private static void leaf(Canvas c, double x, int side, Axis way, double size, double lighter) {
		double[] root = mirrored(x, side, way.at(0, 0));
		double[] tip = mirrored(x, side, way.at(size, 0));
		int id = c.newShape();
		c.facet(id, GOLD, way.sin() * side * 0.6 - 0.2, -0.75, 0.7, lighter, root, mirrored(x, side, way.at(size * 0.3, -1.15)),
				mirrored(x, side, way.at(size * 0.68, -0.95)), tip);
		c.facet(id, GOLD, 0.45 * side, 0.45, 0.7, -0.02, root, tip, mirrored(x, side, way.at(size * 0.68, 0.95)), mirrored(x, side, way.at(size * 0.3, 1.15)));
	}

	private static double[] mirrored(double x, int side, double[] point) {
		return p(x + side * point[0], point[1]);
	}

	private static void scrolls(Canvas c, double x, int side) {
		for (int half = -1; half <= 1; half += 2) {
			double[][] points = new double[33][];
			points[0] = p(x - side, 5 + half * 5.6, 1.3);
			points[1] = p(x + side * 1.2, 5 + half * 6.4, 1.35);
			for (int i = 0; i <= 30; i++) {
				double part = i / 30.0;
				double angle = part * Shades.TURN * 1.35;
				double size = 4.3 * (1 - part * 0.86);
				points[i + 2] = p(x + side * (6.6 - Math.cos(angle) * size), 5 + half * (5.4 + Math.sin(angle) * size * 0.98), 1.35 - 0.75 * part);
			}
			c.tube(GOLD, half > 0 ? -0.05 : 0, points);
			c.ball(x + side * 6.5, 5 + half * 5.35, 1.15, 1.15, PEARL);
		}
	}

	private static void seal(Canvas c, double x) {
		c.ball(x, 5, 4.4, 4.7, GOLD, 0, (a, b) -> {
			double away = length(a, b);
			return away > 0.76 ? Math.sin(Math.atan2(b, a) * 12) > 0 ? 0.12 : -0.2 : away > 0.68 ? -0.3 : 0;
		});
		c.ball(x, 5, 2.7, 2.9, RUBY, 0, (a, b) -> Math.abs(a) + Math.abs(b) < 0.62 ? 0.1 : Math.abs(a) > Math.abs(b) ? -0.05 : 0.02);
	}

	private static double rope(double along, double across) {
		return mod(along, 3) < 0.6 ? -0.22 : 0;
	}

	private static void frame(Canvas c, double middle) {
		int w = c.width;
		c.slab(-1, -0.6, w + 1, 1.1, 0.4, GOLD, -0.12);
		c.tube(GOLD, 0, CrownArt::rope, p(-1, -1.2, 1.05), p(w + 1, -1.2, 1.05));
		c.slab(-1, 9, w + 1, 10, 0.35, GOLD, -0.14);
		c.tube(GOLD, -0.05, CrownArt::rope, p(-1, 10.6, 0.95), p(w + 1, 10.6, 0.95));
		c.slab(-0.4, -0.6, 1.8, 10.4, 0.6, GOLD);
		c.slab(w - 1.8, -0.6, w + 0.4, 10.4, 0.6, GOLD);
		for (double x = 3; x < w - 2; x += 1.5) c.ball(x, 0.55, 0.6, 0.6, GOLD, 0.05);
		Ramp[] stones = {SAPPHIRE, EMERALD, RUBY};
		for (int k = 0; k < 3; k++) {
			for (int x = 14 + k * 13; x < w - 9; x += 39) {
				if (Math.abs(x - middle) <= 13) continue;
				c.ball(x, -1.2, 2.3, 1.7, GOLD, -0.02);
				c.ball(x, -1.25, 1.5, 1.05, stones[k]);
			}
		}
	}

	private static void crown(Canvas c, double middle) {
		c.ball(middle, FOOT - 2.6, 8.2, 5.6, VELVET, 0, (a, b) -> Math.abs(Math.sin(a * 7)) < 0.2 ? -0.14 : 0);
		for (int side = -1; side <= 1; side += 2) {
			c.tube(GOLD, 0, (a, b) -> mod(a, 1.5) < 0.5 ? 0.18 : -0.04, curve(0.95, 0.75, 14, p(middle + side * 8.6, FOOT - 1), p(middle + side * 9.6, FOOT - 9),
					p(middle + side * 3, FOOT - 10.4), p(middle, FOOT - 8.6)));
		}
		spike(c, middle, -10.2, 7.4, 2.6, PEARL);
		spike(c, middle, -5.2, 6.2, 2.7, SAPPHIRE);
		spike(c, middle, 0, 7.2, 3.1, RUBY);
		spike(c, middle, 5.2, 6.2, 2.7, SAPPHIRE);
		spike(c, middle, 10.2, 7.4, 2.6, PEARL);
		double[][] band = arc(middle, FOOT - 6, 13.4, 13.4, 2.42, 0.72, 1.75, 1.75, 16);
		for (double[] point : band) {
			point[0] = middle + (point[0] - middle) * 1.08;
			point[1] = FOOT + (point[1] - FOOT - 7.4) * 0.34;
		}
		c.tube(GOLD, -0.02, (a, b) -> Math.abs(b) > 0.68 ? 0.12 : Math.abs(b) > 0.5 ? -0.26 : 0, band);
		Ramp[] stones = {SAPPHIRE, RUBY, EMERALD, RUBY, SAPPHIRE};
		for (int i = 0; i < 5; i++) {
			int x = i * 4 - 8;
			c.ball(middle + x, FOOT + 0.05 - x * x * 0.018, x == 0 ? 1.5 : 1.15, x == 0 ? 1.2 : 1, stones[i]);
		}
		c.ball(middle, FOOT - 10.4, 1.5, 1.5, GOLD);
		c.slab(middle - 0.45, FOOT - 14, middle + 0.45, FOOT - 11.2, 0.3, GOLD);
		c.slab(middle - 1.4, FOOT - 13.2, middle + 1.4, FOOT - 12.3, 0.3, GOLD);
	}

	private static void spike(Canvas c, double middle, double x, double high, double half, Ramp stone) {
		double[] tip = p(middle + x * 1.12, FOOT - 1 - high);
		double[] foot = p(middle + x + 0.1, FOOT - 1);
		int id = c.newShape();
		c.facet(id, GOLD, -0.55, -0.35, 0.75, 0.02, p(middle + x - half, FOOT - 1), tip, foot);
		c.facet(id, GOLD, 0.6, -0.1, 0.75, 0.02, foot, tip, p(middle + x + half, FOOT - 1));
		c.ball(tip[0], tip[1] - 0.5, 1.25, 1.25, stone);
	}
}
