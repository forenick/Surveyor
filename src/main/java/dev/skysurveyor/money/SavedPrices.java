package dev.skysurveyor.money;

import java.util.List;
import java.util.stream.LongStream;

import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.settings.MoneySettings;

// all = no shaft of the session falls back to today's prices
public record SavedPrices(long from, long to, boolean all) {
	// null = the whole session is at today's prices
	static SavedPrices of(SessionSummary session, MoneySettings settings) {
		List<Long> shafts = session.entries().stream().filter(e -> Valuation.usesSaved(e.prices(), settings)).map(e -> e.endedAt()).toList();
		LongStream outside = session.mining().stream().filter(m -> Valuation.usesSaved(m.prices(), settings)).mapToLong(m -> m.at());
		long[] times = LongStream.concat(shafts.stream().mapToLong(Long::longValue), outside).sorted().toArray();
		return times.length == 0 ? null : new SavedPrices(times[0], times[times.length - 1], shafts.size() == session.entries().size());
	}
}
