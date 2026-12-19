package dev.skysurveyor.stats;

import java.util.random.RandomGenerator;

// a posterior over one number
public interface Dist {
	double mean();

	double cdf(double x);

	// x with cdf(x) = p
	double quantile(double p);

	double sample(RandomGenerator rng);

	default Interval interval(double level) {
		double tail = (1 - level) / 2;
		return new Interval(quantile(tail), quantile(1 - tail), level);
	}
}
