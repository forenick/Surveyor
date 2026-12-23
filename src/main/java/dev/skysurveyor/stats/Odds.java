package dev.skysurveyor.stats;

// a chance seen in the data, f.e. 4 key drops in 120 corpses, w/ the spread it really has
// no starting value to lean on, so the jeffreys prior beta(1/2, 1/2): the usual "no opinion" for a chance, it adds half a hit and
// half a miss. it behaves at 0 of n and n of n too, where the plain +- interval gives zero width or goes past 0 and 1
public final class Odds {
	private static final Beta JEFFREYS = new Beta(0.5, 0.5);

	private Odds() {
	}

	public static Beta posterior(int hits, int trials) {
		return JEFFREYS.observe(hits, trials);
	}

	// level = 0.9 for a 90% interval
	public static Interval credible(int hits, int trials, double level) {
		return posterior(hits, trials).interval(level);
	}
}
