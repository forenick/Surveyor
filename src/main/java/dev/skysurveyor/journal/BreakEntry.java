package dev.skysurveyor.journal;

// saved in breaks.jsonl: old lines use these field names, add new ones at the end
// pause null = a break, else what paused it
public record BreakEntry(int version, long sessionId, long from, long to, String pause) {
	public static final int VERSION = 1;

	public BreakEntry(int version, long sessionId, long from, long to) {
		this(version, sessionId, from, to, null);
	}

	public boolean paused() {
		return pause != null;
	}
}
