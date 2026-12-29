package dev.skysurveyor.money;

// saved in consumables.jsonl: old lines use these field names, add new ones at the end
public record ConsumableUse(long at, String id, Double price, long session, Boolean splash) {
	public static final String FILE = "consumables.jsonl";

	public boolean isSplash() {
		return Boolean.TRUE.equals(splash);
	}

	public boolean complete() {
		return id != null && at > 0 && session > 0;
	}
}
