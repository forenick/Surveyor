package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.clamp;
import static dev.skysurveyor.cosmetics.art.Shades.clouds;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
import static dev.skysurveyor.cosmetics.art.Shades.noise;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;
import static dev.skysurveyor.cosmetics.art.Shades.through;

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
	private record Standing(Corpse corpse, double x, double y, double size, int way) {
		boolean near() {
			return size > 9;
		}

		double top() {
			return y + size / 2 - 0.4;
		}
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
		mist(c);
		iceBehind(c);
		Standing[] standing = {new Standing(Corpse.UMBER, -22.6, 3.6, 8.4, 1), new Standing(Corpse.VANGUARD, w + 22.6, 3.2, 8.4, -1),
				new Standing(Corpse.LAPIS, -10, 0.8, 10.4, 1), new Standing(Corpse.TUNGSTEN, w + 10, 0.6, 10.4, -1)};
		for (Standing s : standing) body(c, s);
		c.light(-16, -14, 8, 0xdff2ff, 24, 0.3);
		c.light(w + 16, -14, 8, 0xdff2ff, 24, 0.3);
		c.flush();
		for (Standing s : standing) {
			c.glow(s.x, s.y, s.size * 1.25, s.corpse == Corpse.LAPIS ? 0xbffff0 : s.corpse.glow, 0.1 + 0.36 * lit(c, s.corpse));
			frost(c, s);
		}
		c.field((x, y) -> field(c, x, y));
		frame(c);
		hand(c, Corpse.LAPIS, 0, 1);
		hand(c, Corpse.TUNGSTEN, w, -1);
		iceInFront(c);
		c.light(mod(c.time, 1) * (w + 110) - 55, -5, 5, 0xffffff, 22, 0.75);
		for (Standing s : standing) c.light(s.x, s.y + 12, 4, s.corpse.glow, 14, 0.15 + 0.8 * lit(c, s.corpse));
		c.flush();
		double[][] stars = {{-27, 8, 0.05}, {-16.5, -7, 0.3}, {w * 0.3, -1.8, 0.45}, {w * 0.72, -1.8, 0.62}, {w + 17, -7, 0.8}, {w + 28, 8, 0.93}};
		for (double[] s : stars) c.star(s[0], s[1], 3.6, 0xd8f4ff, c.twinkle(s[2], 7));
		for (int i = 0; i < 30; i++) {
			double age = mod(c.time + chance(i, 2), 1);
			double x = -32 + (w + 64) * chance(i, 6) + Math.sin(age * Shades.TURN + i) * 1.8;
			double y = -15 + age * 32;
			if (x > -1 && x < w + 1 && y > -3) continue;
			c.dot(x, y, i % 4 == 0 ? 2 : 1, 0xf2faff, 0.85 * Math.sin(age * Math.PI));
		}
	}

	private static double[] field(Canvas c, double x, double y) {
		double vein = Math.abs(noise(x * 0.16 + y * 0.12, y * 0.5, 17, 64, 16) - 0.5);
		double[] colour = mix(0x071426, 0x0d2340, noise(x * 0.5, y * 0.9, 5, 64, 16));
		if (vein < 0.018) colour = mix(colour, 0x3f74a8, 0.5);
		for (Corpse corpse : Corpse.values()) {
			double away = Math.abs(x - c.width * (corpse.ordinal() * 0.333)) / (c.width * 0.24);
			if (away < 1) colour = mix(colour, corpse.glow, (1 - away) * 0.2 * lit(c, corpse));
		}
		return colour;
	}

	private static void mist(Canvas c) {
		int w = c.width;
		c.glowing(-34, -9, w + 34, 15, (x, y) -> {
			double sides = smooth(-34, -20, x) * smooth(w + 34, w + 20, x);
			double ends = smooth(-9, -1, y) * smooth(15, 9, y);
			double thick = (clouds(x * 0.12 + 8 * c.time, y * 0.25, 31, 8, 16) - 0.36) * 2.1 * sides * ends;
			return thick < 0.06 ? null : through(mix(0x5f9fe0, 0xdcf2ff, clamp(thick)), Math.floor(clamp(thick) * 7 + 0.5) / 7 * 0.5);
		});
	}

	private static void iceBehind(Canvas c) {
		double[][] spikes = {{26, 15, -1.05, 17, 5.4}, {17, 15, -1.32, 24, 6}, {7, 14, -1.5, 21, 5.6}, {29, 16, -0.42, 8, 5}};
		for (int side = -1; side <= 1; side += 2) spikes(c, side, spikes, -0.2);
		c.light(-12, -10, 6, 0xa8dcff, 22, 0.35);
		c.light(c.width + 12, -10, 6, 0xa8dcff, 22, 0.35);
		c.flush();
	}

	private static void iceInFront(Canvas c) {
		double[][] spikes = {{30, 18.5, -1.2, 9, 4.6}, {25, 19, -1.75, 8, 4.4}, {19, 19.5, -1.35, 10.5, 5}, {13.5, 19.5, -1.8, 7.5, 4.6}, {8, 18.5, -1.3, 8.5, 4.6},
				{3.6, 17, -1.7, 5, 3.6}};
		for (int side = -1; side <= 1; side += 2) {
			spikes(c, side, spikes, 0.03);
			for (int i = 0; i < 6; i++) c.ball((side < 0 ? 0 : c.width) + side * (4 + i * 5), 18.6 + i % 2 * 0.8, 4.2, 1.5, SNOW);
		}
	}

	private static void spikes(Canvas c, int side, double[][] spikes, double lighter) {
		for (double[] s : spikes) c.crystal((side < 0 ? 0 : c.width) + side * s[0], s[1], side < 0 ? Math.PI - s[2] : s[2], s[3], s[4], ICE, lighter);
	}

	private static void body(Canvas c, Standing s) {
		Ramp armour = s.corpse.armour;
		double x = s.x;
		double top = s.top();
		double wide = s.size * 1.02;
		double far = s.near() ? 0 : -0.08;
		int way = s.way;
		c.slab(x - wide / 2, top, x + wide / 2, 17, 0.8, armour, far, (a, b) -> (Math.abs(a - x) < 0.5 ? -0.14 : 0)
				+ (chance((int) Math.floor(a) + 60, (int) Math.floor(b) + 9) - 0.5) * 0.1 + (b < top + 1.3 ? -0.12 : 0));
		limb(c, x - way * (wide / 2 + 1.2), top + 1.2, x - way * (wide / 2 + 1.9), top + 9, s.size * 0.36, armour, far - 0.03);
		if (s.near()) {
			double hand = way > 0 ? 4.2 : c.width - 4.2;
			limb(c, x + way * (wide / 2), top + 2.4, hand - way * 3.4, -0.2, s.size * 0.4, armour, 0.04);
			limb(c, hand - way * 3.6, -0.3, hand, 0.1, 2.1, BONE, 0.1);
		}
		double lit = lit(c, s.corpse);
		head(c, x, s.y - 0.2 * c.wave(1, s.corpse.turn), s.size, way, s.corpse.head, far + (s.corpse == Corpse.LAPIS ? 0.12 * lit : 0));
		c.light(x, s.y - 7, 4, s.corpse.glow, 13, 0.25 + 0.95 * lit);
	}

	// a square arm: a light side and a dark side
	private static void limb(Canvas c, double x0, double y0, double x1, double y1, double thick, Ramp ramp, double lighter) {
		double size = Shades.length(x1 - x0, y1 - y0);
		Axis way = new Axis(x0, y0, (x1 - x0) / size, (y1 - y0) / size);
		double up = way.cos() < 0 ? -thick : thick;
		int id = c.newShape();
		c.facet(id, ramp, -0.25, -0.7, 0.8, lighter + 0.04, way.at(0, -up / 2), way.at(size, -up / 2), way.at(size, up * 0.18), way.at(0, up * 0.18));
		c.facet(id, ramp, 0.35, 0.8, 0.5, lighter, way.at(0, up * 0.18), way.at(size, up * 0.18), way.at(size, up / 2), way.at(0, up / 2));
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

	// over the shoulders and one cheek
	private static void frost(Canvas c, Standing s) {
		int seed = (int) Math.abs(s.x) + 3;
		c.glowing(s.x - s.size * 0.8, s.y - s.size * 0.5, s.x + s.size * 0.8, 17, (x, y) -> {
			double grain = noise(x * 0.55 + 9, y * 0.5, seed);
			double thick = (y - (s.y + s.size * 0.55)) / 9 + grain * 0.8 - 0.5 - smooth(0.45, 0.8, Math.abs(x - s.x) / s.size) + (y < s.y + s.size * 0.4 ? -0.28 : 0);
			return thick < 0.12 ? null : through(mix(0x6fb4ea, 0xeefaff, grain), Math.floor(Math.min(0.72, thick * 1.2) * 6 + 0.5) / 6);
		});
	}

	private static double cracks(double x, double y) {
		double grain = noise(x * 0.35, y * 0.8, 71, 64, 16) - 0.5;
		return Math.abs(grain) < 0.035 ? 0.24 : grain * 0.24;
	}

	private static void frame(Canvas c) {
		int w = c.width;
		c.slab(-1.2, -1.5, w + 1.2, 1, 0.6, ICE, -0.02, GraveTideArt::cracks);
		c.slab(-1.2, 9.1, w + 1.2, 11.2, 0.55, ICE, -0.06, GraveTideArt::cracks);
		c.slab(-1.4, -1.5, 1.4, 11.2, 0.6, ICE, 0, GraveTideArt::cracks);
		c.slab(w - 1.4, -1.5, w + 1.4, 11.2, 0.6, ICE, 0, GraveTideArt::cracks);
		double x = 7;
		for (int i = 0; x < w - 6; i++) {
			c.ball(x, -1.6, 2.3 + chance(i, 5) * 1.6, 0.9 + chance(i, 7), SNOW, 0.05);
			x += 3 + chance(i, 3) * 3.4;
		}
		double[] icicles = w > 70 ? new double[]{4.6, 2.6, 3.8, 1.8, 2.4} : new double[]{4.6, 2.6};
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < icicles.length; i++) {
				double at = side < 0 ? 1.5 + i * 2.5 : w - 1.5 - i * 2.5;
				double[] tip = p(at, 10.9 + icicles[i]);
				c.facet(c.newShape(), ICE, -0.5, -0.2, 0.8, 0.2, p(at - 0.9, 10.9), p(at + 0.1, 10.9), tip);
				c.facet(c.newShape(), ICE, 0.7, 0.1, 0.6, 0.02, p(at + 0.1, 10.9), p(at + 0.9, 10.9), tip);
			}
		}
	}

	private static void hand(Canvas c, Corpse corpse, double x, int way) {
		limb(c, x - way * 3.4, 1.2, x + way * 2.4, -1.4, 4, corpse.armour, 0.06);
		limb(c, x + way * 2.2, -1.5, x + way * 6, -1, 2.1, BONE, 0.12);
	}
}
