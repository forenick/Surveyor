package dev.skysurveyor.cosmetics.art;

import java.util.ArrayList;
import java.util.List;

import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.clouds;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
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
	private static final double[][] BACK = {{-1.28, 15, 3.4, 4, 4}, {0.62, 12.5, 3.2, 3, 3}, {-0.98, 20, 4.2, 0, 0}, {0.3, 18.5, 4, 8, 8}, {-0.66, 17, 4, 6, 6},
			{-0.02, 22, 4.8, 3, 4}, {-0.34, 24, 5, 4, 8}};
	private static final double[][] FRONT = {{-1.12, 9.5, 3, 2, 2}, {0.75, 8.5, 3, 5, 5}, {-0.72, 12, 3.4, 1, 1}, {0.42, 11.5, 3.4, 9, 9}, {0.04, 13.5, 3.8, 7, 7},
			{-0.4, 12.5, 3.6, 5, 3}};

	private record Tip(double[] at, int gem) {
	}

	private static Ramp gem(int... colours) {
		return Ramp.shiny(0.55, 14, colours);
	}

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		List<Tip> tips = new ArrayList<>();
		c.field((x, y) -> {
			double glint = smooth(0.55, 0.75, noise(x * 0.12 + 2, y * 0.2, 6, 32, 32));
			return mix(mix(0x0b0a14, 0x1a1728, clouds(x * 0.2, y * 0.35, 21, 32, 32)), GEMS[(int) (x / 22) % 10].steps()[5], glint * 0.28);
		});
		for (int side = -1; side <= 1; side += 2) {
			double x = side < 0 ? 1 : w - 1;
			for (double[] g : BACK) grow(c, tips, x, 5 + g[0] * 1.4, side < 0 ? Math.PI - g[0] : g[0], g[1], g[2], (int) g[side < 0 ? 3 : 4], -0.1);
			passingLight(c);
			c.light(x + side * 3, 5, 3, 0xd8b0ff, 10, 0.5);
			c.flush();
			for (double[] g : FRONT) grow(c, tips, x + side * 0.5, 5 + g[0] * 2, side < 0 ? Math.PI - g[0] : g[0], g[1], g[2], (int) g[side < 0 ? 3 : 4], 0.04);
			passingLight(c);
			c.flush();
		}
		edges(c, tips);
		passingLight(c);
		c.flush();
		rock(c);
		passingLight(c);
		c.flush();
		for (int i = 0; i < tips.size(); i++) {
			if (chance(i, 11) > 0.52) continue;
			double[] tip = tips.get(i).at;
			c.star(tip[0], tip[1], 3.4 + chance(i, 2) * 2, GEMS[tips.get(i).gem].steps()[8], c.twinkle(chance(i, 4), 7));
		}
		c.glow(-4, 4, 17, 0xb98aff, 0.2 + 0.06 * c.wave(1));
		c.glow(w + 4, 4, 17, 0xb98aff, 0.2 + 0.06 * c.wave(1));
		for (int i = 0; i < 18; i++) {
			double age = mod(c.time + chance(i, 3), 1);
			int side = i % 2 == 0 ? 1 : -1;
			c.dot((side < 0 ? -2 : w + 2) + side * (3 + 17 * chance(i, 6)) + Math.sin(age * 6 + i), 7 - age * 16, 1, GEMS[i % 10].steps()[7], Math.sin(age * Math.PI) * 0.9);
		}
	}

	private static void grow(Canvas c, List<Tip> tips, double x, double y, double angle, double size, double thick, int gem, double lighter) {
		tips.add(new Tip(c.crystal(x, y, angle, size, thick, GEMS[gem], lighter), gem));
	}

	private static void passingLight(Canvas c) {
		int way = c.width + 90;
		c.light(c.time * way - 45, -6, 5, 0xffffff, 30, 0.85);
		c.light(mod(c.time + 0.5, 1) * way - 45, -6, 5, 0xffffff, 26, 0.6);
	}

	private static void edges(Canvas c, List<Tip> tips) {
		int w = c.width;
		double x = 9;
		for (int i = 0; x < w - 7; i++) {
			double outward = Math.abs(x - w / 2.0) / (w / 2.0);
			double size = (3.6 + chance(i, 5) * 3.8) * (0.6 + 0.75 * outward);
			double angle = -Math.PI / 2 + (x - w / 2.0) / w * 0.9 + (chance(i, 8) - 0.5) * 0.7;
			grow(c, tips, x, 0.6, angle, size + 1.2, 2.3 + chance(i, 2), (i * 7 + 3) % 10, 0);
			if (i % 3 == 0) grow(c, tips, x + 1.6, 0.8, angle + 0.5, size * 0.62 + 1, 1.5, (i * 3 + 1) % 10, 0);
			x += 4.2 + chance(i, 3) * 3.6;
		}
		for (int i = 0; i < 7; i++) {
			double turn = 0.55 * (1 - i * 0.08);
			grow(c, tips, 2 + i * 2.6, 9.4, Math.PI / 2 + turn, 4.6 - i * 0.42, 1.8, (i * 3 + 1) % 10, -0.06);
			grow(c, tips, w - 2 - i * 2.6, 9.4, Math.PI / 2 - turn, 4.6 - i * 0.42, 1.8, (i * 3 + 5) % 10, -0.06);
		}
	}

	// with a rough inside edge
	private static double rough(double x, double y, boolean hole) {
		return hole ? Double.NaN : (noise(x * 0.8, y * 0.9, 31) - 0.5) * 0.5;
	}

	private static void rock(Canvas c) {
		int w = c.width;
		c.slab(-0.8, -1.1, w + 0.8, 1, 0.7, ROCK, 0, (x, y) -> rough(x, y, y > 0.4 + noise(x * 0.5, 1, 3) * 0.9));
		c.slab(-0.8, 9.2, w + 0.8, 10.9, 0.6, ROCK, -0.05, (x, y) -> rough(x, y, y < 9.8 - noise(x * 0.5, 4, 3) * 0.8));
		c.slab(-1.4, -1.1, 1.9, 10.9, 0.7, ROCK, 0, (x, y) -> rough(x, y, x > 1.2 + noise(3, y * 0.5, 3) * 0.8));
		c.slab(w - 1.9, -1.1, w + 1.4, 10.9, 0.7, ROCK, 0, (x, y) -> rough(x, y, x < w - 1.2 - noise(9, y * 0.5, 3) * 0.8));
		int i = 0;
		for (double x = 5; x < w - 3; x += 5.5) {
			Ramp gem = GEMS[i++ * 3 % 10];
			c.facet(c.newShape(), gem, -0.1, -0.7, 0.7, 0.12, p(x - 1, -0.1), p(x, -0.95), p(x + 1, -0.1));
			c.facet(c.newShape(), gem, 0.2, 0.6, 0.7, 0.08, p(x - 1, -0.1), p(x + 1, -0.1), p(x, 0.7));
		}
	}
}
