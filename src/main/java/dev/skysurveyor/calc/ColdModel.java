package dev.skysurveyor.calc;

// measured in game: seconds per cold = 5 x (1 + cold resistance / 100) / (1 + 0.25 x full 150 s steps inside)
// exposure = time inside with those steps taken out, so cold = exposure / perCold at any cold resistance
public final class ColdModel {
	static final double BASE_SECONDS = 5;
	static final double STEP_SECONDS = 150;
	static final double STEP_FASTER = 0.25;
	public static final int FREEZE_COLD = 100;
	public static final int CAMPFIRE_COLD = 50;

	private ColdModel() {
	}

	public static double exposure(double seconds) {
		if (seconds <= 0) return 0;
		double step = Math.floor(seconds / STEP_SECONDS);
		double whole = STEP_SECONDS * (step + STEP_FASTER * step * (step - 1) / 2);
		return whole + (seconds - step * STEP_SECONDS) * (1 + STEP_FASTER * step);
	}

	public static double seconds(double exposure) {
		if (exposure <= 0) return 0;
		double step = 0;
		double left = exposure;
		while (left > STEP_SECONDS * (1 + STEP_FASTER * step)) {
			left -= STEP_SECONDS * (1 + STEP_FASTER * step);
			step++;
		}
		return step * STEP_SECONDS + left / (1 + STEP_FASTER * step);
	}

	public static double perCold(double coldResistance) {
		return BASE_SECONDS * (1 + coldResistance / 100);
	}

	public static double coldResistance(double perCold) {
		return (perCold / BASE_SECONDS - 1) * 100;
	}

	public static double secondsUntil(double cold, double perCold) {
		return seconds(cold * perCold);
	}

	public static double perColdAt(double freeze) {
		return exposure(freeze) / FREEZE_COLD;
	}

	public static double campfireSeconds(double freeze, int campfires) {
		if (campfires <= 0) return 0;
		double perCold = perColdAt(freeze);
		return secondsUntil(FREEZE_COLD + CAMPFIRE_COLD * campfires, perCold) - freeze;
	}
}
