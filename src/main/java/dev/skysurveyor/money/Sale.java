package dev.skysurveyor.money;

// saved in sales.jsonl: old lines use these field names, add new ones at the end
// negative coins = a refund
public record Sale(long at, long shaft, double coins, long session) {
	public static final String FILE = "sales.jsonl";

	public boolean complete() {
		return at > 0 && shaft > 0 && session > 0;
	}
}
