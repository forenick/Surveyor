package dev.skysurveyor.stats;

// equal tailed credible (or bootstrap) interval, level = 0.9 for a 90% one
public record Interval(double low, double high, double level) {
	public boolean contains(double x) {
		return x >= low && x <= high;
	}

	public double width() {
		return high - low;
	}
}
