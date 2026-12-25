package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Metals.PEARL;
import static dev.skysurveyor.cosmetics.art.Shades.clamp;
import static dev.skysurveyor.cosmetics.art.Shades.gradient;
import static dev.skysurveyor.cosmetics.art.Shades.length;
import static dev.skysurveyor.cosmetics.art.Shades.lerp;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
import static dev.skysurveyor.cosmetics.art.Shades.noise;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;

// the spyglass of the logo with the name in its tube
final class SurveyorArt implements Art {
	private static final Ramp BRASS = Ramp.shiny(0.25, 16, 0x1c0f06, 0x4e260a, 0x96500f, 0xd98a2e, 0xf4c94c, 0xfbee8e);
	private static final Ramp COPPER = Ramp.of(0x170a05, 0x45200b, 0x824014, 0xbb6626, 0xe39a48);
	private static final Ramp LEATHER = Ramp.of(0x12060a, 0x2e1218, 0x532630, 0x7e3f39, 0xab625c);
	private static final Ramp NEEDLE = Ramp.of(0x5a0a08, 0xc0281c, 0xff6a50);
	private static final int[] GLASS = {0x0a2c38, 0x175863, 0x2f8f94, 0x68bdbd, 0xb4f0e6, 0xffffff};
	private static final double MIDDLE = 5;
	private static final double COMPASS_Y = -3.25;

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		c.field((x, y) -> map(c, x, y));
		c.slab(0, -1, w, 0.5, 0.5, BRASS, -0.04);
		c.slab(0, 9.5, w, 11, 0.5, BRASS, -0.08);
		eyepiece(c);
		bell(c, w);
		for (double x : new double[]{-1.5, w - 0.5}) turned(c, x, x + 2, 6.5, 6.5, BRASS, 0);
		c.ball(w / 2.0, COMPASS_Y, 4.75, 4.75, BRASS, 0);
		c.flush();
		glass(c, w + 9);
		compass(c, w / 2.0);
	}

	// height lines, the light of the lens passes over them
	private static double[] map(Canvas c, double x, double y) {
		double high = noise(x * 0.075 + 3, y * 0.16, 91, 64, 16) * 6 + x * 0.02;
		boolean line = Math.abs(mod(high, 1) - 0.5) > 0.43;
		double lit = smooth(0.2, 0, Math.abs(mod((c.width - x) / (c.width + 40) - c.time, 1) - 0.5));
		return mix(0x22140a, 0xb0762a, line ? 0.4 + 0.35 * lit : 0);
	}

	// a turned part of the spyglass
	private static void turned(Canvas c, double from, double to, double fromHalf, double toHalf, Ramp ramp, double lighter) {
		int id = c.newShape();
		c.each(from, -10, to, 20, (x, y, pixel) -> {
			double across = (y - MIDDLE) / lerp(fromHalf, toHalf, (x - from) / (to - from));
			if (Math.abs(across) < 1) c.face(pixel, ramp, 0, across, Math.sqrt(1 - across * across) + 0.05, lighter, id);
		});
	}

	private static void eyepiece(Canvas c) {
		turned(c, -8.5, -1.5, 4.5, 4.5, LEATHER, 0.04);
		turned(c, -6, -4.5, 5, 5, COPPER, 0.04);
		turned(c, -10.5, -8.5, 5.5, 5.5, BRASS, 0);
		turned(c, -12, -10.5, 4.5, 4.5, COPPER, 0);
	}

	private static void bell(Canvas c, int w) {
		turned(c, w + 1.5, w + 8.5, 5, 7, COPPER, 0.06);
		turned(c, w + 4, w + 5.5, 6, 6.4, BRASS, 0);
		c.ball(w + 9, MIDDLE, 3.5, 8, BRASS, 0);
	}

	private static void glass(Canvas c, double x) {
		c.glowing(x - 2.4, MIDDLE - 6.5, x + 2.4, MIDDLE + 6.5, (px, py) -> {
			double a = (px - x) / 2.4;
			double b = (py - MIDDLE) / 6.5;
			if (length(a, b) > 1) return null;
			double light = 0.55 - 0.4 * b - 0.15 * a;
			if (Math.abs(a * 0.5 + b * 0.6 - lerp(-2.6, 2.6, c.time)) < 0.2) light += 0.35;
			if (length((a + 0.25) * 0.8, b + 0.45) < 0.24) light = 1;
			return gradient(Math.floor(clamp(light) * 5 + 0.5) / 5, GLASS);
		});
	}

	private static void compass(Canvas c, double middle) {
		c.glowing(middle - 3.5, COMPASS_Y - 3.5, middle + 3.5, COMPASS_Y + 3.5, (x, y) -> {
			double away = length(x - middle, y - COMPASS_Y);
			return away > 3.4 ? null : mix(0x1c5058, 0x0a222c, smooth(-3, 3, y - COMPASS_Y));
		});
		Axis needle = Axis.turned(middle, COMPASS_Y, -0.75 + 0.34 * c.wave(1) + 0.12 * c.wave(3, 0.2));
		double[] one = needle.at(0, 0.9);
		double[] other = needle.at(0, -0.9);
		c.facet(c.newShape(), NEEDLE, 0, 0, 1, 0, one, needle.at(3.1, 0), other);
		c.facet(c.newShape(), PEARL, 0, 0, 1, 0, one, needle.at(-3.1, 0), other);
		c.flush(false, 0.3);
	}
}
