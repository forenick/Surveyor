package dev.skysurveyor.money;

// saved file, new fields at the end
public record Sale(long at, long shaft, double coins, long session) {
	public static final String FILE = "sales.jsonl";

	public boolean complete() {
		return at > 0 && shaft > 0 && session > 0;
	}
}
