package dev.skysurveyor.journal;

import java.util.List;

public final class Resume {
	private Resume() {
	}

	public static void shafts(Journal journal, Breaks breaks, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> paused) {
		journal.resume(entries);
		activity(journal, breaks, entries, mining, paused);
	}

	public static void activity(Journal journal, Breaks breaks, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> paused) {
		Journal.Session session = journal.session();
		if (session == null) return;
		long last = lastActivity(session.id(), entries, mining, paused);
		if (last < 0) return;
		journal.resumeActivity(session.id(), last);
		// a pause keeps the session open but isn't mining, so the gap before it stays a break
		breaks.resume(session.id(), lastActivity(session.id(), entries, mining, paused.stream().filter(b -> !b.paused()).toList()));
	}

	static long lastActivity(long sessionId, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> paused) {
		long last = -1;
		if (!entries.isEmpty() && entries.getLast().sessionId() == sessionId) last = entries.getLast().endedAt();
		if (!mining.isEmpty() && mining.getLast().sessionId() == sessionId) last = Math.max(last, mining.getLast().at());
		if (last >= 0 && !paused.isEmpty() && paused.getLast().sessionId() == sessionId) last = Math.max(last, paused.getLast().to());
		return last;
	}
}
