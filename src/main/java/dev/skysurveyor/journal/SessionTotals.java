package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.journal.JournalStats.SessionSummary;

public record SessionTotals(long rateMillis, int shafts, int mined, long powder, int lapis, Long spawn) {
	public static SessionTotals of(List<SessionSummary> sessions) {
		long rate = 0;
		int shafts = 0;
		int mined = 0;
		long powder = 0;
		int lapis = 0;
		List<JournalEntry> all = new ArrayList<>();
		for (SessionSummary s : sessions) {
			rate += s.rateMillis();
			shafts += s.shafts();
			mined += s.minedShafts();
			powder += s.powder();
			lapis += s.looted(CorpseType.LAPIS.label());
			all.addAll(s.entries());
		}
		return new SessionTotals(rate, shafts, mined, powder, lapis, JournalStats.averageSearch(all));
	}

	public Double shaftsPerHour() {
		return JournalStats.perHour(shafts, rateMillis);
	}
}
