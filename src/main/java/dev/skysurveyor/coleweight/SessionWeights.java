package dev.skysurveyor.coleweight;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;

// the session list is built again on every click, and a big journal has hundreds of sessions
final class SessionWeights {
	private record Kept(Weights by, List<JournalEntry> shafts, List<MiningEntry> outside, double weight) {
	}

	private final Map<Long, Kept> kept = new HashMap<>();

	double of(SessionSummary session, Weights by) {
		Kept last = kept.get(session.id());
		if (last != null && last.by() == by && JournalStats.sameItems(last.shafts(), session.entries())
				&& JournalStats.sameItems(last.outside(), session.mining())) return last.weight();
		double weight = by.session(session.entries(), session.mining());
		kept.put(session.id(), new Kept(by, session.entries(), session.mining(), weight));
		return weight;
	}
}
