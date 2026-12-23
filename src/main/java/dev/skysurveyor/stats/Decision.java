package dev.skysurveyor.stats;

import java.util.Arrays;

// mine or skip when the gain isnt known, only a spread of what it could be (draws of the gain, coins vs leaving)
// the colours stay what they were: green = gain from the band up, yellow = 0 to band, red = under 0
// but a colour is only said out loud when the draws back it up. chow's rule (1970), classify w/ a reject option:
// take the colour w/ most of the draws, but only if it has at least `confidence` of them, else say UNCERTAIN
// for 0/1 loss w/ a reject cost c, rejecting is the best move exactly when no colour reaches 1 - c, so confidence = 1 - c
// evpi = what knowing the gain for sure would be worth, in coins: mean of max(gain, 0) minus max(mean gain, 0). big = worth finding out
public final class Decision {
	public enum State {
		MINE,
		CLOSE,
		SKIP,
		UNCERTAIN
	}

	public record Call(State state, double mean, Interval interval, double pMine, double pClose, double pSkip, double evpi) {
	}

	// display choice, 2 of 3 draws
	public static final double CONFIDENCE = 2.0 / 3;
	// display choice, the interval shown
	public static final double LEVEL = 0.8;

	private Decision() {
	}

	public static Call decide(double[] gains, double band, double confidence) {
		if (gains.length == 0) throw new IllegalArgumentException("no draws");
		if (!(band >= 0)) throw new IllegalArgumentException("band under 0: " + band);
		if (!(confidence > 0 && confidence <= 1)) throw new IllegalArgumentException("confidence not in (0, 1]: " + confidence);
		int mine = 0;
		int close = 0;
		int skip = 0;
		double sum = 0;
		double gainIfKnown = 0;
		for (double g : gains) {
			if (Double.isNaN(g)) throw new IllegalArgumentException("a draw is NaN");
			sum += g;
			if (g > 0) gainIfKnown += g;
			if (g >= band) mine++;
			else if (g >= 0) close++;
			else skip++;
		}
		int n = gains.length;
		double mean = sum / n;
		double pMine = (double) mine / n;
		double pClose = (double) close / n;
		double pSkip = (double) skip / n;
		double best = Math.max(pMine, Math.max(pClose, pSkip));
		State state;
		if (best < confidence) state = State.UNCERTAIN;
		else if (best == pMine) state = State.MINE;
		else if (best == pClose) state = State.CLOSE;
		else state = State.SKIP;
		double[] sorted = gains.clone();
		Arrays.sort(sorted);
		double tail = (1 - LEVEL) / 2;
		Interval interval = new Interval(Bootstrap.quantile(sorted, tail), Bootstrap.quantile(sorted, 1 - tail), LEVEL);
		double evpi = gainIfKnown / n - Math.max(mean, 0);
		return new Call(state, mean, interval, pMine, pClose, pSkip, evpi);
	}

	public static Call decide(double[] gains, double band) {
		return decide(gains, band, CONFIDENCE);
	}
}
