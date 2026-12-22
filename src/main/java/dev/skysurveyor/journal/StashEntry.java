package dev.skysurveyor.journal;

// saved in stash.jsonl: old lines use these field names, add new ones at the end
public record StashEntry(int version, long sessionId, long at, long grew) {
	public static final int VERSION = 1;
}
