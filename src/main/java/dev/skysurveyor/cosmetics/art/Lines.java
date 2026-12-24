package dev.skysurveyor.cosmetics.art;

import java.util.Arrays;

// points for a tube: x, y and how thick it is there
final class Lines {
	private Lines() {
	}

	static double[] p(double... point) {
		return point;
	}

	static double[][] arc(double x, double y, double fromSize, double toSize, double fromAngle, double toAngle, double fromThick, double toThick, int parts) {
		double[][] out = new double[parts + 1][];
		for (int i = 0; i <= parts; i++) {
			double part = i / (double) parts;
			double size = Shades.lerp(fromSize, toSize, part);
			double angle = Shades.lerp(fromAngle, toAngle, part);
			out[i] = p(x + Math.cos(angle) * size, y + Math.sin(angle) * size, Shades.lerp(fromThick, toThick, part));
		}
		return out;
	}

	// a curve from the first to the last point that is pulled towards the two in between
	static double[][] curve(double fromThick, double toThick, int parts, double[]... pull) {
		double[][] out = new double[parts + 1][];
		for (int i = 0; i <= parts; i++) {
			double t = i / (double) parts;
			double q = 1 - t;
			double[] weight = {q * q * q, 3 * q * q * t, 3 * q * t * t, t * t * t};
			double x = 0;
			double y = 0;
			for (int k = 0; k < 4; k++) {
				x += pull[k][0] * weight[k];
				y += pull[k][1] * weight[k];
			}
			out[i] = p(x, y, Shades.lerp(fromThick, toThick, t));
		}
		return out;
	}

	static double[][] join(double[][] first, double[][] second) {
		double[][] out = Arrays.copyOf(first, first.length + second.length);
		System.arraycopy(second, 0, out, first.length, second.length);
		return out;
	}
}
