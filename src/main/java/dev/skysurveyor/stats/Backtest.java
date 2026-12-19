package dev.skysurveyor.stats;

import java.util.ArrayList;
import java.util.List;

// test harness, not shipped. walk forward: every event is predicted from the ones before it, never from itself or later ones, then scored
// the score is the log of the probability (or density) the model gave to what really happened: higher = less surprised
// a model that is too sure pays for it on every miss, one that is too vague pays on every hit, so it rewards honest spreads
public final class Backtest {
	// ln of what the model said about `next`, knowing only `past` (oldest first)
	@FunctionalInterface
	public interface Model<E> {
		double logScore(List<E> past, E next);
	}

	public record Score(double[] each) {
		public int n() {
			return each.length;
		}

		public double mean() {
			double sum = 0;
			for (double v : each) sum += v;
			return sum / each.length;
		}
	}

	private Backtest() {
	}

	// events oldest first. the first `warmup` only train, the rest are predicted
	public static <E> Score walkForward(List<E> events, int warmup, Model<E> model) {
		if (warmup < 0 || warmup >= events.size()) throw new IllegalArgumentException("warmup " + warmup + " of " + events.size() + " events");
		List<Double> scores = new ArrayList<>();
		for (int i = warmup; i < events.size(); i++) scores.add(model.logScore(events.subList(0, i), events.get(i)));
		return new Score(scores.stream().mapToDouble(Double::doubleValue).toArray());
	}

	// a minus b on the same events, mean log score per event. interval from resampling the per event gaps
	// (events in a row arent independent, so read it as a rough guide, not a test)
	public static Bootstrap.Result paired(Score a, Score b, double level, long seed) {
		if (a.n() != b.n()) throw new IllegalArgumentException("scores are on different events");
		List<Double> gaps = new ArrayList<>();
		for (int i = 0; i < a.n(); i++) gaps.add(a.each()[i] - b.each()[i]);
		return Bootstrap.percentile(gaps, Bootstrap.mean(g -> g), 4000, level, seed);
	}
}
