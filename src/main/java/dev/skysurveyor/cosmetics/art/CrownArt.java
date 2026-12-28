package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Lines.curve;
import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Metals.GOLD;
import static dev.skysurveyor.cosmetics.art.Metals.PEARL;
import static dev.skysurveyor.cosmetics.art.Shades.mod;

// gold with a crown on top and laurel at the ends
final class CrownArt implements Art {
	private static final Ramp VELVET = Ramp.of(0x1c0208, 0x4c0714, 0x8c1226, 0xcc2c3c, 0xf06a68);
	private static final Ramp RUBY = Ramp.shiny(0.5, 10, 0x3a0208, 0x94081c, 0xea1c3a, 0xff7a80);
	private static final Ramp SAPPHIRE = Ramp.shiny(0.5, 10, 0x04104a, 0x0f3cb0, 0x2f7cff, 0x96c8ff);
	private static final double FOOT = 0;

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		c.field((x, y) -> velvet(c, x, y));
		for (int side = -1; side <= 1; side += 2) laurel(c, side < 0 ? 0 : w, side);
		passingLight(c);
		c.flush();
		c.slab(0, -1, w, 0.5, 0.5, GOLD, -0.04);
		c.slab(0, 9.5, w, 11, 0.5, GOLD, -0.08);
		c.slab(-1, -1.5, 1, 11.5, 0.5, GOLD, 0);
		c.slab(w - 1, -1.5, w + 1, 11.5, 0.5, GOLD, 0);
		for (double x : new double[]{-0.5, w + 0.5}) {
			c.ball(x, 5, 2.75, 3, GOLD, 0);
			c.ball(x, 5, 1.75, 2, RUBY, 0.05);
		}
		passingLight(c);
		c.flush();
		crown(c, w / 2.0);
		passingLight(c);
		c.flush();
	}

	private static double[] velvet(Canvas c, double x, double y) {
		double a = mod(x - c.width / 2.0, 12) - 6;
		double b = y - 5;
		return Shades.rgb(Math.abs(Math.abs(a) / 6 + Math.abs(b) / 5 - 0.72) < 0.1 || Math.abs(a) + Math.abs(b) < 1.1 ? 0x43101c : 0x26060f);
	}

	private static void passingLight(Canvas c) {
		c.light(c.time * (c.width + 80) - 40, -5, 5, 0xfff2c0, 16, 0.5);
	}

	private static void laurel(Canvas c, double x, int side) {
		double[][] branch = curve(0.6, 0.5, 20, p(0, 12), p(7.5, 11.5), p(7.5, 2), p(4.5, -2.5));
		for (int i = 0; i < 5; i++) {
			double[] from = branch[2 + i * 4];
			double[] to = branch[3 + i * 4];
			double angle = Math.atan2(to[1] - from[1], to[0] - from[0]);
			leaf(c, x, side, Axis.turned(from[0], from[1], angle + 0.75), 5.2 - i * 0.3);
			if (i > 0) leaf(c, x, side, Axis.turned(from[0], from[1], angle - 0.75), 4.4 - i * 0.2);
		}
		for (double[] point : branch) point[0] = x + side * point[0];
		c.tube(GOLD, -0.15, branch);
	}

	private static void leaf(Canvas c, double x, int side, Axis way, double size) {
		double[] root = mirrored(x, side, way.at(0, 0));
		double[] tip = mirrored(x, side, way.at(size, 0));
		int id = c.newShape();
		c.facet(id, GOLD, -0.3, -0.6, 0.7, 0, root, mirrored(x, side, way.at(size * 0.5, -1.7)), tip);
		c.facet(id, GOLD, 0.45, 0.45, 0.7, -0.02, root, tip, mirrored(x, side, way.at(size * 0.5, 1.7)));
	}

	private static double[] mirrored(double x, int side, double[] point) {
		return p(x + side * point[0], point[1]);
	}

	private static void crown(Canvas c, double middle) {
		c.slab(middle - 5, FOOT - 5, middle + 5, FOOT, 0.5, VELVET, 0);
		spike(c, middle - 5, 6.5, 2.2, PEARL);
		spike(c, middle + 5, 6.5, 2.2, PEARL);
		spike(c, middle, 7.5, 3, RUBY);
		c.slab(middle - 6.5, FOOT - 2, middle + 6.5, FOOT + 1, 0.5, GOLD, 0);
		c.ball(middle, FOOT - 0.5, 1.25, 1, RUBY, 0.05);
		c.ball(middle - 4, FOOT - 0.5, 1, 1, SAPPHIRE, 0.05);
		c.ball(middle + 4, FOOT - 0.5, 1, 1, SAPPHIRE, 0.05);
	}

	private static void spike(Canvas c, double x, double high, double half, Ramp stone) {
		int id = c.newShape();
		c.facet(id, GOLD, -0.5, -0.3, 0.75, 0, p(x - half, FOOT - 1), p(x, FOOT - high), p(x, FOOT - 1));
		c.facet(id, GOLD, 0.5, 0, 0.75, 0, p(x, FOOT - 1), p(x, FOOT - high), p(x + half, FOOT - 1));
		c.ball(x, FOOT - high, 1.25, 1.25, stone, 0.05);
	}
}
