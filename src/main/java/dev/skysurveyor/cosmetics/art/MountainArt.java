package dev.skysurveyor.cosmetics.art;

import java.util.ArrayList;
import java.util.List;

import static dev.skysurveyor.cosmetics.art.Shades.add;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.gradient;
import static dev.skysurveyor.cosmetics.art.Shades.length;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
import static dev.skysurveyor.cosmetics.art.Shades.noise;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;
import static dev.skysurveyor.cosmetics.art.Shades.through;

// the heart of the /hotm menu in a mountain at night
final class MountainArt implements Art {
	private static final Ramp PEAK = Ramp.of(0x060f1c, 0x0f2237, 0x19354f, 0x294c65, 0x41677d, 0x7ba4b6);
	private static final Ramp SNOW = Ramp.of(0x3d6f8c, 0x6fa4bc, 0xa9d2df, 0xddf4f8, 0xffffff);
	private static final Ramp HEART = Ramp.shiny(0.7, 10, 0x420069, 0x8a00a0, 0xd400d0, 0xff3cff, 0xffd0ff);
	private static final Ramp STONE = Ramp.shiny(0.3, 22, 0x071320, 0x12293e, 0x1f4560, 0x366a86, 0x62a0b8, 0xc4eef6);
	private static final double HEART_Y = -5;

	private record Peak(double x, double high, double steep) {
	}

	private record Rune(int pixel, double x) {
	}

	private static double beat(Canvas c) {
		return Math.pow(Math.max(0, c.wave(2)), 3) * 0.6 + Math.pow(Math.max(0, c.wave(2, -0.12)), 3) * 0.4;
	}

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		double middle = w / 2.0;
		double beat = beat(c);
		sky(c);
		c.field((x, y) -> night(c, x, y));
		List<Rune> runes = range(c);
		c.light(middle, -3.4, 4, 0xff30ff, 16, 0.7 + 1.2 * beat);
		c.light(middle - 26, -13, 8, 0xe050ff, 34, 0.36);
		c.light(middle + 30, -13, 8, 0xc850ff, 34, 0.36);
		c.light(-14, -12, 8, 0xff50ff, 22, 0.35);
		c.light(w + 14, -12, 8, 0xff50ff, 22, 0.35);
		c.flush();
		for (Rune rune : runes) {
			double lit = smooth(0.3, 0, Math.abs(mod(Math.abs(rune.x - middle) / (w * 0.8) - c.time * 2, 1) - 0.5));
			c.cover(rune.pixel, mix(0x00868e, 0xa8ffff, lit), 0.75 + 0.25 * lit);
		}
		c.glow(-13, 4, 12, 0x00e8ff, 0.14 + 0.1 * beat);
		c.glow(w + 13, 4, 12, 0x00e8ff, 0.14 + 0.1 * beat);
		frame(c, middle, beat);
		heart(c, middle, 1.5 + 0.16 * beat);
		c.glow(middle, HEART_Y, 13, 0xff30ff, 0.3 + 0.5 * beat);
		c.star(middle - 2.1, HEART_Y - 2.2, 2.6, 0xffd8ff, 0.35 + 0.6 * beat);
		for (int i = 0; i < 20; i++) {
			double age = mod(c.time + chance(i, 2), 1);
			double x = -22 + (w + 44) * chance(i, 6) + Math.sin(age * 5 + i) * 2 - age * 5;
			double y = -14 + age * 24;
			if (x > -1 && x < w + 1 && y > -2) continue;
			c.dot(x, y, i % 6 == 0 ? 2 : 1, 0xeaf4ff, 0.8 * Math.sin(age * Math.PI));
		}
	}

	private static void sky(Canvas c) {
		int w = c.width;
		double turn = Shades.TURN * c.time;
		c.glowing(-26, -Canvas.ABOVE, w + 26, 2, (x, y) -> {
			double foot = -3.5 + Math.sin(x * 0.055 + turn) * 2.6 + Math.sin(x * 0.13 - turn * 2 + 1) * 1.3;
			double high = (foot - y) / 15;
			if (high < -0.14 || high > 1) return null;
			double ray = (0.6 + 0.4 * noise(x * 0.8 + 16 * c.time, 1, 7, 16, 16)) * (0.86 + 0.14 * Math.sin(x * 0.6 + turn * 2));
			double bright = (high < 0 ? 1 + high * 7 : Math.pow(1 - high, 1.6)) * ray * smooth(-24, 2, x) * smooth(w + 24, w - 2, x);
			return through(gradient(high * 1.15, 0x7dfcff, 0xc860ff, 0xff30ff, 0xc300c0, 0x6e008a), Math.floor(bright * 9 + 0.5) / 9 * 0.9);
		});
		for (int i = 0; i < 20; i++) {
			c.dot(-20 + (w + 40) * chance(i, 3), -3 - 17 * chance(i, 5), 1, 0xffffff, (0.35 + 0.65 * Math.abs(c.wave(1, chance(i, 7)))) * 0.9);
		}
	}

	private static double[] night(Canvas c, double x, double y) {
		double ridge = 5.2 + 2.6 * noise(x * 0.11, 1, 5) + 1.2 * noise(x * 0.4, 2, 5);
		if (y > ridge) return mix(0x142c40, 0x0a1826, (y - ridge) / 4);
		if (chance((int) Math.floor(x * 2), (int) Math.floor(y * 2) + 77) < 0.012) return new double[]{70, 80, 130};
		return add(mix(0x10061e, 0x360a48, y / 9), Math.max(0, Math.sin(x * 0.07 + Shades.TURN * c.time + y * 0.2)) * (1 - y / 9), 26, 4, 30);
	}

	private static List<Peak> peaks(int w) {
		double middle = w / 2.0;
		List<Peak> peaks = new ArrayList<>(List.of(new Peak(middle, 16, 0.92), new Peak(middle - 10, 8, 0.8), new Peak(middle + 11.5, 8.8, 0.84),
				new Peak(middle - 20, 5.4, 0.7), new Peak(middle + 23, 5, 0.7), new Peak(-7.5, 11.5, 1.35), new Peak(-15, 6.4, 1.15), new Peak(-20.5, 1.2, 1.1),
				new Peak(w + 8, 10.6, 1.3), new Peak(w + 15.5, 7, 1.15), new Peak(w + 21, 1.6, 1.1), new Peak(4, 5, 0.8), new Peak(w - 5, 4.6, 0.8)));
		int i = 0;
		for (double x = middle - 31; x > 12; x -= 9) peaks.add(new Peak(x, 2.8 + chance(i++, 4) * 1.6, 0.6));
		i = 0;
		for (double x = middle + 33; x < w - 12; x += 9) peaks.add(new Peak(x, 2.8 + chance(i++, 9) * 1.6, 0.6));
		return peaks;
	}

	// every point belongs to the peak that is highest there
	private static List<Rune> range(Canvas c) {
		int w = c.width;
		List<Peak> peaks = peaks(w);
		int[] ids = new int[peaks.size()];
		for (int i = 0; i < ids.length; i++) ids[i] = c.newShape();
		List<Rune> runes = new ArrayList<>();
		c.each(-26, -14, w + 26, 11.2, (x, y, pixel) -> {
			boolean outside = x < -1 || x > w + 1;
			double ground = outside ? 11.2 - Math.max(0, (x < 0 ? -x : x - w) - 4) * 0.42 + (noise(x * 0.9, 3, 29) - 0.5) * 2.4 : 0.4;
			if (y > ground) return;
			int best = highest(peaks, x, y, w, outside);
			if (best < 0) return;
			Peak peak = peaks.get(best);
			double deep = y + peak.high - 0.4;
			double crest = peak.x + Math.sin(deep * 1.15 + best) * 0.75 + (noise(deep * 0.9, best, 3) - 0.5) * 2.2 + deep * 0.12;
			boolean left = x < crest;
			double rough = noise(x * 0.7 + deep * 0.5 * (left ? 1 : -1), deep * 0.55, 19);
			double snow = peak.high * 0.42 + 1 + (noise(x * 1.1, best, 23) - 0.5) * 4.2 - Math.abs(x - peak.x) * 0.12;
			c.face(pixel, deep < snow ? SNOW : PEAK, left ? -0.75 : 0.85, left ? -0.45 : -0.1, 0.6 + rough * 0.3, (rough - 0.5) * 0.34 + (deep < snow ? 0.06 : 0),
					ids[best]);
			if (outside && deep > snow + 1 && Math.abs(noise(x * 0.17 + 3.3, deep * 0.19, 57) - 0.5) < 0.022) runes.add(new Rune(pixel, x));
		});
		return runes;
	}

	private static int highest(List<Peak> peaks, double x, double y, int w, boolean outside) {
		double most = -1;
		int best = 0;
		for (int i = 0; i < peaks.size(); i++) {
			Peak peak = peaks.get(i);
			boolean beside = peak.x < 0 || peak.x > w;
			if (beside != outside && Math.abs(x - peak.x) > 9) continue;
			double over = peak.high - Math.abs(x - peak.x) * peak.steep + (noise(x * 0.9, i, 13) - 0.5) * 1.5 + y - (beside ? 0.5 : 0.4);
			if (over <= most) continue;
			most = over;
			best = i;
		}
		return most < 0 ? -1 : best;
	}

	// cut stone with the perks of the tree in it
	private static void frame(Canvas c, double middle, double beat) {
		int w = c.width;
		c.slab(-1, -0.7, w + 1, 1, 0.5, STONE);
		c.slab(-1, 9.1, w + 1, 11, 0.55, STONE, -0.06);
		c.slab(-1.4, -0.7, 1.6, 11, 0.55, STONE);
		c.slab(w - 1.6, -0.7, w + 1.4, 11, 0.55, STONE);
		List<Double> perks = new ArrayList<>();
		for (double x = middle % 8; x < w - 3; x += 8) if (x > 3) perks.add(x);
		for (double x : perks) c.slab(x - 1, 9.2, x + 1, 10.9, 0.35, PEAK, -0.1);
		c.light(middle, 11, 3, 0xff30ff, 12, beat);
		c.flush();
		for (double x : perks) {
			double lit = smooth(0.3, 0, Math.abs(mod(Math.abs(x - middle) / (w * 0.55) - c.time * 2, 1) - 0.15));
			c.glowing(x - 0.5, 9.55, x + 0.5, 10.55, (px, py) -> mix(0x19a0b4, 0xe8ffff, lit));
			c.glow(x, 10, 3, 0x4deaff, 0.16 + 0.5 * lit);
		}
	}

	private static void heart(Canvas c, double middle, double size) {
		c.glowing(middle - 7, HEART_Y - 6.5, middle + 7, HEART_Y + 5.6, (x, y) -> {
			double away = length((x - middle) / 6.2, (y - HEART_Y) / 5.5) + (noise(x, y, 3) - 0.5) * 0.25;
			return away < 1 ? mix(0x4a0068, 0x0a0a1c, away) : null;
		});
		Axis at = new Axis(middle, HEART_Y, size, 0);
		double[] dip = {0, -1.2};
		double[] tip = {0, 3.1};
		facet(c, at, -0.6, -0.6, 0.5, 0.12, dip, new double[]{-1.5, -2.6}, new double[]{-3, -1.5}, new double[]{-1.3, 0.2});
		facet(c, at, -0.6, 0.2, 0.6, 0, new double[]{-3, -1.5}, new double[]{-2.7, 0.4}, tip, new double[]{-1.3, 0.2});
		facet(c, at, 0, -0.1, 1, 0.12, dip, new double[]{-1.3, 0.2}, tip, new double[]{1.3, 0.2});
		facet(c, at, 0.3, -0.8, 0.5, 0.05, dip, new double[]{1.5, -2.6}, new double[]{3, -1.5}, new double[]{1.3, 0.2});
		facet(c, at, 0.8, 0.3, 0.5, -0.02, new double[]{3, -1.5}, new double[]{2.7, 0.4}, tip, new double[]{1.3, 0.2});
		c.flush(false, 0.3);
	}

	private static void facet(Canvas c, Axis at, double faceX, double faceY, double faceZ, double lighter, double[]... corners) {
		double[][] placed = new double[corners.length][];
		for (int i = 0; i < corners.length; i++) placed[i] = at.at(corners[i][0], corners[i][1]);
		c.facet(c.newShape(), HEART, faceX, faceY, faceZ, lighter, placed);
	}
}
