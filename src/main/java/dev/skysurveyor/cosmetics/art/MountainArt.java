package dev.skysurveyor.cosmetics.art;

import java.util.List;

import static dev.skysurveyor.cosmetics.art.Shades.noise;

// the heart of the /hotm menu in a mountain at night
final class MountainArt implements Art {
	private static final Ramp PEAK = Ramp.of(0x060f1c, 0x0f2237, 0x19354f, 0x294c65, 0x41677d, 0x7ba4b6);
	private static final Ramp SNOW = Ramp.of(0x3d6f8c, 0x6fa4bc, 0xa9d2df, 0xddf4f8, 0xffffff);
	private static final Ramp HEART = Ramp.of(0x420069, 0x7a0092, 0xb800b8, 0xf020f0, 0xff70ff, 0xffc0ff);
	private static final Ramp STONE = Ramp.shiny(0.3, 22, 0x071320, 0x12293e, 0x1f4560, 0x366a86, 0x62a0b8, 0xc4eef6);
	private static final double HEART_Y = -3;

	private record Peak(double x, double high, double steep) {
	}

	private static double beat(Canvas c) {
		return Math.pow(Math.max(0, c.wave(2)), 3) * 0.6 + Math.pow(Math.max(0, c.wave(2, -0.12)), 3) * 0.4;
	}

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		double middle = w / 2.0;
		double beat = beat(c);
		c.field(MountainArt::night);
		range(c);
		c.light(middle, HEART_Y, 4, 0xff30ff, 8, 0.4 + 0.8 * beat);
		c.flush();
		frame(c);
		heart(c, middle, 1.3 + 0.14 * beat);
	}

	private static double[] night(double x, double y) {
		double ridge = Math.floor(5 + 3 * noise(x * 0.11, 1, 5) + noise(x * 0.4, 2, 5));
		return Shades.rgb(y > ridge ? 0x101f2e : y > ridge - 2 ? 0x2a0a3a : 0x1c0828);
	}

	private static List<Peak> peaks(int w) {
		double middle = w / 2.0;
		return List.of(new Peak(middle, 11, 1.05), new Peak(middle - 7, 4.6, 0.8), new Peak(middle + 7.5, 5.2, 0.8), new Peak(middle - 14, 2.8, 0.6), new Peak(middle + 15, 2.6, 0.6),
				new Peak(-4, 6.5, 1.7), new Peak(-8.5, 1, 1.5), new Peak(w + 4, 6, 1.7), new Peak(w + 8.5, 1.5, 1.5));
	}

	// every point belongs to the peak that is highest there
	private static void range(Canvas c) {
		int w = c.width;
		List<Peak> peaks = peaks(w);
		int[] ids = new int[peaks.size()];
		for (int i = 0; i < ids.length; i++) ids[i] = c.newShape();
		c.each(-13, -12, w + 13, 11.5, (x, y, pixel) -> {
			boolean outside = x < 0 || x > w;
			double ground = outside ? 11.5 - Math.max(0, (x < 0 ? -x : x - w) - 5) * 0.8 : 0.4;
			if (y > ground) return;
			int best = highest(peaks, x, y, w, outside);
			if (best < 0) return;
			Peak peak = peaks.get(best);
			double deep = y + peak.high - 0.4;
			double crest = peak.x + (noise(deep * 0.6, best, 3) - 0.5) * 2 + deep * 0.15;
			boolean left = x < crest;
			double snow = (outside ? 4 : 2.6) + (noise(x * 0.9, best, 23) - 0.5) * 3;
			c.face(pixel, deep < snow ? SNOW : PEAK, left ? -0.75 : 0.85, left ? -0.45 : -0.1, 0.8, 0, ids[best]);
		});
	}

	private static int highest(List<Peak> peaks, double x, double y, int w, boolean outside) {
		double most = -1;
		int best = 0;
		for (int i = 0; i < peaks.size(); i++) {
			Peak peak = peaks.get(i);
			boolean beside = peak.x < 0 || peak.x > w;
			if (beside != outside && Math.abs(x - peak.x) > 5) continue;
			double over = peak.high - Math.abs(x - peak.x) * peak.steep + (noise(x * 0.9, i, 13) - 0.5) + y - (beside ? 0.5 : 0.4);
			if (over <= most) continue;
			most = over;
			best = i;
		}
		return most < 0 ? -1 : best;
	}

	private static void frame(Canvas c) {
		int w = c.width;
		c.slab(0, -1, w, 0.5, 0.5, STONE, -0.02);
		c.slab(0, 9.5, w, 11, 0.5, STONE, -0.06);
		c.slab(-1, -1, 1, 11, 0.5, STONE, 0);
		c.slab(w - 1, -1, w + 1, 11, 0.5, STONE, 0);
		c.flush();
	}

	private static void heart(Canvas c, double middle, double size) {
		Axis at = new Axis(middle, HEART_Y, size, 0);
		double[] dip = {0, -1.2};
		double[] tip = {0, 3.1};
		facet(c, at, -0.6, -0.6, 0.5, 0.12, dip, new double[]{-1.5, -2.6}, new double[]{-3, -1.5}, new double[]{-1.3, 0.2});
		facet(c, at, -0.6, 0.2, 0.6, 0, new double[]{-3, -1.5}, new double[]{-2.7, 0.4}, tip, new double[]{-1.3, 0.2});
		facet(c, at, 0, -0.1, 1, 0.12, dip, new double[]{-1.3, 0.2}, tip, new double[]{1.3, 0.2});
		facet(c, at, 0.3, -0.8, 0.5, 0.05, dip, new double[]{1.5, -2.6}, new double[]{3, -1.5}, new double[]{1.3, 0.2});
		facet(c, at, 0.8, 0.3, 0.5, -0.02, new double[]{3, -1.5}, new double[]{2.7, 0.4}, tip, new double[]{1.3, 0.2});
		c.flush(true, 0.3);
	}

	private static void facet(Canvas c, Axis at, double faceX, double faceY, double faceZ, double lighter, double[]... corners) {
		double[][] placed = new double[corners.length][];
		for (int i = 0; i < corners.length; i++) placed[i] = at.at(corners[i][0], corners[i][1]);
		c.facet(c.newShape(), HEART, faceX, faceY, faceZ, lighter, placed);
	}
}
