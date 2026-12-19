package dev.skysurveyor.journal;

// saved file, new fields last
public record StashEntry(int version, long sessionId, long at, long grew) {
	public static final int VERSION = 1;
}
