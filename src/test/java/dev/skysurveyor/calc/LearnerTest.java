package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.mining.MiningStats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// made up journals, numbers worked out by hand
class LearnerTest {
	private static final GameData DATA = GameData.defaults();

	private static YourNumbers learn(List<SessionSummary> sessions, Map<String, Double> typed) {
		return Learner.learn(new Learner.Input(sessions, e -> null, e -> 100_000.0, typed, 0, TextPatterns.defaults()), DATA);
	}

	// skipped shafts 10 s inside, a spawn every 100 s + 20 s
	private static List<JournalEntry> skips(long session, int count, long spawnMillis) {
		List<JournalEntry> out = new ArrayList<>();
		long at = session;
		for (int i = 0; i < count; i++) {
			at += spawnMillis + 20_000;
			out.add(EntryBuilder.entry().sessionId(session).enteredAt(at).durationMillis(10_000).searchMillis(spawnMillis)
					.shaftId(i % 3 == 0 ? "PERI_1" : "JADE_1").corpses(List.of(new Corpse("Lapis", true), new Corpse("Umber", false)))
					.extraCorpses(i % 4 == 0 ? 1 : 0).build());
		}
		return out;
	}

	@Test
	void nothingTrackedGivesTheStartingValues() {
		YourNumbers numbers = learn(List.of(), Map.of());
		assertEquals(Source.START, numbers.num(NumberId.SPAWN).source());
		assertEquals(100, numbers.get(NumberId.SPAWN));
		// speed 10,000: jasper 12, topaz 10.5 rounds to 11, bp7 9, ruby 7.5 to 8
		assertEquals(12, numbers.get(NumberId.TICKS_4000));
		assertEquals(11, numbers.get(NumberId.TICKS_3500));
		assertEquals(9, numbers.get(NumberId.TICKS_3000));
		assertEquals(8, numbers.get(NumberId.TICKS_2500));
		assertNull(numbers.spawnGem());
		// 760 s freeze, 1 campfire is 150 cold: 1001.1 s at the same pace
		assertEquals(Source.CALCULATED, numbers.num(NumberId.CAMPFIRE).source());
		double perCold = ColdModel.exposure(760) / 100;
		assertEquals(ColdModel.secondsUntil(150, perCold) - 760, numbers.get(NumberId.CAMPFIRE), 1e-9);
	}

	@Test
	void spawnIsTheMedianOfSessionMedians() {
		List<SessionSummary> sessions = List.of(new SessionSummary(2_000_000_000L, skips(2_000_000_000L, 6, 90_000)),
				new SessionSummary(1_000_000_000L, skips(1_000_000_000L, 9, 120_000)),
				// 3 spawns, too few to count on their own
				new SessionSummary(500_000_000L, skips(500_000_000L, 3, 30_000)));
		YourNumbers numbers = learn(sessions, Map.of());
		assertEquals(105, numbers.get(NumberId.SPAWN), 1e-9);
		assertEquals(15, numbers.num(NumberId.SPAWN).basis());
		// cycle = spawn + 20 s, a skip is 10 s of it
		assertEquals(20, numbers.get(NumberId.NOT_MINING), 1e-9);
		// 100k per mining entry, none saved here
		assertEquals(Source.START, numbers.num(NumberId.COINS_PER_SPAWN).source());
	}

	@Test
	void corpseRulesAndSpawnGem() {
		long session = 1_000_000_000L;
		List<JournalEntry> entries = skips(session, 12, 100_000);
		List<MiningEntry> mining = List.of(new MiningEntry(1, session, session + 1, Map.of("Rough Peridot Gemstone", 640_000L), false, Map.of()),
				new MiningEntry(1, session, session + 2, Map.of("Flawed Jade Gemstone", 1_000L), false, Map.of()));
		YourNumbers numbers = learn(List.of(new SessionSummary(session, entries, mining, List.of())), Map.of());
		assertEquals("PERI", numbers.spawnGem(), "100 fine of peridot beats 12.5 of jade");
		assertEquals(4.0 / 12, numbers.get(NumberId.SPAWN_GEM), 1e-9);
		assertEquals(3.0 / 12, numbers.get(NumberId.EXTRA_CORPSE), 1e-9);
		assertEquals(0.5, numbers.get(NumberId.LAPIS_SHARE), 1e-9);
		// 2 mining entries at 100k for 12 spawns
		assertEquals(200_000.0 / 12, numbers.get(NumberId.COINS_PER_SPAWN), 1e-9);
	}

	// a mined jasper shaft: 1000 own blocks + 100 spread at 11 ticks, 4 in boost
	private static JournalEntry mined(long at, int looted, double flawedShare) {
		// same 1,100,000 base drops every shaft, a share of them flawed
		long flawed = Math.round(1_100_000 * flawedShare);
		long rough = 1_100_000 - flawed;
		List<Corpse> corpses = new ArrayList<>();
		for (int i = 0; i < 3; i++) corpses.add(new Corpse("Lapis", i < looted));
		return EntryBuilder.entry().sessionId(1).enteredAt(at).shaftId("JASP_1").durationMillis(760_000).corpses(corpses)
				.gems(new GemYield("Jasper", rough, flawed, 0, 0, 0))
				.mining(new MiningStats(700_000, 60_000, 1_000, 100, "magenta_stained_glass", 11.0, 4.0, 140_000, 0, 11.0)).build();
	}

	@Test
	void minedShaftsGiveThePace() {
		List<JournalEntry> entries = new ArrayList<>();
		// flawed share 15% + 1 point per looted corpse
		for (int i = 0; i < 8; i++) entries.add(mined(i * 1_000_000L, i % 4, 0.15 + 0.01 * (i % 4)));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of());
		assertEquals(Source.TRACKED, numbers.num(NumberId.TICKS_4000).source());
		assertEquals(11, numbers.get(NumberId.TICKS_4000));
		// speed 4000 x 30 / 11 = 10,909: topaz 9.6 -> 10, bp7 8.25 -> 8, ruby 6.9 -> 7
		assertEquals(Source.CALCULATED, numbers.num(NumberId.TICKS_3500).source());
		assertEquals(10, numbers.get(NumberId.TICKS_3500));
		assertEquals(8, numbers.get(NumberId.TICKS_3000));
		assertEquals(7, numbers.get(NumberId.TICKS_2500));
		assertEquals(4, numbers.get(NumberId.BOOST_TICKS));
		assertEquals(0.2, numbers.get(NumberId.BOOST), 1e-9);
		assertEquals(0.1, numbers.get(NumberId.SPREAD), 1e-9);
		assertEquals(60, numbers.get(NumberId.SETUP), 1e-9);
		assertEquals(1.0, numbers.get(NumberId.PER_CORPSE), 1e-3);
		assertEquals(0.15, numbers.get(NumberId.FLAWED), 1e-5);
		// rough + 80 x flawed = drops x (1 + 79 x share), so 1,100,000 drops / 1,100 blocks whatever the share
		assertEquals(1_000, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-6);
	}

	@Test
	void typedWinsAndKeepsTheTracked() {
		List<SessionSummary> sessions = List.of(new SessionSummary(1_000_000_000L, skips(1_000_000_000L, 6, 90_000)));
		YourNumbers numbers = learn(sessions, Map.of("spawn", 75.0, "ticks_3000", 6.0));
		assertEquals(Source.SET, numbers.num(NumberId.SPAWN).source());
		assertEquals(75, numbers.get(NumberId.SPAWN));
		assertEquals(90, numbers.num(NumberId.SPAWN).tracked());
		// typed bp7 ticks set the speed for the rest: 3000 x 30 / 6 = 15,000, jasper 8
		assertEquals(6, numbers.get(NumberId.TICKS_3000));
		assertEquals(8, numbers.get(NumberId.TICKS_4000));
	}

	@Test
	void typingParses() {
		assertEquals(104, NumberId.SPAWN.parse("1:44"));
		assertEquals(104, NumberId.SPAWN.parse("1m 44s"));
		assertEquals(104, NumberId.SPAWN.parse("104"));
		assertEquals(0.64, NumberId.EFFICIENCY.parse("64%"), 1e-9);
		assertEquals(1_400_000, NumberId.COINS_PER_SPAWN.parse("1.4M"), 1e-6);
		assertEquals(500_000, NumberId.COINS_PER_SPAWN.parse("500k"), 1e-6);
		assertNull(NumberId.EFFICIENCY.parse("150"), "over 100%");
		assertNull(NumberId.TICKS_4000.parse("0"));
		assertNull(NumberId.SPAWN.parse("abc"));
		assertEquals("12:50", NumberId.FREEZE.format(770));
		assertEquals("1m 44s", NumberId.SPAWN.format(104));
	}
}
