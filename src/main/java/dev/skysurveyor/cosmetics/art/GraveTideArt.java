package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
import static dev.skysurveyor.cosmetics.art.Shades.noise;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;

// the four corpses of a mineshaft, frozen into the plate
final class GraveTideArt implements Art {
	private static final Ramp ICE = Ramp.shiny(0.6, 12, 0x071c3e, 0x12407c, 0x2b74bd, 0x62aae6, 0xa9dafa, 0xffffff);
	private static final Ramp SNOW = Ramp.of(0x54749e, 0x8fb2d6, 0xc8dff2, 0xeef8ff, 0xffffff);
	private static final Ramp BONE = Ramp.of(0x1c1208, 0x4a3218, 0x80602f, 0xb18d4e, 0xdabd7e);
	private static final Ramp LANTERN = Ramp.of(0x2f6468, 0x5c9c98, 0x94cdc0, 0xcdeee0, 0xffffff);
	private static final Ramp IRON = Ramp.shiny(0.35, 22, 0x1c2030, 0x454d68, 0x767f9e, 0xa4abc4, 0xced2e2, 0xffffff);

	private enum Side {
		FRONT, TOP, SIDE
	}

	// lit is how much lighter, NaN for a hole in the helmet
	private record Skin(Ramp ramp, double lit) {
	}

	private interface Head {
		Skin at(int x, int y, Side side);
	}

	private enum Corpse {
		LAPIS(Ramp.of(0x04043c, 0x0a0c8c, 0x1a22e0, 0x4a5cff, 0xa4b6ff), 0x5a7cff, 0, GraveTideArt::lantern),
		UMBER(Ramp.of(0x2a0800, 0x6e1a00, 0xc23a06, 0xf06a22, 0xffb074), 0xff7a26, 0.25, GraveTideArt::cap),
		TUNGSTEN(Ramp.of(0x26303e, 0x5a6a80, 0x94a8bf, 0xcbe0f4, 0xffffff), 0xcfe0ff, 0.5, GraveTideArt::ironHelmet),
		VANGUARD(Ramp.of(0x06143c, 0x123a8c, 0x2b78e8, 0x62a8ff, 0xc0e2ff), 0x38d4ff, 0.75, GraveTideArt::blueHelmet);

		final Ramp armour;
		final int glow;
		final double turn;
		final Head head;

		Corpse(Ramp armour, int glow, double turn, Head head) {
			this.armour = armour;
			this.glow = glow;
			this.turn = turn;
			this.head = head;
		}
	}

	// way is where it looks: 1 to the right
	private record Standing(Corpse corpse, double x, double y, int way) {
	}

	private static Skin lantern(int x, int y, Side side) {
		int spot = (x + y * 3) % 5;
		if (x == 0 || y == 0 || x == 7 || y == 7) return new Skin(LANTERN, -0.3);
		if ((x == 3 || x == 4) && (y == 3 || y == 4)) return new Skin(LANTERN, 0.4);
		return new Skin(LANTERN, spot == 0 ? -0.1 : spot == 2 ? 0.22 : 0.08);
	}

	private static Skin cap(int x, int y, Side side) {
		Ramp leather = Corpse.UMBER.armour;
		if (side == Side.TOP) return new Skin(leather, 0.04);
		if (side == Side.SIDE) return new Skin(leather, y > 4 ? Double.NaN : y == 4 ? -0.16 : 0);
		boolean covered = y < 3 || y < 7 && (x == 0 || x == 7) || y == 3 && (x < 2 || x > 5);
		if (covered) return new Skin(leather, y == 2 ? -0.14 : y == 0 ? 0.1 : 0);
		return new Skin(BONE, x == 3 || x == 4 ? 0.02 : -0.62);
	}

	private static Skin ironHelmet(int x, int y, Side side) {
		boolean middle = x == 3 || x == 4;
		if (side == Side.TOP) return new Skin(IRON, middle ? -0.2 : 0.04);
		if (y == 4) return new Skin(IRON, -0.9);
		if (y == 6 && side == Side.FRONT && (x == 1 || x == 3 || x == 4 || x == 6)) return new Skin(IRON, -0.8);
		return new Skin(IRON, y == 3 ? 0.12 : y < 2 && middle ? -0.22 : y > 4 ? -0.1 : 0.04);
	}

	private static Skin blueHelmet(int x, int y, Side side) {
		Ramp blue = Metals.VANGUARD;
		boolean middle = x == 3 || x == 4;
		if (side == Side.TOP) return new Skin(blue, middle ? 0.3 : 0.1);
		if (y == 3 && (side == Side.FRONT || x < 2) || y > 3 && side == Side.FRONT && middle) return new Skin(blue, -0.9);
		return new Skin(blue, 0.2 - y * 0.06 + (side == Side.FRONT && middle ? 0.2 : 0));
	}

	// they light up one after the other
	private static double lit(Canvas c, Corpse corpse) {
		return smooth(0.24, 0, Math.abs(mod(c.time - corpse.turn + 0.5, 1) - 0.5));
	}

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		Standing[] standing = {new Standing(Corpse.UMBER, -10, 1.5, 1), new Standing(Corpse.VANGUARD, w + 10, 1.5, -1),
				new Standing(Corpse.LAPIS, -5, 2.5, 1), new Standing(Corpse.TUNGSTEN, w + 5, 2.5, -1)};
		for (Standing s : standing) body(c, s);
		c.flush();
		c.field((x, y) -> field(c, x, y));
		frame(c);
		ice(c);
		c.flush();
	}

	private static double[] field(Canvas c, double x, double y) {
		double[] colour = Shades.rgb(Math.abs(noise(x * 0.16 + y * 0.12, y * 0.5, 17, 64, 16) - 0.5) < 0.02 ? 0x1f4468 : 0x0a1a30);
		for (Corpse corpse : Corpse.values()) {
			double away = Math.abs(x - c.width * (corpse.ordinal() * 0.333)) / (c.width * 0.24);
			if (away < 1) colour = mix(colour, corpse.glow, (1 - away) * 0.14 * lit(c, corpse));
		}
		return colour;
	}

	private static void ice(Canvas c) {
		double[][] spikes = {{12.5, 12.5, -1.2, 6, 3}, {8.5, 12.5, -1.75, 4.5, 2.6}, {4, 12.5, -1.35, 5, 2.8}};
		for (int side = -1; side <= 1; side += 2) {
			for (double[] s : spikes) c.crystal((side < 0 ? 0 : c.width) + side * s[0], s[1], side < 0 ? Math.PI - s[2] : s[2], s[3], s[4], ICE, 0);
		}
	}

	private static void body(Canvas c, Standing s) {
		double lit = lit(c, s.corpse);
		c.slab(s.x - 4, s.y + 4, s.x + 4, 12, 0.5, s.corpse.armour, -0.04, (x, y) -> y < s.y + 5 ? -0.16 : 0);
		head(c, s.x, s.y, 8, s.way, s.corpse.head, 0.12 * lit);
		c.light(s.x, s.y - 5, 4, s.corpse.glow, 9, 0.7 * lit);
	}

	// a block seen a little from the side: front, side and top, 8 by 8 pixels each
	private static void head(Canvas c, double x, double y, double size, int way, Head head, double lighter) {
		int id = c.newShape();
		double half = size / 2;
		double deepX = size * 0.34 * way;
		double deepY = size * 0.26;
		c.each(x - size, y - size, x + size, y + size, (px, py, pixel) -> {
			double a = (px - x + half) / size;
			double b = (py - y + half) / size;
			if (in(a) && in(b)) {
				paint(c, pixel, head.at((int) (a * 8), (int) (b * 8), Side.FRONT), -0.12, -0.1, 1, lighter + 0.06, id);
				return;
			}
			double deep = (y - half - py) / deepY;
			a = (px - x + half - deepX * deep) / size;
			if (in(deep) && in(a)) {
				paint(c, pixel, head.at((int) (a * 8), 7 - (int) (deep * 8), Side.TOP), -0.2, -1, 0.4, lighter + 0.04, id);
				return;
			}
			deep = (px - (x + way * half)) / deepX;
			b = (py - y + half + deepY * deep) / size;
			if (in(deep) && in(b)) paint(c, pixel, head.at((int) (deep * 8), (int) (b * 8), Side.SIDE), way * 0.9, 0.1, 0.35, lighter, id);
		});
	}

	private static boolean in(double part) {
		return part >= 0 && part < 1;
	}

	private static void paint(Canvas c, int pixel, Skin skin, double faceX, double faceY, double faceZ, double lighter, int id) {
		if (!Double.isNaN(skin.lit)) c.face(pixel, skin.ramp, faceX, faceY, faceZ, lighter + skin.lit, id);
	}

	private static void frame(Canvas c) {
		int w = c.width;
		c.slab(0, -1, w, 0.5, 0.5, ICE, 0);
		c.slab(0, 9.5, w, 11, 0.5, ICE, -0.06);
		c.slab(-1, -1, 1, 11, 0.5, ICE, 0);
		c.slab(w - 1, -1, w + 1, 11, 0.5, ICE, 0);
		for (int i = 0; i * 17 < w - 14; i++) c.ball(9 + i * 17 + chance(i, 3) * 6, -1, 3 + chance(i, 5) * 2, 1.25, SNOW, 0.05);
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 3; i++) {
				double at = side < 0 ? 4 + i * 3 : w - 4 - i * 3;
				c.facet(c.newShape(), ICE, -0.3, 0, 0.9, 0.05, p(at - 1, 10.75), p(at + 1, 10.75), p(at, 14 - i % 2 * 1.2));
			}
		}
	}
}
