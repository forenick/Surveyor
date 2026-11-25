package dev.skysurveyor.calc;

// cold in a shaft: research/05 (recording 1), checked on 9 freezes in research/10 section 2
// seconds per cold = 5 x (1 + cold resistance / 100) / (1 + 0.25 x floor(seconds inside / 150))
public final class ColdModel {
	// secs per cold at 0 cold resistance, first 150 s
	static final double BASE_SECONDS = 5;
	// cold builds 25% faster every 150 s, in steps
	static final double STEP_SECONDS = 150;
	static final double STEP_FASTER = 0.25;
	// u freeze when cold gets here, scoreboard never shows it (99 then dead)
	public static final int FREEZE_COLD = 100;
	// a campfire takes this off, less when u have less (research/05)
	public static final int CAMPFIRE_COLD = 50;

	private ColdModel() {
	}

	// seconds inside counted at the pace cold builds: 1 a sec at first, 1.25 after 150 s...
	// cold built = exposure / perCold, whatever the cold resistance
	public static double exposure(double seconds) {
		if (seconds <= 0) return 0;
		double step = Math.floor(seconds / STEP_SECONDS);
		double whole = STEP_SECONDS * (step + STEP_FASTER * step * (step - 1) / 2);
		return whole + (seconds - step * STEP_SECONDS) * (1 + STEP_FASTER * step);
	}

	// seconds inside that give this exposure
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

	// exposure one cold takes
	public static double perCold(double coldResistance) {
		return BASE_SECONDS * (1 + coldResistance / 100);
	}

	public static double coldResistance(double perCold) {
		return (perCold / BASE_SECONDS - 1) * 100;
	}

	// seconds inside till cold built reaches this. a campfire = 50 more to build
	public static double secondsUntil(double cold, double perCold) {
		return seconds(cold * perCold);
	}
}
