package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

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

	public static List<Loop> rest(SessionSummary session, Predicate<Long> picked) {
		List<Loop> rest = new ArrayList<>(of(session));
		rest.removeIf(loop -> picked.test(loop.shaft().enteredAt()));
		rest.add(tail(session));
		return rest;
	}

	public static Loop tail(SessionSummary session) {
		long from = session.start();
		for (JournalEntry entry : session.entries()) from = Math.max(from, entry.endedAt());
		return new Loop(null, from, Math.max(from, session.end()));
	}
}
