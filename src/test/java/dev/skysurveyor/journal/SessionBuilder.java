package dev.skysurveyor.journal;

import java.util.List;

import dev.skysurveyor.journal.JournalStats.SessionSummary;

public final class SessionBuilder {
	private final long id;
	private final List<JournalEntry> entries;
	private List<MiningEntry> mining = List.of();
	private List<BreakEntry> breaks = List.of();

	private SessionBuilder(long id, List<JournalEntry> entries) {
		this.id = id;
		this.entries = entries;
	}

	public static SessionBuilder session(long id, List<JournalEntry> entries) {
		return new SessionBuilder(id, entries);
	}

	public SessionSummary build() {
		return new SessionSummary(id, entries, mining, breaks, Breaks.BREAK_MILLIS, 0);
	}

	public SessionBuilder mining(List<MiningEntry> value) {
		mining = value;
		return this;
	}

	public SessionBuilder breaks(List<BreakEntry> value) {
		breaks = value;
		return this;
	}
}
