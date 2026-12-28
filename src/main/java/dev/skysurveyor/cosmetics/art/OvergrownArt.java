package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.noise;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;

// every gem at once, grown out of rock
final class OvergrownArt implements Art {
	private static final Ramp[] GEMS = {
			gem(0x04200a, 0x0e5a20, 0x2fae3e, 0x7cf07c, 0xf0fff0), gem(0x3a1402, 0x8a3a06, 0xf28c28, 0xffc36a, 0xfff6dc),
			gem(0x3a2a02, 0x9a7208, 0xf2d33a, 0xfff08a, 0xfffff0), gem(0x050f3a, 0x123a9a, 0x3a6fe0, 0x8ab8ff, 0xf0f7ff),
			gem(0x1c0634, 0x54208a, 0x9b4dca, 0xd59aff, 0xfdf0ff), gem(0x3a0624, 0x94246a, 0xe05aa8, 0xffa6d8, 0xfff0fa),
			gem(0x340408, 0x8a0f1c, 0xe0303a, 0xff8a80, 0xfff0ec), gem(0x2a3a4c, 0x6c86a0, 0xb8cfe4, 0xe8f4ff, 0xffffff),
			gem(0x022a30, 0x0c6a74, 0x3fc1c9, 0xa0f8f4, 0xf4ffff), gem(0x1c2602, 0x4e6a04, 0x8db600, 0xd0f04a, 0xfcffe0)};
	private static final Ramp ROCK = Ramp.of(0x0a0a12, 0x1a1926, 0x302e40, 0x514d62, 0x807b90, 0xb8b4c4);
	// angle, length, how thick and which gem, that one can differ on the right
	private static final double[][] BACK = {{-1.15, 9.5, 3.4, 4, 4}, {0.5, 9, 3.4, 3, 3}, {-0.7, 12.5, 3.8, 0, 0}, {0.05, 12, 3.8, 8, 6}};
	private static final double[][] FRONT = {{-0.35, 9, 3.8, 6, 8}, {0.4, 6, 3, 2, 1}};

	private static Ramp gem(int... colours) {
		return Ramp.shiny(0.55, 14, colours);
	}

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		for (int side = -1; side <= 1; side += 2) {
			double x = side < 0 ? 0 : w;
			for (double[] g : BACK) grow(c, x, 5 + g[0] * 2.4, side < 0 ? Math.PI - g[0] : g[0], g[1], g[2], (int) g[side < 0 ? 3 : 4], -0.08);
			passingLight(c);
			c.flush();
			for (double[] g : FRONT) grow(c, x, 5.5 + g[0] * 3, side < 0 ? Math.PI - g[0] : g[0], g[1], g[2], (int) g[side < 0 ? 3 : 4], 0.04);
			passingLight(c);
			c.flush();
		}
		clusters(c);
		passingLight(c);
		c.flush();
		c.field((x, y) -> {
			double glint = smooth(0.55, 0.75, noise(x * 0.12 + 2, y * 0.2, 6, 32, 32));
			return mix(Shades.rgb(0x13101e), GEMS[(int) (x / 22) % 10].steps()[4], glint * 0.2);
		});
		rock(c);
	}

	private static void grow(Canvas c, double x, double y, double angle, double size, double thick, int gem, double lighter) {
		c.crystal(x, y, angle, size, thick, GEMS[gem], lighter);
	}

	private static void passingLight(Canvas c) {
		c.light(c.time * (c.width + 60) - 30, -4, 5, 0xffffff, 16, 0.6);
	}

	// small ones on the top edge, in groups with rock in between
	private static void clusters(Canvas c) {
		int w = c.width;
		int i = 0;
		for (double x = 9; x < w - 7; x += 15 + chance(i, 3) * 7) {
			double lean = (x - w / 2.0) / w * 0.8;
			grow(c, x + 2, 0.5, -Math.PI / 2 + lean + 0.45, 3.6, 2, (i * 3 + 1) % 10, 0);
			grow(c, x, 0.5, -Math.PI / 2 + lean - 0.1, 4.8 + chance(i, 5) * 1.6, 2.6, (i * 7 + 3) % 10, 0);
			i++;
		}
	}

	private static void rock(Canvas c) {
		int w = c.width;
		c.slab(0, -1, w, 0.5, 0.5, ROCK, 0, (x, y) -> y > -0.5 + noise(x * 0.5, 1, 3) * 1.6 ? Double.NaN : 0);
		c.slab(0, 9.5, w, 11, 0.5, ROCK, 0, (x, y) -> y < 10.5 - noise(x * 0.5, 4, 3) * 1.6 ? Double.NaN : 0);
		c.slab(-1, -1, 1, 11, 0.5, ROCK, 0, (x, y) -> x > 0.2 + noise(3, y * 0.5, 3) ? Double.NaN : 0);
		c.slab(w - 1, -1, w + 1, 11, 0.5, ROCK, 0, (x, y) -> x < w - 0.2 - noise(9, y * 0.5, 3) ? Double.NaN : 0);
		c.flush();
	}
}
