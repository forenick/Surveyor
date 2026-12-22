package dev.skysurveyor.settings;

final class Records {
	private Records() {
	}

	static <T> T or(T value, T fallback) {
		return value == null ? fallback : value;
	}

	static int within(Integer value, int min, int max, int fallback) {
		return value == null || value < min || value > max ? fallback : value;
	}

	static double within(Double value, double min, double max, double fallback) {
		return value == null || !(value >= min && value <= max) ? fallback : value;
	}
}
