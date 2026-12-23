package dev.skysurveyor.stats;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BootstrapTest {
	private record Session(double coins, double hours) {
	}

	private static List<Double> normal(int n, double mean, double sd, long seed) {
		SplittableRandom rng = new SplittableRandom(seed);
		List<Double> out = new ArrayList<>();
		for (int i = 0; i < n; i++) out.add(mean + sd * rng.nextGaussian());
		return out;
	}

	@Test
	void sameSeedSameDraws() {
		List<Double> xs = normal(15, 5, 2, 1);
		Bootstrap.Stat<Double> mean = Bootstrap.mean(x -> x);
		assertArrayEquals(Bootstrap.draws(xs, mean, 100, 42), Bootstrap.draws(xs, mean, 100, 42), 0);
		assertTrue(!Arrays.equals(Bootstrap.draws(xs, mean, 100, 42), Bootstrap.draws(xs, mean, 100, 43)));
	}

	// for normal data the bootstrap interval of a mean is the t interval, n = 40: mean +- 1.685 * sd / sqrt(n) at 90%
	@Test
	void meanIntervalIsCloseToTheTInterval() {
		List<Double> xs = normal(40, 10, 3, 7);
		double mean = xs.stream().mapToDouble(x -> x).average().orElseThrow();
		double sd = Math.sqrt(xs.stream().mapToDouble(x -> (x - mean) * (x - mean)).sum() / 39);
		double half = new StudentT(39, 0, 1).quantile(0.95) * sd / Math.sqrt(40);
		Interval ci = Bootstrap.percentile(xs, Bootstrap.mean(x -> x), 20_000, 0.9, 3).interval();
		assertEquals(mean - half, ci.low(), 0.12 * half);
		assertEquals(mean + half, ci.high(), 0.12 * half);
	}

	// coins/h = sum coins / sum hours over sessions, not the mean of each session's rate
	@Test
	void ratioIsTotalOverTotal() {
		List<Session> sessions = List.of(new Session(3_000_000, 1), new Session(9_000_000, 2), new Session(1_000_000, 0.5));
		Bootstrap.Result r = Bootstrap.percentile(sessions, Bootstrap.ratio(Session::coins, Session::hours), 500, 0.8, 1);
		assertEquals(13_000_000 / 3.5, r.estimate(), 1e-6);
		assertTrue(r.interval().low() <= r.estimate() && r.estimate() <= r.interval().high());
	}

	@Test
	void constantDataHasNoSpread() {
		Interval ci = Bootstrap.expanded(List.of(4.0, 4.0, 4.0, 4.0), Bootstrap.mean(x -> x), 200, 0.9, 1).interval();
		assertEquals(4, ci.low(), 1e-12);
		assertEquals(4, ci.high(), 1e-12);
	}

	// skewed data, 12 units (a layout w/ 12 shafts): how often does a "90%" interval hold the true mean, 1? small samples run narrow,
	// the expanded interval is the fix. the numbers in Bootstrap's doc come from here
	// the bounds sit ~4 standard errors under what was measured (0.853), a different jdks random stream shouldnt trip them
	@Test
	void expandedIntervalsFixMostOfTheSmallSampleNarrowness() {
		SplittableRandom rng = new SplittableRandom(99);
		int runs = 800;
		int plain = 0;
		int wide = 0;
		Bootstrap.Stat<Double> mean = Bootstrap.mean(x -> x);
		for (int r = 0; r < runs; r++) {
			List<Double> xs = new ArrayList<>();
			for (int i = 0; i < 12; i++) xs.add(-Math.log(1 - rng.nextDouble()));
			if (Bootstrap.percentile(xs, mean, 1500, 0.9, r).interval().contains(1)) plain++;
			if (Bootstrap.expanded(xs, mean, 1500, 0.9, r).interval().contains(1)) wide++;
		}
		double plainCover = (double) plain / runs;
		double wideCover = (double) wide / runs;
		System.out.printf("coverage of 90%% intervals, exponential data n=12: percentile %.3f, expanded %.3f%n", plainCover, wideCover);
		assertTrue(wideCover >= plainCover + 0.03, "expanded " + wideCover + " vs percentile " + plainCover);
		assertTrue(wideCover > 0.80, "expanded " + wideCover);
	}

	@Test
	void expandedNeedsTwoUnits() {
		assertThrows(IllegalArgumentException.class, () -> Bootstrap.expanded(List.of(1.0), Bootstrap.mean(x -> x), 100, 0.9, 1));
	}

	@Test
	void emptyThrows() {
		assertThrows(IllegalArgumentException.class, () -> Bootstrap.draws(List.<Double>of(), Bootstrap.mean(x -> x), 10, 1));
	}
}
