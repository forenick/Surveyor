package dev.skysurveyor.skills;

// one line in xp.jsonl, new fields go last. shaft = its enteredAt, 0 = outside one. session 0 = none running
public record XpGain(long at, long session, long shaft, long xp) {
	public static final String FILE = "xp.jsonl";

	public boolean complete() {
		return at > 0 && xp > 0;
	}
}
