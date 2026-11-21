package dev.skysurveyor.mining;

// own blocks / blocks nonstop mining would break (research/11s E w/o spread and setup)
public final class Efficiency {
	// display choices: skipped shafts show nothing, a record needs a whole shaft of mining
	public static final int MIN_BLOCKS = 100;
	public static final long RECORD_MILLIS = 5 * 60_000L;

	private Efficiency() {
	}

	// boost time and the rest each at their own break time. one missing = the other for both
	public static double nonstop(long millis, long boostMillis, Double ticks, Double boostTicks) {
		Double normal = ticks != null ? ticks : boostTicks;
		Double boost = boostTicks != null ? boostTicks : ticks;
		if (normal == null || normal <= 0 || boost <= 0) return 0;
		long boosted = Math.max(0, Math.min(boostMillis, millis));
		double tick = MiningMeter.TICK_MILLIS;
		return boosted / tick / boost + (millis - boosted) / tick / normal;
	}

	public static double nonstop(MiningStats stats) {
		return nonstop(stats.millis(), stats.boostMillis(), stats.ticks(), stats.boostTicks());
	}

	// 0.69 = 69%. null = nothing to say
	public static Double of(MiningStats stats) {
		if (stats == null || stats.blocks() <= 0) return null;
		double nonstop = nonstop(stats);
		return nonstop <= 0 ? null : stats.blocks() / nonstop;
	}

	// for the personal best, null = under RECORD_MILLIS of mining
	public static Double record(MiningStats stats) {
		return stats == null || stats.millis() < RECORD_MILLIS ? null : shown(stats);
	}

	// null under MIN_BLOCKS too
	public static Double shown(MiningStats stats) {
		return stats == null || stats.blocks() < MIN_BLOCKS ? null : of(stats);
	}
}
