package dev.skysurveyor.money;

import java.util.Arrays;

// when to take a drop off the RNG meter: picked it has up to 3x its odds, but dropping early resets the meter
// value iteration over one Vanguard after another, for the most drops in the long run
public final class MeterSwitch {
	private static final int STEPS = 1000;
	private static final double CLOSE = 1e-9;
	private static final int MOST_ROUNDS = 6000;
	// gaps past 12 times the average are too rare to change the answer
	private static final double LONGEST_GAP = 12;

	// vanguard, others = share of the meter one Vanguard fills and the other corpses between two of them on average
	// chance = the drop's odds a roll without the meter
	public record Pace(double vanguard, double others, double chance, double rolls) {
	}

	private final Pace pace;
	private final int size;
	private final double plain;
	private final double[] picked;

	private MeterSwitch(Pace pace) {
		this.pace = pace;
		size = STEPS + 2 + (int) (STEPS * (pace.vanguard + LONGEST_GAP * pace.others));
		plain = atLeastOne(pace.chance, pace.rolls);
		picked = new double[STEPS];
		for (int i = 0; i < STEPS; i++) picked[i] = atLeastOne(pace.chance * boost((double) i / STEPS), pace.rolls);
	}

	static double boost(double share) {
		return 1 + 2 * share;
	}

	static double atLeastOne(double chance, double rolls) {
		return 1 - Math.pow(1 - Math.min(1, chance), rolls);
	}

	// null = no such point, the meter fills in one go
	public static Double best(Pace pace) {
		if (pace.vanguard <= 0 || pace.vanguard >= 1 || pace.chance <= 0 || pace.rolls <= 0) return null;
		return new MeterSwitch(pace).solve();
	}

	private Double solve() {
		double[] worth = new double[size];
		Arrays.setAll(worth, i -> (double) i / STEPS);
		for (int round = 0; round < MOST_ROUNDS; round++) {
			double[] after = after(worth);
			double[] next = new double[size];
			double least = Double.MAX_VALUE;
			double most = -Double.MAX_VALUE;
			for (int i = 0; i < size; i++) {
				if (i >= STEPS) next[i] = 1 + after[i - STEPS];
				else next[i] = Math.max(keep(i, after), plain + after[i]);
				if (i >= STEPS) continue;
				least = Math.min(least, next[i] - worth[i]);
				most = Math.max(most, next[i] - worth[i]);
			}
			double empty = next[0];
			for (int i = 0; i < size; i++) worth[i] = next[i] - empty;
			if (most - least < CLOSE) break;
		}
		return crossing(after(worth));
	}

	private double keep(int i, double[] after) {
		return picked[i] * (1 + after[0]) + (1 - picked[i]) * after[i];
	}

	// the average worth once this Vanguard and the corpses up to the next one filled the meter
	private double[] after(double[] worth) {
		// exponential gaps, with the worth on a straight line between two steps so their average stays exact
		double gap = pace.others * STEPS;
		double stay = gap <= 0 ? 0 : Math.exp(-1 / gap);
		double near = gap <= 0 ? 0 : gap * (1 - stay) - stay;
		double[] filled = new double[size];
		filled[size - 1] = worth[size - 1];
		for (int i = size - 2; i >= 0; i--) filled[i] = (1 - stay - near) * worth[i] + near * worth[i + 1] + stay * filled[i + 1];
		double step = pace.vanguard * STEPS;
		int whole = (int) step;
		double part = step - whole;
		double[] out = new double[size];
		for (int i = 0; i < size; i++) {
			int low = Math.min(size - 1, i + whole);
			out[i] = filled[low] * (1 - part) + filled[Math.min(size - 1, low + 1)] * part;
		}
		return out;
	}

	private Double crossing(double[] after) {
		double before = 0;
		for (int i = 0; i < STEPS; i++) {
			double gain = keep(i, after) - plain - after[i];
			if (i > 0 && before > 0 && gain <= 0) return (i - 1 + before / (before - gain)) / STEPS;
			before = gain;
		}
		return null;
	}
}
