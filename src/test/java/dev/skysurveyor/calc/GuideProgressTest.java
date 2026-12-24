package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;

import static dev.skysurveyor.calc.LearnerInputBuilder.input;
import static dev.skysurveyor.journal.SessionBuilder.session;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideProgressTest {
	private static final GameData DATA = GameData.defaults();

	private static List<MiningEntry> coins(List<JournalEntry> entries) {
		return entries.stream().map(e -> new MiningEntry(1, 1, e.enteredAt() - 5_000, Map.of(), false, Map.of())).toList();
	}

	private static GuideProgress progress(List<JournalEntry> entries, Map<String, Double> typed) {
		List<SessionSummary> sessions = entries.isEmpty() ? List.of() : List.of(session(1, entries).mining(coins(entries)).build());
		Learner.Input in = input(sessions).outside(100_000.0).typed(typed).build();
		return GuideProgress.of(in, Learner.learn(in, DATA), DATA);
	}

	private static List<JournalEntry> skips(int count) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			out.add(EntryBuilder.entry().sessionId(1).enteredAt(1_000_000L + i * 120_000L).durationMillis(10_000).searchMillis(100_000L)
					.shaftId("PERI_1").corpses(List.of(new Corpse("Lapis", true))).build());
		}
		return out;
	}

	private static JournalEntry mined(long at) {
		return EntryBuilder.mined(at)
				.corpses(List.of(new Corpse("Lapis", true))).gems(new GemYield("Jasper", 935_000, 165_000, 0, 0, 0)).build();
	}

	private static String plain(String text) {
		return text.replaceAll("§.", "");
	}

	@Test
	void freshInstallListsAllThree() {
		GuideProgress progress = progress(List.of(), Map.of());
		assertTrue(progress.shows());
		assertEquals(new GuideProgress(0, false, 0, false, 0, false), progress);
		assertEquals("Starting values until yours are in: 0 of 5 spawns, 0 of 1 mined shaft, 0 of 10 shafts", plain(progress.line()));
	}

	@Test
	void countsWhatIsThere() {
		GuideProgress progress = progress(skips(3), Map.of());
		assertEquals(new GuideProgress(3, false, 0, false, 3, false), progress);
	}

	@Test
	void onlyWhatIsMissing() {
		List<JournalEntry> entries = new ArrayList<>(skips(6));
		entries.add(mined(10_000_000L));
		GuideProgress progress = progress(entries, Map.of());
		assertTrue(progress.shows());
		assertEquals(new GuideProgress(6, true, 1, true, 7, false), progress);
		assertEquals("Starting values until yours are in: 7 of 10 shafts", plain(progress.line()));
		assertTrue(progress.hover().contains("§7Spawn numbers: §aTracked"));
		assertTrue(progress.hover().contains("§7Mining numbers: §aTracked"));
		assertTrue(progress.hover().contains("§7Corpse odds: §f7 of 10 shafts"));
	}

	@Test
	void goneOnceEverythingIsIn() {
		List<JournalEntry> entries = new ArrayList<>(skips(12));
		entries.add(mined(10_000_000L));
		GuideProgress progress = progress(entries, Map.of());
		assertFalse(progress.shows());
		assertEquals(12, progress.spawns());
		assertEquals(1, progress.mined());
		assertEquals(13, progress.shafts());
	}

	@Test
	void miningNeedsAMinedShaft() {
		List<JournalEntry> entries = new ArrayList<>(skips(12));
		entries.add(EntryBuilder.entry().sessionId(1).enteredAt(10_000_000L).shaftId("JASP_1").durationMillis(200_000).build());
		onlyMiningIsMissing(progress(entries, Map.of()));
	}

	@Test
	void aShaftFromBeforeTheRangeCounts() {
		List<JournalEntry> all = new ArrayList<>(List.of(mined(0)));
		all.addAll(skips(12));
		Learner.Input in = input(session(1, skips(12)).mining(coins(skips(12))).build()).outside(100_000.0)
				.typed(Map.of(NumberId.TICKS_4000.key(), 11.0)).allTime(all).build();
		GuideProgress progress = GuideProgress.of(in, Learner.learn(in, DATA), DATA);
		assertFalse(progress.shows());
		assertEquals(1, progress.mined());
		assertTrue(progress.minedIn());
	}

	@Test
	void typedCountsAsIn() {
		Map<String, Double> typed = Map.of(NumberId.SPAWN.key(), 90.0, NumberId.COINS_PER_SPAWN.key(), 1e6, NumberId.EXTRA_CORPSE.key(), 0.2, NumberId.LAPIS_SHARE.key(), 0.3,
				NumberId.EFFICIENCY.key(), 70.0, NumberId.GEMS_PER_BLOCK.key(), 100.0, NumberId.TICKS_4000.key(), 11.0);
		GuideProgress progress = progress(List.of(), typed);
		assertFalse(progress.shows());
		assertEquals(new GuideProgress(0, true, 0, true, 0, true), progress);
		assertTrue(progress.hover().contains("§7Spawn numbers: §eSet by you"));
		assertTrue(progress.hover().contains("§7Mining numbers: §eSet by you"));
		assertTrue(progress.hover().contains("§7Corpse odds: §eSet by you"));
	}

	@Test
	void halfTypedStillMissing() {
		onlyMiningIsMissing(progress(skips(12), Map.of(NumberId.EFFICIENCY.key(), 70.0)));
		GuideProgress odds = progress(List.of(), Map.of(NumberId.EXTRA_CORPSE.key(), 0.2));
		assertEquals(0, odds.shafts());
		assertFalse(odds.shaftsIn());
	}

	private static void onlyMiningIsMissing(GuideProgress progress) {
		assertEquals(0, progress.mined());
		assertFalse(progress.minedIn());
		assertTrue(progress.spawnsIn());
		assertTrue(progress.shaftsIn());
	}

	@Test
	void coinsPerSpawnCountsToo() {
		assertEquals(new GuideProgress(0, false, 0, false, 0, false), progress(List.of(), Map.of(NumberId.SPAWN.key(), 90.0)));
		Learner.Input old = input(new SessionSummary(1, skips(12))).outside(100_000.0).build();
		GuideProgress progress = GuideProgress.of(old, Learner.learn(old, DATA), DATA);
		assertEquals(new GuideProgress(0, false, 0, false, 12, true), progress);
	}

	@Test
	void onlySpawnsWithCoinsCount() {
		List<JournalEntry> entries = new ArrayList<>(skips(5));
		entries.add(mined(10_000_000L));
		Learner.Input in = input(session(1, entries).mining(coins(entries.subList(0, 1))).build()).outside(1_000_000.0).build();
		YourNumbers numbers = Learner.learn(in, DATA);
		assertEquals(Source.START, numbers.num(NumberId.COINS_PER_SPAWN).source());
		assertEquals(Source.TRACKED, numbers.num(NumberId.SPAWN).source());
		assertTrue(numbers.ownPace());
		assertFalse(numbers.own());
		assertEquals(new GuideProgress(1, false, 1, true, 6, false), GuideProgress.of(in, numbers, DATA));
	}

	@Test
	void spawnsOfEveryFiestaStateCountTogether() {
		List<JournalEntry> entries = new ArrayList<>();
		List<JournalEntry> skips = skips(5);
		for (int i = 0; i < 4; i++) entries.add(EntryBuilder.from(skips.get(i)).fiesta(i >= 2, 0L).build());
		GuideProgress four = inCole(entries);
		assertEquals(4, four.spawns());
		assertFalse(four.spawnsIn());
		entries.add(EntryBuilder.from(skips.get(4)).fiesta(false, 0L).build());
		assertTrue(inCole(entries).spawnsIn());
	}

	@Test
	void aFlaskThatRanOutHalfwayDoesntCount() {
		List<JournalEntry> entries = new ArrayList<>();
		for (JournalEntry skip : skips(4)) entries.add(EntryBuilder.from(skip).fiesta(true, 0L).build());
		entries.add(EntryBuilder.from(skips(5).get(4)).durationMillis(600_000).fiesta(true, 300_000L).build());
		GuideProgress progress = inCole(entries);
		assertEquals(4, progress.spawns());
		assertFalse(progress.spawnsIn());
	}

	private static GuideProgress inCole(List<JournalEntry> entries) {
		Learner.Input in = input(session(1, entries).mining(coins(entries)).build()).outside(100_000.0).state(Fiesta.State.COLE).build();
		YourNumbers numbers = Learner.learn(in, DATA);
		GuideProgress progress = GuideProgress.of(in, numbers, DATA);
		assertEquals(progress.spawnsIn(), numbers.ownSpawns());
		return progress;
	}

	@Test
	void doneShowsNothing() {
		assertFalse(GuideProgress.DONE.shows());
	}

	@Test
	void plainText() {
		List<GuideProgress> all = List.of(progress(List.of(), Map.of()), progress(skips(3), Map.of()), progress(skips(12), Map.of()),
				progress(List.of(), Map.of(NumberId.SPAWN.key(), 90.0)));
		for (GuideProgress progress : all) {
			List<String> text = new ArrayList<>(progress.hover());
			text.add(progress.line());
			for (String line : text) assertFalse(line.contains("·") || line.contains("—") || plain(line).isBlank(), line);
		}
	}

	@Test
	void shaftsLeftBeforeTheCorpseListDontCount() {
		List<JournalEntry> entries = skips(12).stream().map(e -> EntryBuilder.from(e).corpses(List.of()).build()).toList();
		GuideProgress progress = progress(entries, Map.of());
		assertEquals(0, progress.shafts());
		assertFalse(progress.shaftsIn());
	}
}
