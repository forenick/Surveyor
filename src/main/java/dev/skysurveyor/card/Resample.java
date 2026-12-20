package dev.skysurveyor.card;

public final class Resample {
	private Resample() {
	}

	public static SkinFill.Layer area(SkinFill.Layer src, int width, int height) {
		int sw = src.width();
		int sh = src.height();
		double sx = sw / (double) width;
		double sy = sh / (double) height;
		int[] in = src.argb();
		int[] out = new int[width * height];
		for (int oy = 0; oy < height; oy++) {
			double y0 = oy * sy;
			double y1 = y0 + sy;
			for (int ox = 0; ox < width; ox++) {
				double x0 = ox * sx;
				double x1 = x0 + sx;
				double weight = 0;
				double a = 0;
				double r = 0;
				double g = 0;
				double b = 0;
				for (int y = (int) y0; y < Math.min(sh, Math.ceil(y1)); y++) {
					double wy = Math.min(y + 1, y1) - Math.max(y, y0);
					for (int x = (int) x0; x < Math.min(sw, Math.ceil(x1)); x++) {
						double w = (Math.min(x + 1, x1) - Math.max(x, x0)) * wy;
						int p = in[y * sw + x];
						double pa = (p >>> 24) / 255.0 * w;
						weight += w;
						a += pa;
						r += (p >> 16 & 0xFF) * pa;
						g += (p >> 8 & 0xFF) * pa;
						b += (p & 0xFF) * pa;
					}
				}
				if (a <= 0 || weight <= 0) continue;
				out[oy * width + ox] = channel(a / weight * 255) << 24 | channel(r / a) << 16 | channel(g / a) << 8 | channel(b / a);
			}
		}
		return new SkinFill.Layer(width, height, out);
	}

	public static SkinFill.Layer square(SkinFill.Layer src) {
		int side = Math.max(src.width(), src.height());
		int[] out = new int[side * side];
		int left = (side - src.width()) / 2;
		int top = (side - src.height()) / 2;
		for (int y = 0; y < src.height(); y++) System.arraycopy(src.argb(), y * src.width(), out, (top + y) * side + left, src.width());
		return new SkinFill.Layer(side, side, out);
	}

	private static int channel(double value) {
		return (int) Math.round(Math.min(255, Math.max(0, value)));
	}
}
