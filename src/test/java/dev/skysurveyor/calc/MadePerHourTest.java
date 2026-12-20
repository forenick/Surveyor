package dev.skysurveyor.calc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MadePerHourTest {
	private static final Map<String, ItemPrice> TODAY = Map.of("SKELETON_KEY", new ItemPrice(null, null, 40_000_000.0),
			"TUNGSTEN_PLATE", new ItemPrice(2_000_000.0, 2_200_000.0, null), "UMBER_PLATE", new ItemPrice(2_000_000.0, 2_200_000.0, null));
	private static final ShaftValue.Prices PRICES = TODAY::get;
	private static final Valuation VALUES = new Valuation(PRICES, MoneySettings.DEFAULTS, ItemIds.bundled(Map.of()));

	@Test
	void madeIsTheStatsTabsCoinsPerHour() {
		Path dir = OldSaves.ROOT.resolve("0.26.0-alpha.20");
		List<JournalEntry> entries = new JournalFile(dir.resolve("journal.jsonl"), Runnable::run).load().join();
		List<MiningEntry> mining = read(dir.resolve("mining.jsonl"), MiningEntry.class, e -> e.items() != null);
		List<BreakEntry> breaks = read(dir.resolve("breaks.jsonl"), BreakEntry.class, e -> e.to() > e.from());
		JournalEntry out = entries.stream().filter(Excluded::canExclude).reduce((a, b) -> b).orElseThrow();
		long now = entries.getLast().endedAt();
		SessionBook ended = SessionBook.NONE.withEnded(entries.getLast().sessionId(), now + 3_600_000);
		for (SessionBook ends : List.of(SessionBook.NONE, ended)) {
			for (long breakAfter : new long[] {60_000, 120_000, 600_000}) {
				List<SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks, breakAfter, ends);
				for (Excluded excluded : List.of(Excluded.NONE, Excluded.NONE.toggle(out))) {
					SessionMoney stats = new SessionMoney(VALUES, excluded);
					SessionMoney guide = new SessionMoney(LiveGuide.valuer(VALUES::value, VALUES::total), excluded);
					for (StatsRange range : StatsRange.values()) {
						String what = range + " " + breakAfter + " " + (excluded == Excluded.NONE) + " " + ends.ends();
						List<SessionSummary> in = range.sessions(sessions, now);
						assertTrue(!in.isEmpty(), what);
						MoneyStats shown = stats.breakdown(in, StatsRange.flat(in, SessionSummary::entries), StatsRange.flat(in, SessionSummary::mining));
						Worth worth = stats.of(in);
						double total = shown.total() + (worth.rare() == null ? 0 : worth.rare().shift());
						Double made = LiveGuide.made(entries, mining, breaks, breakAfter, ends, range, now, guide);
						assertNotNull(made, what);
						assertEquals(JournalStats.perHour(total, worth.moneyMillis()), made, 1e-3, what);
					}
				}
			}
		}
		SessionMoney money = new SessionMoney(LiveGuide.valuer(VALUES::value, VALUES::total), Excluded.NONE);
		assertTrue(LiveGuide.made(entries, mining, breaks, 120_000, ended, StatsRange.LAST_5_SESSIONS, now, money) < LiveGuide.made(entries, mining, breaks,
				120_000, SessionBook.NONE, StatsRange.LAST_5_SESSIONS, now, money), "an hour more on the newest session");
	}

	@Test
	void noSessionsNoNumber() {
		SessionMoney money = new SessionMoney(VALUES, Excluded.NONE);
		assertNull(LiveGuide.made(List.of(), List.of(), List.of(), 120_000, SessionBook.NONE, StatsRange.ALL_TIME, 0, money));
	}

	private static <T> List<T> read(Path file, Class<T> type, Predicate<T> complete) {
		return Files.exists(file) ? new JsonLinesFile<>(file, type, complete, Runnable::run).load().join() : new ArrayList<>();
	}
}
