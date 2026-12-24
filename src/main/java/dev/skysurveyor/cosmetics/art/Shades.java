package dev.skysurveyor.cosmetics.art;

// colours are red, green and blue from 0 to 255, the fourth is how much covers what's under it
final class Shades {
	static final double TURN = 2 * Math.PI;

	private Shades() {
	}

	static double[] rgb(int hex) {
		return new double[]{hex >> 16 & 255, hex >> 8 & 255, hex & 255};
	}

	static double[] mix(int from, int to, double part) {
		return mix(rgb(from), rgb(to), part);
	}

	static double[] mix(double[] from, int to, double part) {
		return mix(from, rgb(to), part);
	}

	static double[] mix(double[] from, double[] to, double part) {
		return new double[]{lerp(from[0], to[0], part), lerp(from[1], to[1], part), lerp(from[2], to[2], part)};
	}

	static double[] add(double[] colour, double part, double red, double green, double blue) {
		return new double[]{colour[0] + red * part, colour[1] + green * part, colour[2] + blue * part};
	}

	static double[] through(double[] colour, double alpha) {
		return new double[]{colour[0], colour[1], colour[2], alpha};
	}

	static double[] gradient(double at, int... colours) {
		double place = clamp(at) * (colours.length - 1);
		int left = Math.min(colours.length - 2, (int) place);
		return mix(colours[left], colours[left + 1], place - left);
	}

	static double clamp(double value) {
		return Math.max(0, Math.min(1, value));
	}

	static double lerp(double from, double to, double part) {
		return from + (to - from) * part;
	}

	static double smooth(double from, double to, double value) {
		double part = clamp((value - from) / (to - from));
		return part * part * (3 - 2 * part);
	}

	static double mod(double value, double size) {
		return (value % size + size) % size;
	}

	static double length(double x, double y) {
		return Math.sqrt(x * x + y * y);
	}

	static double chance(int at, int seed) {
		int mixed = (int) (at * 374761393L + seed * 668265263L);
		mixed = (mixed ^ mixed >>> 13) * 1274126177;
		return ((mixed ^ mixed >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
	}

	static double noise(double x, double y, int seed) {
		return noise(x, y, seed, 64, 64);
	}

	// repeats every wide units in x and high units in y, what moves by exactly that much loops without a jump
	static double noise(double x, double y, int seed, int wide, int high) {
		int left = (int) Math.floor(x);
		int top = (int) Math.floor(y);
		double partX = smooth(0, 1, x - left);
		double partY = smooth(0, 1, y - top);
		int x0 = Math.floorMod(left, wide);
		int x1 = Math.floorMod(left + 1, wide);
		int y0 = Math.floorMod(top, high) * 131;
		int y1 = Math.floorMod(top + 1, high) * 131;
		return lerp(lerp(chance(x0 + y0, seed), chance(x1 + y0, seed), partX), lerp(chance(x0 + y1, seed), chance(x1 + y1, seed), partX), partY);
	}

	static double clouds(double x, double y, int seed, int wide, int high) {
		return noise(x, y, seed, wide, high) * 0.6 + noise(x * 2, y * 2, seed + 3, wide * 2, high * 2) * 0.4;
	}

	private static double linear(double value) {
		return value <= 10 ? value / 3294 : Math.pow((value / 255 + 0.055) / 1.055, 2.4);
	}

	static double brightness(double[] colour) {
		return 0.2126 * linear(colour[0]) + 0.7152 * linear(colour[1]) + 0.0722 * linear(colour[2]);
	}
}
