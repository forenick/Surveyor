package dev.skysurveyor.cosmetics.art;

record Axis(double x, double y, double cos, double sin) {
	static Axis turned(double x, double y, double angle) {
		return new Axis(x, y, Math.cos(angle), Math.sin(angle));
	}

	double[] at(double along, double across) {
		return new double[]{x + cos * along - sin * across, y + sin * along + cos * across};
	}
}
