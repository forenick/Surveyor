package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Metals.VANGUARD;
import static dev.skysurveyor.cosmetics.art.Shades.add;
import static dev.skysurveyor.cosmetics.art.Shades.mod;

// steel wings and the Vanguard helmet
final class FirstInArt implements Art {
	private static final Ramp STEEL = Ramp.of(0x07121a, 0x1b3844, 0x3c6472, 0x75a0ac, 0xbcdadf, 0xffffff);
	private static final double HELMET_Y = -3.75;

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		wing(c, -1);
		wing(c, 1);
		c.flush();
		c.field((x, y) -> {
			double shine = mod(x * 0.5 - y * 0.2 - c.time * 48, 48);
			double[] base = Shades.rgb(mod(x + y, 8) < 1 ? 0x14343e : 0x0c232b);
			return shine < 5 ? add(base, 1 - Math.abs(shine - 2.5) / 2.5, 8, 30, 34) : base;
		});
		c.slab(0, -1, w, 0.5, 0.5, STEEL, -0.05);
		c.slab(0, 9.5, w, 11, 0.5, STEEL, -0.1);
		c.slab(-1, -1, 1, 11, 0.5, STEEL, 0);
		c.slab(w - 1, -1, w + 1, 11, 0.5, STEEL, 0);
		c.flush();
		helmet(c, w / 2.0);
	}

	private static void wing(Canvas c, int side) {
		double x = side < 0 ? 0 : c.width;
		double flap = 0.08 * c.wave(1);
		for (int i = 0; i < 4; i++) feather(c, x, 3.5 + i * 2, side, -0.95 + i * 0.27 + flap * (1.4 - i * 0.3), 13.5 - i * 1.9, 3.6);
	}

	private static void feather(Canvas c, double x, double y, int side, double angle, double size, double thick) {
		Axis way = Axis.turned(x, y, side < 0 ? Math.PI - angle : angle);
		double[] root = way.at(0, 0);
		double[] tip = way.at(size, 0);
		int id = c.newShape();
		c.facet(id, STEEL, -0.3, -0.6, 0.7, 0.05, way.at(0, -side * thick * 0.5), way.at(size * 0.7, -side * thick * 0.55), tip, root);
		c.facet(id, STEEL, 0.3, 0.6, 0.7, 0, root, tip, way.at(size * 0.7, side * thick * 0.55), way.at(0, side * thick * 0.5));
	}

	private static boolean slot(double a, double b) {
		return b > -0.2 && b < 0.12 && Math.abs(a) < 0.8 || b >= 0.1 && Math.abs(a) < 0.24;
	}

	private static double side(double b) {
		return b < -0.55 ? 1 - Math.pow((-0.55 - b) / 0.45, 2) * 0.4 : b > 0.5 ? 1 - (b - 0.5) * 0.45 : 1;
	}

	private static void helmet(Canvas c, double x) {
		double halfWide = 4.25;
		double halfHigh = 4.75;
		int id = c.newShape();
		c.each(x - halfWide, HELMET_Y - halfHigh, x + halfWide, HELMET_Y + halfHigh, (px, py, pixel) -> {
			double a = (px - x) / halfWide;
			double b = (py - HELMET_Y) / halfHigh;
			if (Math.abs(a) > side(b)) return;
			double lighter = slot(a, b) ? -1 : Math.abs(a) < 0.2 && b < -0.2 ? 0.26 : 0.08 - b * 0.1;
			c.face(pixel, VANGUARD, a * 0.9, b * 0.5, 0.9, lighter, id);
		});
		c.flush();
	}
}
