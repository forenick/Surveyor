package dev.skysurveyor.money;

// consumables.jsonl line, one per own use (design 0.30 s5). epoch ms, lines never change
// id = Consumable id. price = insta-buy or lowest bin then, null = none
// session = the one its charged to, used w/o one = the next that started while it ran
// new fields at the end
public record ConsumableUse(long at, String id, Double price, long session) {
	public static final String FILE = "consumables.jsonl";

	public boolean complete() {
		return id != null && at > 0 && session > 0;
	}
}
