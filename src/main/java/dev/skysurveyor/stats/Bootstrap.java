package dev.skysurveyor.stats;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;

// resampling intervals for things w/o a tidy posterior, f.e. coins/h (a ratio)
// units are what gets resampled whole: sessions for coins/h. shafts of one session arent independent (same gear, same prices,
// same mood), so never resample them one by one when a session is the unit
// a resample is a count per unit, so nothing is copied. seeded, same seed same numbers
// how honest are the intervals? on skewed data (exponential) a "90%" interval of a mean holds the truth less often than that
// (measured, 800 runs each, BootstrapTest). n = 12: percentile 0.795, expanded 0.853, plain t 0.838. n = 40: 0.870, 0.884, 0.880.
// small samples make every interval too narrow, bootstrap or not. expanded (hesterberg 2015) fixes most of it, so the app uses
// that one. read an interval from < 15 units as the size of the doubt, not a promise
public final class Bootstrap {
	// the number worked out from units counted w[i] times
	@FunctionalInterface
	public interface Stat<T> {
		double of(List<T> units, double[] w);
	}

	// sum(w top) / sum(w bottom): coins/h = coins over hours, per unit
	public static <T> Stat<T> ratio(ToDoubleFunction<T> top, ToDoubleFunction<T> bottom) {
		return (units, w) -> {
			double t = 0;
			double b = 0;
			for (int i = 0; i < w.length; i++) {
				t += w[i] * top.applyAsDouble(units.get(i));
				b += w[i] * bottom.applyAsDouble(units.get(i));
			}
			return t / b;
		};
	}

	public static <T> Stat<T> mean(ToDoubleFunction<T> value) {
		return ratio(value, u -> 1);
	}

	// a number w/ its resampled spread. estimate = on the data as is
	public record Result(double estimate, Interval interval, double[] draws) {
	}

	private Bootstrap() {
	}

	private static double[] ones(int n) {
		double[] w = new double[n];
		Arrays.fill(w, 1);
		return w;
	}

	// n picks w/ replacement, as counts per unit
	private static double[] counts(int n, SplittableRandom rng) {
		double[] w = new double[n];
		for (int i = 0; i < n; i++) w[rng.nextInt(n)]++;
		return w;
	}

	// the stat on `draws` resamples
	public static <T> double[] draws(List<T> units, Stat<T> stat, int draws, long seed) {
		if (units.isEmpty()) throw new IllegalArgumentException("nothing to resample");
		SplittableRandom rng = new SplittableRandom(seed);
		double[] out = new double[draws];
		for (int d = 0; d < draws; d++) out[d] = stat.of(units, counts(units.size(), rng));
		return out;
	}

	// plain percentile interval
	public static <T> Result percentile(List<T> units, Stat<T> stat, int draws, double level, long seed) {
		double[] d = draws(units, stat, draws, seed);
		return new Result(stat.of(units, ones(units.size())), percentile(d, level), d);
	}

	static Interval percentile(double[] draws, double level) {
		double[] s = draws.clone();
		Arrays.sort(s);
		double tail = (1 - level) / 2;
		return new Interval(quantile(s, tail), quantile(s, 1 - tail), level);
	}

	// linear between order stats, sorted input
	static double quantile(double[] sorted, double p) {
		double at = p * (sorted.length - 1);
		int lo = (int) Math.floor(at);
		int hi = Math.min(lo + 1, sorted.length - 1);
		return sorted[lo] + (at - lo) * (sorted[hi] - sorted[lo]);
	}

	// percentile interval w/ the tails moved out for small n (hesterberg 2015): the plain one covers like a z interval, this one like
	// a t interval. tail prob = normal cdf of sqrt(n / (n - 1)) * the t quantile (n - 1 dof), n = units. needs 2+
	public static <T> Result expanded(List<T> units, Stat<T> stat, int draws, double level, long seed) {
		double[] d = draws(units, stat, draws, seed);
		return new Result(stat.of(units, ones(units.size())), expanded(d, units.size(), level), d);
	}

	static Interval expanded(double[] draws, int n, double level) {
		if (n < 2) throw new IllegalArgumentException("needs 2 or more units, got " + n);
		double tail = Special.normalCdf(Math.sqrt((double) n / (n - 1)) * new StudentT(n - 1, 0, 1).quantile((1 - level) / 2));
		double[] s = draws.clone();
		Arrays.sort(s);
		return new Interval(quantile(s, tail), quantile(s, 1 - tail), level);
	}
}
