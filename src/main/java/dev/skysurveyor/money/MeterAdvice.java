package dev.skysurveyor.money;

public enum MeterAdvice {
	PICK,
	TAKE_OFF;

	// best = the share from MeterSwitch, null = only say it when the meter is full
	public static MeterAdvice of(RngMeter meter, Double best) {
		Double share = meter.share();
		if (share == null || meter.selected() == null || !meter.vanguardOnly()) return null;
		if (meter.selected()) return best != null && share >= best && share < 1 ? TAKE_OFF : null;
		return share >= 1 || best != null && share < best ? PICK : null;
	}

	public static MeterAdvice afterLoot(RngMeter before, RngMeter after, Double best) {
		if (best == null) return null;
		MeterAdvice now = of(after, best);
		return now == of(before, best) ? null : now;
	}
}
