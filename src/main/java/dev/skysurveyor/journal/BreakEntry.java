package dev.skysurveyor.journal;

// saved file, new fields last
public record BreakEntry(int version, long sessionId, long from, long to, String pause) {
	public static final int VERSION = 1;

	public BreakEntry(int version, long sessionId, long from, long to) {
		this(version, sessionId, from, to, null);
	}

	public boolean paused() {
		return pause != null;
	}
}
