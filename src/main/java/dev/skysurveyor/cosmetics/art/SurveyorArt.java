package dev.skysurveyor.cosmetics.art;

import static dev.skysurveyor.cosmetics.art.Lines.arc;
import static dev.skysurveyor.cosmetics.art.Lines.curve;
import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Metals.PEARL;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.clamp;
import static dev.skysurveyor.cosmetics.art.Shades.gradient;
import static dev.skysurveyor.cosmetics.art.Shades.length;
import static dev.skysurveyor.cosmetics.art.Shades.lerp;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
import static dev.skysurveyor.cosmetics.art.Shades.noise;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;
import static dev.skysurveyor.cosmetics.art.Shades.through;

// the spyglass of the logo with the name in its tube
final class SurveyorArt implements Art {
	private static final Ramp BRASS = Ramp.shiny(0.5, 16, 0x1c0f06, 0x4e260a, 0x96500f, 0xd98a2e, 0xf4c94c, 0xfbee8e, 0xfffde8);
	private static final Ramp COPPER = Ramp.shiny(0.35, 22, 0x170a05, 0x45200b, 0x824014, 0xbb6626, 0xe39a48, 0xffd59a);
	private static final Ramp LEATHER = Ramp.shiny(0.12, 22, 0x12060a, 0x2e1218, 0x532630, 0x7e3f39, 0xab625c, 0xdba298);
	private static final Ramp NEEDLE = Ramp.of(0x5a0a08, 0xc0281c, 0xff6a50, 0xffd0c0);
	private static final int[] GLASS = {0x0a2c38, 0x175863, 0x2f8f94, 0x68bdbd, 0xb4f0e6, 0xffffff};
	private static final Ramp[] GEMS = {Ramp.gem(0x7be36a), Ramp.gem(0xf5a32f), Ramp.gem(0xf6e65e), Ramp.gem(0x8fa6ff), Ramp.gem(0xc98af0), Ramp.gem(0xf27be3),
			Ramp.gem(0xff7468), Ramp.gem(0xf2f6f8), Ramp.gem(0xaeb6bb), Ramp.gem(0x4cc9cf), Ramp.gem(0xe3a24b), Ramp.gem(0x6cc46f)};
	private static final double LENS_Y = 5;
	private static final double COMPASS_Y = -7.4;

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		double middle = w / 2.0;
		double lens = w + 17;
		double beam = 0.75 + 0.25 * c.wave(1);
		double shine = c.time * (w + 120) - 60;
		beam(c, lens, beam);
		eyepiece(c);
		bell(c, lens);
		c.light(shine, -8, 5, 0xfff4c0, 24, 0.8);
		c.light(lens + 6, LENS_Y, 4, 0xa8fff0, 17, 0.7 * beam);
		c.light(-20, -9, 6, 0xffd890, 18, 0.35);
		c.flush();
		glass(c, lens);
		c.glow(lens, LENS_Y, 8, 0x7af0e4, 0.16 + 0.12 * beam);
		c.field((x, y) -> map(c, x, y));
		rails(c, middle);
		compassStand(c, middle);
		c.light(shine, -9, 5, 0xfff4c0, 24, 0.85);
		c.light(w + 6, 2, 4, 0xa8fff0, 11, 0.4 * beam);
		c.flush();
		compass(c, middle);
		c.star(lens + 2.4, LENS_Y - 15, 6.2, 0xffd860, 0.62 + 0.38 * c.wave(1, 0.25));
		double[][] stars = {{-24, 0, 0.2}, {-7.8, -1.6, 0.45}, {middle - 5, COMPASS_Y - 5, 0.62}, {w + 9, -4.5, 0.8}, {w * 0.2, -1.4, 0.36}, {w * 0.82, -1.4, 0.7}};
		for (double[] s : stars) c.star(s[0], s[1], 3.8, 0xfff0b0, c.twinkle(s[2], 7));
		dust(c, lens);
	}

	private static void dust(Canvas c, double lens) {
		for (int i = 0; i < 20; i++) {
			double age = mod(c.time + chance(i, 3), 1);
			double across = chance(i, 5) * 2 - 1;
			c.dot(lens + 3 + age * 16, LENS_Y + across * (6 + age * 8) + Math.sin(age * Shades.TURN + i) * 0.8, i % 4 == 0 ? 2 : 1, i % 3 == 0 ? 0xb4f0e6 : 0xffe9a0,
					Math.sin(age * Math.PI) * 0.85);
		}
		for (int i = 0; i < 8; i++) {
			double age = mod(c.time + chance(i, 13), 1);
			c.dot(-26 + (c.width + 40) * chance(i, 15), 1 - age * 14, 1, 0xffd870, Math.sin(age * Math.PI) * 0.6);
		}
	}

	private static void beam(Canvas c, double lens, double strength) {
		c.glowing(lens, -20, c.width + 36, 30, (x, y) -> {
			double part = (x - lens) / 19;
			double across = (y - LENS_Y) / (8.5 + part * 9);
			if (Math.abs(across) > 1) return null;
			double ray = 0.55 + 0.45 * noise((across + 1) * 3.2 + c.time * 8, 2, 33, 8, 8);
			double bright = Math.pow(1 - part, 1.3) * (1 - across * across * 0.6) * ray * 0.8 * strength;
			return bright < 0.03 ? null : through(mix(0x8ff0e8, 0xffe9a0, part), bright);
		});
	}

	// height lines, the light of the lens passes over them
	private static double[] map(Canvas c, double x, double y) {
		double high = noise(x * 0.075 + 3, y * 0.16, 91, 64, 16) * 6 + x * 0.02;
		boolean line = Math.abs(mod(high, 1) - 0.5) > 0.43;
		double lit = smooth(0.2, 0, Math.abs(mod((c.width - x) / (c.width + 40) - c.time, 1) - 0.5));
		double paper = noise(x * 0.1, y * 0.3, 5, 64, 16) + ((int) (x * 2) + (int) (y * 2)) % 2 * 0.04;
		return mix(mix(0x1a0f07, 0x2a190b, paper), 0xb0762a, line ? 0.42 + 0.5 * lit : 0.1 * lit);
	}

	// a turned part of the spyglass. bow bends its side, lean turns it away from the light
	private static void turned(Canvas c, double from, double to, double fromHalf, double toHalf, double bow, double lean, Ramp ramp, double lighter, Canvas.Grain grain) {
		int id = c.newShape();
		c.each(from, -20, to, 30, (x, y, pixel) -> {
			double part = (x - from) / (to - from);
			double across = (y - LENS_Y) / lerp(fromHalf, toHalf, bow == 1 ? part : Math.pow(part, bow));
			if (Math.abs(across) >= 1) return;
			double edge = x - from < 0.55 ? -0.7 : to - x < 0.55 ? 0.7 : 0;
			c.face(pixel, ramp, edge + lean, across, Math.sqrt(1 - across * across) + 0.05, lighter + (grain == null ? 0 : grain.at(x, across)), id);
		});
	}

	private static void turned(Canvas c, double from, double to, double fromHalf, double toHalf, Ramp ramp, Canvas.Grain grain) {
		turned(c, from, to, fromHalf, toHalf, 1, 0, ramp, 0, grain);
	}

	private static double wrap(double x, double across) {
		return (mod(x + across * 1.1, 2.6) < 0.45 ? -0.2 : 0) + (chance((int) Math.floor(x * 2) + 90, (int) Math.floor(across * 12) + 30) - 0.5) * 0.12;
	}

	private static void eyepiece(Canvas c) {
		turned(c, -22.5, -15, 4.1, 4.4, LEATHER, SurveyorArt::wrap);
		turned(c, -25.5, -22, 5.6, 4.6, BRASS, null);
		turned(c, -28.5, -25.2, 4.6, 6.3, 1, 0, BRASS, -0.03, null);
		turned(c, -24.6, -23.8, 6, 6, COPPER, null);
		turned(c, -14, -1.5, 5.9, 6.2, LEATHER, SurveyorArt::wrap);
		turned(c, -16.8, -13.4, 6.9, 6.9, BRASS, (x, across) -> Math.abs(x + 15.1) < 0.45 ? -0.28 : 0);
		turned(c, -9, -6.6, 6.7, 6.7, COPPER, (x, across) -> Math.abs(x + 7.8) < 0.3 ? 0.2 : 0);
		for (int i = 0; i < 4; i++) c.ball(-7.8, 1.2 + i * 2.6, 0.75, 0.75, BRASS, 0.1);
	}

	private static void bell(Canvas c, double lens) {
		int w = c.width;
		turned(c, w + 1, w + 13.5, 6.2, 10.4, 1.7, -0.28, BRASS, 0, (x, across) -> Math.abs(x - w - 5) < 0.4 || Math.abs(x - w - 10.4) < 0.35 ? -0.24 : 0);
		turned(c, w + 6.4, w + 9, 7.4, 8.3, 1, -0.2, COPPER, 0, null);
		c.ball(lens - 1.6, LENS_Y, 5.6, 12.4, COPPER, -0.06);
		c.ball(lens, LENS_Y, 5.8, 12.4, BRASS, 0.04, (a, b) -> {
			double away = length(a, b);
			return away > 0.9 ? 0.1 : away > 0.8 ? -0.2 : -0.05;
		});
	}

	private static void glass(Canvas c, double lens) {
		c.glowing(lens - 4.5, LENS_Y - 10, lens + 4.5, LENS_Y + 10, (x, y) -> {
			double a = (x - lens) / 4.5;
			double b = (y - LENS_Y) / 10;
			double away = length(a, b);
			if (away > 1) return null;
			double light = 0.62 - 0.42 * b - 0.18 * a - (away > 0.84 ? 0.3 : 0);
			if (Math.abs(a * 0.8 + b * 0.45 - lerp(-1.6, 1.6, mod(c.time + 0.1, 1))) < 0.16) light += 0.3;
			if (length(a + 0.28, (b + 0.42) * 1.15) < 0.27) light = 1;
			if (length(a - 0.3, (b - 0.45) * 1.2) < 0.14) light += 0.28;
			return gradient(Math.floor(clamp(light) * 11 + 0.5) / 11, GLASS);
		});
	}

	// a stone for every kind of mineshaft, fewer under a short name
	private static void rails(Canvas c, double middle) {
		int w = c.width;
		c.slab(-1, -0.7, w + 1, 1, 0.4, COPPER, -0.14);
		c.tube(BRASS, p(-1, -1.2, 1.1), p(w + 1, -1.2, 1.1));
		c.slab(-1, 9, w + 1, 10.1, 0.35, COPPER, -0.16);
		c.tube(BRASS, -0.05, (along, across) -> mod(along, 4) < 0.5 ? -0.2 : 0, p(-1, 10.7, 1), p(w + 1, 10.7, 1));
		double first = 4.6;
		double last = middle - 16.5;
		int each = last < first ? 0 : Math.min(6, (int) ((last - first) / 3.7) + 1);
		for (int i = 0; i < each; i++) stone(c, first + i * (last - first) / Math.max(1, each - 1), GEMS[i]);
		for (int i = 0; i < each; i++) stone(c, w - first - i * (last - first) / Math.max(1, each - 1), GEMS[11 - i]);
		for (double x : new double[]{-1.8, w - 1.2}) {
			turned(c, x, x + 3, 7.7, 7.7, BRASS, (at, across) -> Math.abs(at - x - 1.5) < 0.4 ? -0.26 : 0);
			c.ball(x + 1.5, -1.4, 1, 1, COPPER, 0.1);
			c.ball(x + 1.5, 11.4, 1, 1, COPPER, 0.1);
		}
	}

	private static void stone(Canvas c, double x, Ramp gem) {
		c.ball(x, -1.4, 1.95, 2.2, COPPER, -0.24);
		c.facet(c.newShape(), gem, 0.1, 0, 1, -0.12, p(x - 1.4, -1.5), p(x - 0.8, -2.8), p(x + 0.8, -2.8), p(x + 1.4, -1.5));
		c.facet(c.newShape(), gem, 0.4, 0.6, 0.8, -0.04, p(x - 1.4, -1.5), p(x + 1.4, -1.5), p(x, 0.2));
	}

	private static void compassStand(Canvas c, double middle) {
		for (int side = -1; side <= 1; side += 2) {
			c.tube(BRASS, curve(0.7, 1.1, 12, p(middle + side * 14, -1.6), p(middle + side * 11.5, -1.8), p(middle + side * 9, -2.4), p(middle + side * 6.4, -5.4)));
			c.tube(BRASS, 0.03, arc(middle + side * 12.4, -3.7, 2, 0.5, side > 0 ? Math.PI * 0.6 : Math.PI * 0.4, side > 0 ? -Math.PI * 1.2 : Math.PI * 2.2, 0.75, 0.4, 16));
		}
		c.ball(middle, COMPASS_Y, 8.2, 8.2, BRASS, 0, (a, b) -> {
			double away = length(a, b);
			if (away > 0.93) return -0.06;
			if (away > 0.78) return mod(Math.atan2(b, a) / Shades.TURN * 16, 1) < 0.24 ? -0.3 : 0.1;
			return away > 0.7 ? -0.3 : -0.1;
		});
		c.tube(BRASS, p(middle - 1.4, COMPASS_Y - 8, 0.6), p(middle - 1.2, COMPASS_Y - 9.8, 0.6), p(middle + 1.2, COMPASS_Y - 9.8, 0.6), p(middle + 1.4, COMPASS_Y - 8, 0.6));
	}

	private static void compass(Canvas c, double middle) {
		c.glowing(middle - 6, COMPASS_Y - 6, middle + 6, COMPASS_Y + 6, (x, y) -> {
			double a = x - middle;
			double b = y - COMPASS_Y;
			double away = length(a, b);
			if (away > 5.8) return null;
			if (away > 4.9 && mod(Math.atan2(b, a) / Shades.TURN * 8 + 0.07, 1) < 0.14) return Shades.rgb(0xffe9a0);
			boolean rose = Math.min(Math.abs(a), Math.abs(b)) < (5 - Math.max(Math.abs(a), Math.abs(b))) * 0.16;
			return rose ? Shades.rgb(0x4a7a78) : mix(0x164650, 0x081c24, away / 5.8);
		});
		Axis needle = Axis.turned(middle, COMPASS_Y, -0.75 + 0.34 * c.wave(1) + 0.12 * c.wave(3, 0.2));
		double[] one = needle.at(0, 1.35);
		double[] other = needle.at(0, -1.35);
		c.facet(c.newShape(), NEEDLE, 0.1, 0.1, 1, -0.12, one, needle.at(5.2, 0), other);
		c.facet(c.newShape(), PEARL, -0.2, -0.4, 0.8, 0.05, one, needle.at(-5.2, 0), other);
		c.ball(middle, COMPASS_Y, 1, 1, BRASS, 0.15);
		c.flush(false, 0.3);
		c.glowing(middle - 5, COMPASS_Y - 5, middle + 5, COMPASS_Y + 5, (x, y) -> {
			double a = x - middle;
			double b = y - COMPASS_Y;
			double away = length(a, b);
			return away < 5.5 && away > 4.4 && a + b < -5 ? through(Shades.rgb(0xffffff), 0.42) : null;
		});
		c.glow(middle, COMPASS_Y, 12, 0xffcf60, 0.14 + 0.06 * c.wave(1));
	}
}
