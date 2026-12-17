package dev.skysurveyor.skills;

// saved fields, new ones last
public record XpGain(long at, long session, long shaft, long xp) {
	public static final String FILE = "xp.jsonl";

	public boolean complete() {
		return at > 0 && xp > 0;
	}
}
