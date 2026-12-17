package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.journal.JournalStats.SessionSummary;

public final class ShaftLoops {
	public record Loop(JournalEntry shaft, long from, long to) {
	}

	private ShaftLoops() {
	}

	public static List<Loop> of(SessionSummary session) {
		List<Loop> loops = new ArrayList<>();
		long from = session.start();
		for (JournalEntry entry : session.entries()) {
			long to = Math.max(from, entry.endedAt());
			loops.add(new Loop(entry, from, to));
			from = to;
		}
		return loops;
	}

	public static Loop tail(SessionSummary session) {
		long from = session.start();
		for (JournalEntry entry : session.entries()) from = Math.max(from, entry.endedAt());
		return new Loop(null, from, Math.max(from, session.end()));
	}
}
