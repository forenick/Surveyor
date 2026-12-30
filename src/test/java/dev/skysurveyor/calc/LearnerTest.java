package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.calc.YourNumbers.StateNum;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.Pauses;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.money.ShaftValues;
import dev.skysurveyor.settings.CalculatorSettings;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;

import static dev.skysurveyor.calc.LearnerInputBuilder.input;
import static dev.skysurveyor.journal.SessionBuilder.session;
import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LearnerTest {
	private static final GameData DATA = GameData.defaults();

	private static YourNumbers learn(List<SessionSummary> sessions, Map<String, Double> typed) {
		return input(sessions).outside(100_000.0).typed(typed).learn();
	}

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
		assertEquals(12, numbers.get(NumberId.TICKS_4000));
		assertEquals(11, numbers.get(NumberId.TICKS_3500));
		assertEquals(9, numbers.get(NumberId.TICKS_3000));
		assertEquals(8, numbers.get(NumberId.TICKS_2500));
		assertNull(numbers.spawnGem());
		assertEquals(Source.CALCULATED, numbers.num(NumberId.CAMPFIRE).source());
		double perCold = ColdModel.exposure(760) / 100;
		assertEquals(ColdModel.secondsUntil(150, perCold) - 760, numbers.get(NumberId.CAMPFIRE), 1e-9);
	}

	@Test
	void freezeAfterFromAShaftLeftCold() {
		JournalEntry left = EntryBuilder.entry().sessionId(1).enteredAt(1_000_000L).shaftId("SAPP_1").durationMillis(637_394).coldAtExit(-79).build();
		YourNumbers.Num freeze = learn(List.of(new SessionSummary(1, List.of(left))), Map.of()).num(NumberId.FREEZE);
		assertEquals(Source.TRACKED, freeze.source());
		assertEquals(756.2, freeze.value(), 0.1);
		assertEquals(1, freeze.basis());
		assertEquals("shaft", freeze.unit());
		JournalEntry warm = EntryBuilder.entry().sessionId(1).enteredAt(1_000_000L).shaftId("PERI_1").durationMillis(286_911).coldAtExit(-29).build();
		assertEquals(Source.START, learn(List.of(new SessionSummary(1, List.of(warm))), Map.of()).num(NumberId.FREEZE).source());
	}

	@Test
	void spawnIsTheMedianOfSessionMedians() {
		List<SessionSummary> sessions = List.of(new SessionSummary(2_000_000_000L, skips(2_000_000_000L, 6, 90_000)),
				new SessionSummary(1_000_000_000L, skips(1_000_000_000L, 9, 120_000)),
				new SessionSummary(500_000_000L, skips(500_000_000L, 3, 30_000)));
		YourNumbers numbers = learn(sessions, AverageSpawn.MIDDLE);
		assertEquals(105, numbers.get(NumberId.SPAWN), 1e-9);
		assertEquals(15, numbers.num(NumberId.SPAWN).basis());
		assertEquals(20, numbers.get(NumberId.NOT_MINING), 1e-9);
		assertEquals(Source.START, numbers.num(NumberId.COINS_PER_SPAWN).source());
	}

	private static YourNumbers learn(List<SessionSummary> sessions, AverageSpawn how) {
		return input(sessions).outside(e -> (double) e.items().get(COINS)).averageSpawn(how).learn();
	}

	private static final String COINS = "Rough Jade Gemstone";
	private static final long[][] SPAWNS = {{83_000, 800_000}, {83_000, 800_000}, {83_000, 800_000}, {83_000, 800_000}, {283_000, 2_800_000}};

	private static SessionSummary spawned(long id, long[]... spawns) {
		List<JournalEntry> entries = new ArrayList<>();
		List<MiningEntry> mining = new ArrayList<>();
		long at = id;
		for (long[] spawn : spawns) {
			at += spawn[0] + 20_000;
			entries.add(EntryBuilder.entry().sessionId(id).enteredAt(at).durationMillis(10_000).searchMillis(spawn[0]).shaftId("PERI_1").build());
			if (spawn[1] > 0) mining.add(new MiningEntry(1, id, at - 5_000, Map.of(COINS, spawn[1]), false, Map.of()));
		}
		return session(id, entries).mining(mining).build();
	}

	@Test
	void averageSpawnCountsTheSpawnsItsCoinsComeFrom() {
		List<SessionSummary> sessions = List.of(spawned(1_000_000_000L, SPAWNS));
		YourNumbers average = learn(sessions, AverageSpawn.AVERAGE);
		assertEquals(123, average.get(NumberId.SPAWN), 1e-9);
		assertEquals(5, average.num(NumberId.SPAWN).basis());
		assertEquals(1_200_000, average.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(new YourNumbers.OtherSpawn(AverageSpawn.MIDDLE, 83), average.num(NumberId.SPAWN).otherSpawn());
		YourNumbers middle = learn(sessions, AverageSpawn.MIDDLE);
		assertEquals(83, middle.get(NumberId.SPAWN), 1e-9);
		assertEquals(1_200_000, middle.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(new YourNumbers.OtherSpawn(AverageSpawn.AVERAGE, 123), middle.num(NumberId.SPAWN).otherSpawn());
	}

	@Test
	void shortSessionsGiveTheSameSpawnNumbers() {
		long id = 1_000_000_000L;
		for (List<SessionSummary> sessions : List.of(List.of(spawned(id, SPAWNS)),
				List.of(spawned(2 * id, SPAWNS[4]), spawned(id, SPAWNS[0], SPAWNS[1], SPAWNS[2], SPAWNS[3])),
				List.of(spawned(3 * id, SPAWNS[3], SPAWNS[4]), spawned(2 * id, SPAWNS[2]), spawned(id, SPAWNS[0], SPAWNS[1])))) {
			YourNumbers numbers = learn(sessions, AverageSpawn.AVERAGE);
			assertEquals(123, numbers.get(NumberId.SPAWN), 1e-9);
			assertEquals(1_200_000, numbers.get(NumberId.COINS_PER_SPAWN), 1e-6);
		}
	}

	@Test
	void averageSpawnWithoutCoinRecords() {
		long id = 1_000_000_000L;
		SessionSummary old = new SessionSummary(id, spawned(id, SPAWNS).entries());
		assertEquals(123, learn(List.of(old), AverageSpawn.AVERAGE).get(NumberId.SPAWN), 1e-9);
		SessionSummary brief = spawned(2 * id, SPAWNS[0], SPAWNS[1]);
		YourNumbers few = learn(List.of(brief, old), AverageSpawn.AVERAGE);
		assertEquals((123 * 5 + 83 * 2) / 7.0, few.get(NumberId.SPAWN), 1e-9);
		assertEquals(7, few.num(NumberId.SPAWN).basis());
		assertEquals(Source.START, few.num(NumberId.COINS_PER_SPAWN).source());
		assertEquals(Source.START, learn(List.of(brief), AverageSpawn.AVERAGE).num(NumberId.SPAWN).source());
		YourNumbers matched = learn(List.of(spawned(2 * id, SPAWNS[0], SPAWNS[1], SPAWNS[2], SPAWNS[3], SPAWNS[0]), old), AverageSpawn.AVERAGE);
		assertEquals(83, matched.get(NumberId.SPAWN), 1e-9);
		assertEquals(5, matched.num(NumberId.SPAWN).basis());
	}

	@Test
	void aQuickSpawnWithoutCoinsStaysInBothSums() {
		long[] quick = {4_000, 0};
		YourNumbers five = learn(List.of(spawned(1_000_000_000L, SPAWNS[0], SPAWNS[1], quick, SPAWNS[2], SPAWNS[3])), AverageSpawn.AVERAGE);
		assertEquals(Source.START, five.num(NumberId.COINS_PER_SPAWN).source());
		YourNumbers six = learn(List.of(spawned(1_000_000_000L, SPAWNS[0], SPAWNS[1], quick, SPAWNS[2], SPAWNS[3], SPAWNS[0])), AverageSpawn.AVERAGE);
		assertEquals(4_000_000.0 / 6, six.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(6, six.num(NumberId.COINS_PER_SPAWN).basis());
		assertEquals(419 / 6.0, six.get(NumberId.SPAWN), 1e-9);
	}

	@Test
	void corpseRulesAndSpawnGem() {
		long session = 1_000_000_000L;
		List<JournalEntry> entries = skips(session, 12, 100_000);
		List<MiningEntry> mining = new ArrayList<>(List.of(new MiningEntry(1, session, session + 1, Map.of("Rough Peridot Gemstone", 640_000L), false, Map.of()),
				new MiningEntry(1, session, session + 2, Map.of("Flawed Jade Gemstone", 1_000L), false, Map.of())));
		for (int i = 1; i < 5; i++) mining.add(new MiningEntry(1, session, entries.get(i).enteredAt() - 5_000, Map.of(), false, Map.of()));
		YourNumbers numbers = learn(List.of(session(session, entries).mining(mining).build()), Map.of());
		assertEquals("PERI", numbers.spawnGem(), "100 fine of peridot beats 12.5 of jade");
		assertEquals(4.0 / 12, numbers.get(NumberId.SPAWN_GEM), 1e-9);
		assertEquals(3.0 / 12, numbers.get(NumberId.EXTRA_CORPSE), 1e-9);
		assertEquals(0.5, numbers.get(NumberId.LAPIS_SHARE), 1e-9);
		assertEquals(600_000.0 / 12, numbers.get(NumberId.COINS_PER_SPAWN), 1e-9);
	}

	private static JournalEntry mined(long at, int looted, double flawedShare) {
		return mined(at, looted, flawedShare, "JASP_1");
	}

	private static JournalEntry mined(long at, int looted, double flawedShare, String shaftId) {
		long flawed = Math.round(1_100_000 * flawedShare);
		long rough = 1_100_000 - flawed;
		List<Corpse> corpses = new ArrayList<>();
		for (int i = 0; i < 3; i++) corpses.add(new Corpse("Lapis", i < looted));
		return EntryBuilder.mined(at).shaftId(shaftId).corpses(corpses)
				.gems(new GemYield("Jasper", rough, flawed, 0, 0, 0)).build();
	}

	private static JournalEntry leftEarly(long at, int blocks, int cold, String exit) {
		return EntryBuilder.entry().sessionId(1).enteredAt(at).shaftId("JASP_1").durationMillis(600_000).exit(exit).coldAtExit(cold)
				.gems(new GemYield("Jasper", 900_000, 150_000, 0, 0, 0))
				.mining(stats().millis(540_000).blocks(blocks).boost(4.0, 108_000).build()).build();
	}

	@Test
	void roughTheSacksCompactedIsUndone() {
		GemYield gems = new GemYield("Onyx", 0, 9, 139, 2_576, 589);
		assertEquals(0.820, gems.flawedShare(), 1e-3);
		JournalEntry entry = EntryBuilder.entry().shaftId("ONYX_1").gems(gems)
				.sacksAdded(Map.of("Fine Onyx Gemstone", 180L, "Flawed Onyx Gemstone", 11_129L, "Rough Onyx Gemstone", 46_142L))
				.sacksRemoved(Map.of("Flawed Onyx Gemstone", 11_120L, "Rough Onyx Gemstone", 46_160L)).build();
		assertEquals(11_141.0 / 59_859, entry.flawedShare(), 1e-9);

		GemYield jasper = new GemYield("Jasper", 220_311, 44_188, 1, 3_256, 653);
		JournalEntry sold = EntryBuilder.entry().shaftId("JASP_1").gems(jasper)
				.sacksAdded(Map.of("Fine Jasper Gemstone", 1L, "Flawed Jasper Gemstone", 44_201L, "Rough Jasper Gemstone", 220_311L))
				.sacksRemoved(Map.of("Fine Jasper Gemstone", 800L, "Flawed Jasper Gemstone", 16L, "Rough Jasper Gemstone", 16L)).build();
		assertEquals(jasper.flawedShare(), sold.flawedShare(), 0);
	}

	@Test
	void fineTheSacksCompactedCountsAsFlawed() {
		GemYield compacted = new GemYield("Jade", 143_680, 7, 388, 2_129, 460);
		GemYield asMined = new GemYield("Jade", 143_680, 31_047, 0, 2_129, 460);
		assertEquals(asMined.flawedShare(), compacted.flawedShare(), 1e-12);
		assertEquals(0.1777, compacted.flawedShare(), 1e-4);

		MiningStats mining = stats().millis(699_100).setup(70_967).blocks(1_173).spread(136).block("lime_stained_glass_pane").ticks(9.0)
				.boost(6.0, 143_555).paused(6_800).blockTicks(9.0).build();
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			entries.add(EntryBuilder.entry().sessionId(1).enteredAt(i * 1_000_000L).shaftId("JADE_1").durationMillis(770_067)
					.corpses(List.of()).gems(i == 1 ? asMined : compacted).mining(mining).build());
		}
		YourNumbers numbers = learn(List.of(session(1, entries).build()), Map.of());
		assertEquals(135.4, numbers.get(NumberId.GEMS_PER_BLOCK), 0.1);
		assertEquals(0.1777, numbers.get(NumberId.FLAWED), 1e-4);
	}

	@Test
	void aFullSackShaftTeachesNoGems() {
		MiningStats mining = stats().blocks(990).spread(195).block("black_stained_glass").build();
		JournalEntry full = EntryBuilder.entry().sessionId(1).enteredAt(0).shaftId("ONYX_2").durationMillis(760_000).corpses(List.of())
				.gems(new GemYield("Onyx", 80_623, 18_095, 0, 0, 0)).pristineItems(Map.of("Flawed Onyx Gemstone", 31_333L))
				.sacksAdded(Map.of("Rough Onyx Gemstone", 80_623L, "Flawed Onyx Gemstone", 18_095L)).sacksRemoved(Map.of()).mining(mining).build();
		assertTrue(full.sackFull());
		JournalEntry fine = EntryBuilder.from(full).enteredAt(1_000_000).gems(new GemYield("Onyx", 140_000, 31_500, 0, 0, 0))
				.sacksAdded(Map.of("Rough Onyx Gemstone", 140_000L, "Flawed Onyx Gemstone", 31_500L)).build();
		assertFalse(fine.sackFull());
		assertFalse(EntryBuilder.from(full).pristineItems(null).build().sackFull(), "old saves have no msgs");
		YourNumbers numbers = learn(List.of(new SessionSummary(1, List.of(full, fine))), Map.of());
		assertEquals(171_500.0 / 1_185, numbers.get(NumberId.GEMS_PER_BLOCK), 0.1);
		assertEquals(31_500.0 / 171_500, numbers.get(NumberId.FLAWED), 1e-4);
		YourNumbers alone = learn(List.of(new SessionSummary(1, List.of(full))), Map.of());
		assertEquals(Source.START, alone.num(NumberId.GEMS_PER_BLOCK).source());
		assertEquals(learn(List.of(), Map.of()).get(NumberId.GEMS_PER_BLOCK), alone.get(NumberId.GEMS_PER_BLOCK));
		assertTrue(alone.num(NumberId.GEMS_PER_BLOCK).leftOut());
		assertEquals(98_718.0 / 1_185, alone.num(NumberId.GEMS_PER_BLOCK).rejected().value(), 0.1);
		assertEquals(1, alone.num(NumberId.GEMS_PER_BLOCK).rejected().basis());
	}

	private static JournalEntry onyx(long at, boolean full, Boolean fiesta) {
		long rough = full ? 80_623 : 140_000;
		long flawed = full ? 18_095 : 31_500;
		return EntryBuilder.mined(at).shaftId("ONYX_2").corpses(List.of())
				.gems(new GemYield("Onyx", rough, flawed, 0, 0, 0)).pristineItems(Map.of("Flawed Onyx Gemstone", 31_333L))
				.sacksAdded(Map.of("Rough Onyx Gemstone", rough, "Flawed Onyx Gemstone", flawed)).sacksRemoved(Map.of())
				.mining(stats().blocks(990).spread(195).block("black_stained_glass").build()).fiesta(fiesta, 0L).build();
	}

	@Test
	void aStateOfFullSacksTakesAnotherStates() {
		JournalEntry none = onyx(0, false, false);
		List<JournalEntry> entries = new ArrayList<>(List.of(none));
		for (int i = 1; i <= 3; i++) entries.add(onyx(i * 1_000_000L, true, true));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of(), State.COLE);
		Num gems = numbers.num(NumberId.GEMS_PER_BLOCK);
		assertEquals(171_500.0 / 1_185 * 1.25, gems.value(), 0.1);
		assertEquals(Source.CALCULATED, gems.source());
		assertEquals(1, gems.basis());
		assertEquals(98_718.0 / 1_185, gems.rejected().value(), 0.1);
		assertEquals(3, gems.rejected().basis());
		Map<State, StateNum> states = numbers.fiesta().of(NumberId.GEMS_PER_BLOCK);
		assertEquals(List.of(State.NONE), states.get(State.COLE).from());
		assertEquals(List.of(State.NONE), states.get(State.FLASK).from());
		assertNull(states.get(State.FLASK).num().rejected());
		assertEquals(learn(List.of(new SessionSummary(1, List.of(none))), Map.of(), State.NONE).num(NumberId.GEMS_PER_BLOCK), states.get(State.NONE).num());

		StateNum pool = learn(List.of(new SessionSummary(1, List.of(onyx(0, true, null)))), Map.of(), State.COLE).fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.COLE);
		assertEquals(Source.START, pool.num().source());
		assertFalse(pool.pool());
		assertTrue(pool.num().leftOut());
		assertEquals(140, learn(List.of(new SessionSummary(1, List.of(onyx(0, true, true)))), Map.of("gems_per_block_cole", 140.0), State.COLE).get(NumberId.GEMS_PER_BLOCK));
	}

	@Test
	void aFullSackShaftTeachesTheRest() {
		YourNumbers full = learn(List.of(new SessionSummary(1, List.of(onyx(0, true, null)))), Map.of());
		YourNumbers whole = learn(List.of(new SessionSummary(1, List.of(onyx(0, false, null)))), Map.of());
		for (NumberId id : NumberId.values()) {
			if (id != NumberId.GEMS_PER_BLOCK && id != NumberId.FLAWED) assertEquals(whole.num(id), full.num(id), id.name());
		}
		assertEquals(Source.TRACKED, full.num(NumberId.TICKS_4000).source());
		assertEquals(Source.TRACKED, full.num(NumberId.EFFICIENCY).source());
		assertEquals(18_095.0 / 98_718, full.get(NumberId.FLAWED), 1e-4);
		assertEquals(whole.layouts(), full.layouts());
		assertEquals(whole.level(), full.level());
		assertEquals(whole.speed(), full.speed());
	}

	@Test
	void minedNeedsItsOwnGemAndAnEfficiencyRecord() {
		JournalEntry jasper = mined(0, 0, 0.15);
		assertTrue(Learner.mined(jasper));
		assertFalse(Learner.mined(EntryBuilder.from(jasper).mining(null).build()), "before mining was tracked");
		assertFalse(Learner.mined(EntryBuilder.from(jasper).shaftId("UMBE_1").gems(null).build()), "metal shaft");
		assertFalse(Learner.mined(EntryBuilder.from(jasper)
				.mining(stats().millis(200_000).blocks(300).spread(30).boost(4.0, 40_000).build()).build()),
				"under 5 min of mining");
		assertFalse(Learner.mined(EntryBuilder.from(jasper)
				.mining(stats().block("green_stained_glass").build()).build()),
				"mined another gem");
	}

	@Test
	void minedShaftsGiveThePace() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 8; i++) entries.add(mined(i * 1_000_000L, i % 4, 0.15 + 0.01 * (i % 4)));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of());
		assertEquals(Source.TRACKED, numbers.num(NumberId.TICKS_4000).source());
		assertEquals(11, numbers.get(NumberId.TICKS_4000));
		assertEquals(Source.CALCULATED, numbers.num(NumberId.TICKS_3500).source());
		assertEquals(10, numbers.get(NumberId.TICKS_3500));
		assertEquals(8, numbers.get(NumberId.TICKS_3000));
		assertEquals(7, numbers.get(NumberId.TICKS_2500));
		assertEquals(4, numbers.get(NumberId.BOOST_TICKS));
		assertEquals(0.2, numbers.get(NumberId.BOOST), 1e-9);
		assertEquals(0.1, numbers.get(NumberId.SPREAD), 1e-9);
		assertEquals(60, numbers.get(NumberId.SETUP), 1e-9);
		assertEquals(0.15, numbers.get(NumberId.FLAWED), 1e-5);
		assertEquals(1_000, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-6);
	}

	@Test
	void pristinePerCorpseFromThePet() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 2; i++) entries.add(mined(i * 1_000_000L, 2, 0.15 + 0.02));
		double[] perfection = {0.5, 1, 0.9, 1, 0.9, 1};
		for (int i = 0; i < 6; i++) {
			entries.add(EntryBuilder.from(mined((i + 2) * 1_000_000L, 2, 0.15 + 0.02 * perfection[i])).perfection(perfection[i]).build());
		}
		List<SessionSummary> sessions = List.of(new SessionSummary(1, entries));
		YourNumbers all = learn(sessions, Map.of());
		YourNumbers.Num perCorpse = all.num(NumberId.PRISTINE_PER_CORPSE);
		assertEquals(Source.TRACKED, perCorpse.source());
		assertEquals(5.3 / 6, perCorpse.value(), 1e-9);
		assertEquals(6, perCorpse.basis());
		assertEquals(0.15, all.get(NumberId.FLAWED), 1e-5);
		YourNumbers newest = input(sessions).outside(100_000.0).allTime(entries).minedShafts(5).learn();
		assertEquals(4.8 / 5, newest.get(NumberId.PRISTINE_PER_CORPSE), 1e-9);
		assertEquals(5, newest.num(NumberId.PRISTINE_PER_CORPSE).basis());
		YourNumbers.Num typed = learn(sessions, Map.of("pristine_per_corpse", 0.5)).num(NumberId.PRISTINE_PER_CORPSE);
		assertEquals(Source.SET, typed.source());
		assertEquals(0.5, typed.value());
		assertEquals(5.3 / 6, typed.tracked(), 1e-9);
	}

	@Test
	void oldShaftsFollowTheKnownPet() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 4; i++) entries.add(mined(i * 1_000_000L, 4, 0.15));
		entries.add(EntryBuilder.from(mined(4_000_000L, 4, 0.15)).perfection(0.0).build());
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of());
		assertEquals(0, numbers.get(NumberId.PRISTINE_PER_CORPSE), 1e-9);
		assertEquals(0.15, numbers.get(NumberId.FLAWED), 1e-5);
	}

	@Test
	void oldShaftsFollowTheTypedPet() {
		List<JournalEntry> entries = new ArrayList<>(List.of(mined(0, 4, 0.10)));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of("pristine_per_corpse", 0.0));
		assertEquals(0.10, numbers.get(NumberId.FLAWED), 1e-5);
		entries.add(EntryBuilder.from(mined(1_000_000L, 4, 0.10)).perfection(0.0).build());
		assertEquals(0.10, learn(List.of(new SessionSummary(1, entries)), Map.of("pristine_per_corpse", 1.0)).get(NumberId.FLAWED), 1e-5);
	}

	@Test
	void basePristineNeverUnderZero() {
		YourNumbers numbers = learn(List.of(new SessionSummary(1, List.of(mined(0, 4, 0.029)))), Map.of());
		assertEquals(0, numbers.get(NumberId.FLAWED), 1e-9);
	}

	@Test
	void pristinePerCorpseStartsAtALvl100Golem() {
		YourNumbers numbers = learn(List.of(new SessionSummary(1, List.of(mined(0, 2, 0.15 + 0.02)))), Map.of());
		assertEquals(Source.START, numbers.num(NumberId.PRISTINE_PER_CORPSE).source());
		assertEquals(1, numbers.get(NumberId.PRISTINE_PER_CORPSE), 1e-9);
		assertEquals(0.15, numbers.get(NumberId.FLAWED), 1e-5);
	}

	@Test
	void aSlowPlayerScalesEveryRoute() {
		List<JournalEntry> quick = new ArrayList<>();
		List<JournalEntry> slow = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			quick.add(mined(i * 1_000_000L, 0, 0.15));
			slow.add(EntryBuilder.from(mined(i * 1_000_000L, 0, 0.15))
					.mining(stats().blocks(500).spread(50).build()).build());
		}
		slow.add(EntryBuilder.from(mined(9_000_000L, 0, 0.15, "PERI_1"))
				.mining(stats().blocks(375).spread(40).block("green_stained_glass").build()).build());
		YourNumbers a = learn(List.of(new SessionSummary(1, quick)), Map.of());
		YourNumbers b = learn(List.of(new SessionSummary(1, slow)), Map.of());
		double route = Layouts.preset(a, DATA.layout("TOPA_1"), DATA);
		assertEquals(route, Layouts.preset(b, DATA.layout("TOPA_1"), DATA), 1e-9, "same ticks + boost = same route");
		assertEquals(a.level().value() / 2, b.level().value(), 1e-9);
		assertEquals(4, b.level().basis());
		assertEquals(a.layouts().get("TOPA_1").efficiency().value() / 2, b.layouts().get("TOPA_1").efficiency().value(), 1e-9);
		double own = Efficiency.shown(slow.getLast().mining());
		double forHim = b.level().value() * Layouts.preset(b, DATA.layout("PERI_1"), DATA);
		assertEquals((own + 4 * forHim) / 5, b.layouts().get("PERI_1").efficiency().value(), 1e-9);
		assertEquals(forHim, b.scaled(b.layouts().get("PERI_1")), 1e-9);
	}

	@Test
	void efficiencyPerLayout() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 8; i++) entries.add(mined(i * 1_000_000L, 0, 0.15));
		double shown = Efficiency.shown(entries.getFirst().mining());
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of("efficiency_PERI_2", 0.5, "efficiency_CITR_1", 7.0, "efficiency_CRYS_7", 0.4, "efficiency_PERI_C", 0.3));
		assertEquals(24, numbers.layouts().size());
		YourNumbers.LayoutNum jasper = numbers.layouts().get("JASP_1");
		assertEquals(Source.TRACKED, jasper.efficiency().source());
		assertEquals(shown, jasper.efficiency().value(), 1e-9);
		assertEquals(Layouts.LAST_SHAFTS, jasper.efficiency().basis());
		assertEquals((8 + 12 * 0.5) / 20, jasper.weight(), 1e-9);
		assertEquals(8, jasper.seen());
		assertEquals(1.0 / 3, numbers.layouts().get("PERI_1").weight(), 1e-9);
		double level = shown / Layouts.preset(numbers, DATA.layout("JASP_1"), DATA);
		assertEquals(Source.TRACKED, numbers.level().source());
		assertEquals(level, numbers.level().value(), 1e-9);
		assertEquals(8, numbers.level().basis());
		YourNumbers.LayoutNum crystal = numbers.layouts().get("JASP_C");
		assertEquals(Source.CALCULATED, crystal.efficiency().source());
		double crystalPreset = Layouts.preset(numbers, DATA.layout("JASP_C"), DATA);
		assertEquals(level * crystalPreset, crystal.efficiency().value(), 1e-9);
		assertEquals(crystalPreset, crystal.preset(), 1e-9);
		assertEquals(level * crystalPreset, numbers.scaled(crystal), 1e-9);
		assertEquals(level * Layouts.preset(numbers, DATA.layout("PERI_1"), DATA), numbers.layouts().get("PERI_1").efficiency().value(), 1e-9);
		assertEquals(level * crystalPreset, numbers.layouts().get("PERI_C").efficiency().value(), 1e-9);
		assertEquals(Source.SET, numbers.layouts().get("OPAL_C").efficiency().source());
		assertEquals(0.4, numbers.layouts().get("OPAL_C").efficiency().value());
		assertEquals("CRYS_9", DATA.layout("PERI_C").group());
		assertEquals("CRYS_9", DATA.layout("JASP_C").group());
		assertEquals("CRYS_6", DATA.layout("RUBY_C").group());
		assertEquals("PERI_2", DATA.layout("PERI_2").group());
		assertEquals(level * Layouts.preset(numbers, DATA.layout("JADE_1"), DATA), numbers.layouts().get("JADE_1").efficiency().value(), 1e-9);
		assertEquals(Source.SET, numbers.layouts().get("PERI_2").efficiency().source());
		assertEquals(0.5, numbers.layouts().get("PERI_2").efficiency().value());
		assertEquals(Source.CALCULATED, numbers.layouts().get("CITR_1").efficiency().source());

		YourNumbers one = learn(List.of(new SessionSummary(1, entries.subList(0, 1))), Map.of());
		assertEquals(Source.TRACKED, one.layouts().get("JASP_1").efficiency().source());
		double jasperPreset = Layouts.preset(one, DATA.layout("JASP_1"), DATA);
		assertEquals(shown / jasperPreset, one.level().value(), 1e-9);
		assertEquals(shown, one.layouts().get("JASP_1").efficiency().value(), 1e-9);
		assertEquals(shown / jasperPreset * Layouts.preset(one, DATA.layout("TOPA_1"), DATA), one.layouts().get("TOPA_1").efficiency().value(), 1e-9);
		assertEquals(shown, one.layouts().get("JASP_1").efficiency().tracked(), 1e-9);
		assertEquals(1, one.layouts().get("JASP_1").efficiency().basis());
		assertEquals(Source.CALCULATED, one.layouts().get("JASP_C").efficiency().source());

		YourNumbers pooled = learn(List.of(new SessionSummary(1, List.of(mined(0, 0, 0.15, "JASP_C")))), Map.of());
		assertEquals(Source.TRACKED, pooled.layouts().get("PERI_C").efficiency().source());
		assertEquals(1, pooled.layouts().get("ONYX_C").efficiency().basis());
		assertEquals(Source.CALCULATED, pooled.layouts().get("OPAL_C").efficiency().source());
		assertEquals(Source.CALCULATED, pooled.layouts().get("JASP_1").efficiency().source());

		assertEquals(Source.CALCULATED, jasper.route().source());
		assertEquals(1645, jasper.route().value());
		List<JournalEntry> early = new ArrayList<>(entries);
		early.add(leftEarly(9_000_000L, 1_200, -60, "BYE"));
		early.add(leftEarly(10_000_000L, 1_400, -95, "BYE"));
		early.add(leftEarly(11_000_000L, 1_450, -50, "DEATH"));
		YourNumbers routes = learn(List.of(new SessionSummary(1, early)), Map.of("route_CITR_1", 0.0, "route_ONYX_1", -5.0));
		assertEquals(Source.CALCULATED, routes.layouts().get("JASP_1").route().source());
		assertEquals(1_200, routes.layouts().get("JASP_1").route().tracked());
		early.add(leftEarly(12_000_000L, 1_300, -70, "WARP"));
		early.add(leftEarly(13_000_000L, 900, -60, "BYE"));
		routes = learn(List.of(new SessionSummary(1, early)), Map.of("route_CITR_1", 0.0, "route_ONYX_1", -5.0));
		assertEquals(Source.CALCULATED, routes.layouts().get("JASP_1").route().source());
		assertEquals(2, routes.layouts().get("JASP_1").route().basis());
		early.add(leftEarly(14_000_000L, 1_350, -60, "BYE"));
		routes = learn(List.of(new SessionSummary(1, early)), Map.of("route_CITR_1", 0.0, "route_ONYX_1", -5.0));
		assertEquals(Source.TRACKED, routes.layouts().get("JASP_1").route().source());
		assertEquals(1_450, routes.layouts().get("JASP_1").route().value());
		assertEquals(Source.SET, routes.layouts().get("CITR_1").route().source());
		assertEquals(0, routes.layouts().get("CITR_1").route().value());
		assertEquals(1404, routes.layouts().get("ONYX_1").route().value());
		assertEquals(Source.CALCULATED, routes.layouts().get("PERI_C").route().source());
		assertEquals(1250, routes.layouts().get("PERI_C").route().value());
		List<JournalEntry> crystals = List.of(EntryBuilder.from(leftEarly(0, 1_018, -78, "BYE")).shaftId("JASP_C").build(),
				EntryBuilder.from(leftEarly(1_000_000L, 1_107, -89, "BYE")).shaftId("JASP_C").build(),
				EntryBuilder.from(leftEarly(2_000_000L, 1_200, -80, "BYE")).shaftId("JASP_C").build());
		YourNumbers ownRoute = learn(List.of(new SessionSummary(1, crystals.subList(0, 1))), Map.of());
		assertEquals(Source.CALCULATED, ownRoute.layouts().get("JASP_C").route().source());
		assertEquals(1_018, ownRoute.layouts().get("JASP_C").route().tracked());
		ownRoute = learn(List.of(new SessionSummary(1, crystals)), Map.of());
		assertEquals(Source.TRACKED, ownRoute.layouts().get("OPAL_C").route().source());
		assertEquals(1_107, ownRoute.layouts().get("OPAL_C").route().value());
		List<JournalEntry> toTheCold = List.of(crystals.get(0), crystals.get(1),
				EntryBuilder.from(leftEarly(2_000_000L, 1_032, -89, "BYE")).shaftId("JASP_C").build(),
				EntryBuilder.from(leftEarly(3_000_000L, 1_087, -99, "DEATH")).shaftId("JASP_C").build(),
				EntryBuilder.from(leftEarly(4_000_000L, 1_201, 0, "DEATH")).shaftId("JASP_C").build());
		assertEquals(1_032, learn(List.of(new SessionSummary(1, toTheCold.subList(0, 3))), Map.of()).layouts().get("ONYX_C").route().value());
		assertEquals(1_201, learn(List.of(new SessionSummary(1, toTheCold)), Map.of()).layouts().get("ONYX_C").route().value());
		YourNumbers.Num typedRoute = learn(List.of(new SessionSummary(1, toTheCold)), Map.of("route_CRYS", 900.0)).layouts().get("ONYX_C").route();
		assertEquals(900, typedRoute.value());
		assertEquals(1_201, typedRoute.tracked());
		assertEquals(1645, learn(List.of(new SessionSummary(1, toTheCold)), Map.of()).layouts().get("JASP_1").route().value());
		assertEquals("route_CRYS", Layouts.routeKey(DATA.layout("OPAL_C")));
		assertEquals(true, Layouts.isRouteKey("route_CRYS"));
		assertEquals(false, Layouts.isRouteKey("route_cole"));

		YourNumbers typed = learn(List.of(new SessionSummary(1, entries)), Map.of("efficiency", 0.7, "efficiency_PERI_2", 0.5));
		assertEquals(Source.CALCULATED, typed.layouts().get("JASP_1").efficiency().source());
		double mean = Layouts.presetMean(typed, DATA);
		assertEquals(0.7 * Layouts.preset(typed, DATA.layout("JASP_1"), DATA) / mean, typed.layouts().get("JASP_1").efficiency().value(), 1e-9);
		assertEquals(0.7 * Layouts.preset(typed, DATA.layout("TOPA_1"), DATA) / mean, typed.layouts().get("TOPA_1").efficiency().value(), 1e-9);
		assertEquals(shown, typed.layouts().get("JASP_1").efficiency().tracked(), 1e-9);
		assertEquals(0.5, typed.layouts().get("PERI_2").efficiency().value());
		assertEquals(Source.SET, typed.level().source());
		assertEquals(0.7 / mean, typed.level().value(), 1e-9);

		YourNumbers none = learn(List.of(new SessionSummary(1, skips(1, 12, 100_000))), Map.of());
		assertEquals(Layouts.preset(none, DATA.layout("PERI_2"), DATA), none.layouts().get("PERI_2").efficiency().value(), 1e-9);
		assertEquals(Source.START, none.level().source());
		assertEquals(1, none.level().value());
		assertEquals(Source.START, none.num(NumberId.STEP_CLOSE).source());
		assertEquals(0.875, none.get(NumberId.STEP_CLOSE));
		assertEquals(0.985, none.get(NumberId.STEP_MOVES));
		assertEquals((4 + 16 / 3.0) / 20, none.layouts().get("PERI_1").weight(), 1e-9);
		assertEquals(1.0, none.layouts().get("JADE_1").weight(), 1e-9);
		YourNumbers many = learn(List.of(new SessionSummary(1, skips(1, 30, 100_000))), Map.of());
		assertEquals((10 + 10 / 3.0) / 20, many.layouts().get("PERI_1").weight(), 1e-9);
		assertEquals(10 / 3.0 / 20, many.layouts().get("PERI_C").weight(), 1e-9);
		assertEquals(10, many.layouts().get("PERI_C").gemShafts());
	}

	private static YourNumbers learn(List<SessionSummary> sessions, Map<String, Double> typed, State state) {
		return input(sessions).values(LearnerTest::value).outside(100_000.0).typed(typed).state(state).glossy(1_000_000.0).learn();
	}

	@Test
	void pastShaftsAgainstTheGuide() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 3; i++) entries.add(mined(i * 1_000_000L, i, 0.15 + 0.01 * i));
		entries.add(EntryBuilder.entry().sessionId(1).enteredAt(9_000_000L).shaftId("PERI_1").durationMillis(30_000).build());
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of());
		ShaftModel.Guide guide = ShaftModel.run(numbers, ShaftModelTest.PRICES, null, DATA);
		Function<JournalEntry, ShaftValue> made = e -> ShaftValues.of(new Line(Part.MINED, "Jasper", 1, 10_000_000.0),
				new Line(Part.OTHER, "Coal", 1, 500_000.0), new Line(Part.CORPSES, "Loot", 1, 9_000_000.0));
		PastShafts.Check check = PastShafts.check(entries, made, guide, numbers, DATA);
		assertEquals(3, check.lines().size());
		PastShafts.Line newest = check.lines().getFirst();
		assertEquals(2, newest.looted());
		assertEquals(guide.row("JASP", "1").lapis().get(2).coins(), newest.predicted(), 1e-6);
		assertEquals(10_500_000, newest.made(), 1e-6);
		assertEquals(10_500_000 / newest.predicted() - 1, newest.off(), 1e-9);
		assertEquals(check.lines().get(1).off(), check.medianOff(), 1e-9);
		assertEquals(0, PastShafts.check(entries, made, null, numbers, DATA).lines().size());
		YourNumbers.Num gpb = numbers.num(NumberId.GEMS_PER_BLOCK);
		for (boolean pool : new boolean[] {true, false}) {
			YourNumbers cole = new YourNumbers(numbers.numbers(), numbers.spawnGem(),
					new YourNumbers.PerState(State.COLE, Map.of(NumberId.GEMS_PER_BLOCK, Map.of(State.COLE, new StateNum(gpb, List.of(), pool)))),
					numbers.layouts(), numbers.speed(), null);
			assertEquals(pool ? 3 : 0, PastShafts.check(entries, made, guide, cole, DATA).lines().size(), "pool " + pool);
		}
	}

	private static ShaftValue value(JournalEntry entry) {
		long glossy = entry.otherDrops().getOrDefault(ShaftValue.GLOSSY, 0L);
		return ShaftValues.of(new Line(Part.SCRAP, "Suspicious Scrap", 1, 760_000.0), new Line(Part.GLOSSY, ShaftValue.GLOSSY, glossy, glossy * 1_000_000.0));
	}

	private static JournalEntry fiesta(long at, long drops, Boolean on, Long flask, long glossy) {
		return EntryBuilder.from(mined(at, 0, 0)).gems(new GemYield("Jasper", drops, 0, 0, 0, 0)).fiesta(on, flask)
				.otherDrops(glossy == 0 ? Map.of() : Map.of(ShaftValue.GLOSSY, glossy)).build();
	}

	private static final long SHAFT = 760_000;

	@Test
	void eachFiestaStateFromItsOwnShafts() {
		List<JournalEntry> entries = List.of(fiesta(0, 110_000, false, 0L, 0), fiesta(1_000_000, 110_000, false, 0L, 0),
				fiesta(2_000_000, 165_000, true, SHAFT, 4));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of(), State.FLASK);
		assertEquals(150, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-6);
		assertEquals(Source.TRACKED, numbers.num(NumberId.GEMS_PER_BLOCK).source());
		assertEquals(1, numbers.num(NumberId.GEMS_PER_BLOCK).basis());
		Map<State, StateNum> gems = numbers.fiesta().of(NumberId.GEMS_PER_BLOCK);
		assertEquals(100, gems.get(State.NONE).num().value(), 1e-6);
		assertEquals(2, gems.get(State.NONE).num().basis());
		assertEquals(125, gems.get(State.COLE).num().value(), 1e-6);
		assertEquals(Source.CALCULATED, gems.get(State.COLE).num().source());
		assertEquals(List.of(State.NONE, State.FLASK), gems.get(State.COLE).from());
		double fromNone = 760_000 + 1_100 * 0.0018 * 2 * 1_000_000;
		assertEquals((760_000 + 4_000_000 + 2 * fromNone) / 3 / (760 / 60.0), numbers.get(NumberId.OTHER), 1e-6);
		Map<State, StateNum> other = numbers.fiesta().of(NumberId.OTHER);
		assertEquals(760_000 / (760 / 60.0), other.get(State.NONE).num().value(), 1e-6);
		assertEquals((760_000 + 1_100 * 0.0018 * 1_000_000) / (760 / 60.0), other.get(State.COLE).num().value(), 1e-6);
		YourNumbers cole = learn(List.of(new SessionSummary(1, entries)), Map.of(), State.COLE);
		assertEquals(125, cole.get(NumberId.GEMS_PER_BLOCK), 1e-6);
		assertEquals(true, cole.ownPace());
	}

	@Test
	void fiestaDropsInCoinsPerSpawnMoveByTheirChance() {
		long a = 1_000_000_000L;
		List<JournalEntry> cole = skips(a, 5, 100_000).stream().map(e -> EntryBuilder.from(e).fiesta(true, 0L).build()).toList();
		for (String drop : List.of("Glossy Gemstone", "Refined Mineral")) {
			List<MiningEntry> mining = perSpawn(cole, Map.of("Rough Jade Gemstone", 1L, drop, 1L));
			Map<State, StateNum> coins = perItem(List.of(session(a, cole).mining(mining).build()), Map.of());
			assertEquals(200_000, coins.get(State.COLE).num().value(), 1e-6);
			assertEquals(320_000, coins.get(State.FLASK).num().value(), 1e-6, drop);
			assertEquals(80_000, coins.get(State.NONE).num().value(), 1e-6, "only drops w/ fiesta");
		}
		Map<String, Double> perks = Map.of("refined_mind", 5.0, "glossy_fortune", 10.0);
		List<MiningEntry> both = perSpawn(cole, Map.of("Glossy Gemstone", 1L, "Refined Mineral", 1L));
		assertEquals(100_000 * (2.3 / 1.2 + 2.1 / 1.1),
				perItem(List.of(session(a, cole).mining(both).build()), perks).get(State.FLASK).num().value(), 1e-6);
	}

	private static List<MiningEntry> perSpawn(List<JournalEntry> entries, Map<String, Long> items) {
		return entries.stream().map(e -> new MiningEntry(1, e.sessionId(), e.enteredAt() - 5_000, items, false, Map.of())).toList();
	}

	private static Map<State, StateNum> perItem(List<SessionSummary> sessions, Map<String, Double> typed) {
		return input(sessions).outside(e -> e.items().values().stream().mapToLong(Long::longValue).sum() * 100_000.0).typed(typed).state(State.COLE)
				.learn().fiesta().of(NumberId.COINS_PER_SPAWN);
	}

	@Test
	void missedFlasksCountForNoState() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 3; i++) entries.add(procs(fiesta(i * 1_000_000L, 165_000, true, SHAFT, 0), 48));
		for (int i = 3; i < 6; i++) entries.add(procs(fiesta(i * 1_000_000L, 165_000, true, 0L, 0), 48));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of(), State.COLE);
		assertEquals(125, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-6);
		assertEquals(Source.CALCULATED, numbers.num(NumberId.GEMS_PER_BLOCK).source());
		assertEquals(3, numbers.fiesta().flasks().shafts().size());
	}

	private static JournalEntry procs(JournalEntry entry, long size) {
		return EntryBuilder.from(entry).pristineProcs(400).pristineItems(Map.of("Flawed Jasper Gemstone", 400 * size))
				.sacksAdded(Map.of("Flawed Jasper Gemstone", 400 * size)).build();
	}

	@Test
	void perkLevelsMoveOnlyTheGlossyWorkedOut() {
		List<JournalEntry> entries = List.of(fiesta(0, 1_100_000, false, 0L, 0), fiesta(1_000_000, 1_100_000, false, 0L, 0));
		Map<String, Double> perks = Map.of("refined_mind", 5.0, "glossy_fortune", 10.0);
		Map<State, StateNum> other = learn(List.of(new SessionSummary(1, entries)), perks, State.COLE).fiesta().of(NumberId.OTHER);
		assertEquals((760_000 + 1_100 * 0.0018 * 1.2 * 1_000_000) / (760 / 60.0), other.get(State.COLE).num().value(), 1e-6);
		assertEquals((760_000 + 1_100 * 0.0018 * 2.3 * 1_000_000) / (760 / 60.0), other.get(State.FLASK).num().value(), 1e-6);
		assertEquals(760_000 / (760 / 60.0), other.get(State.NONE).num().value(), 1e-6);
		List<JournalEntry> own = new ArrayList<>(entries);
		own.add(fiesta(2_000_000, 1_650_000, true, SHAFT, 4));
		YourNumbers flask = learn(List.of(new SessionSummary(1, own)), perks, State.FLASK);
		double fromNone = 760_000 + 1_100 * 0.0018 * 2.3 * 1_000_000;
		assertEquals((760_000 + 4_000_000 + 2 * fromNone) / 3 / (760 / 60.0), flask.get(NumberId.OTHER), 1e-6);
		assertEquals(Source.SET, flask.num(NumberId.REFINED_MIND).source());
		assertEquals(10, flask.get(NumberId.GLOSSY_FORTUNE));
		assertEquals(0, learn(List.of(), Map.of(), State.COLE).get(NumberId.REFINED_MIND));
		other = learn(List.of(new SessionSummary(1, entries)), Map.of("refined_mind", 7.0), State.COLE).fiesta().of(NumberId.OTHER);
		assertEquals((760_000 + 1_100 * 0.0018 * 1_000_000) / (760 / 60.0), other.get(State.COLE).num().value(), 1e-6);
	}

	@Test
	void shaftsFromBeforeTheFiestaWasSavedAreAPool() {
		List<JournalEntry> old = List.of(fiesta(0, 110_000, null, null, 0), fiesta(1_000_000, 110_000, null, null, 0));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, old)), Map.of(), State.COLE);
		StateNum gems = numbers.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.COLE);
		assertEquals(100, gems.num().value(), 1e-6, "as it is, nobody knows what state they were");
		assertEquals(Source.TRACKED, gems.num().source());
		assertEquals(true, gems.pool());
		List<JournalEntry> both = new ArrayList<>(old);
		both.add(fiesta(2_000_000, 121_000, false, 0L, 0));
		numbers = learn(List.of(new SessionSummary(1, both)), Map.of(), State.COLE);
		assertEquals(110 * 1.25, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-6);
		assertEquals(Source.CALCULATED, numbers.num(NumberId.GEMS_PER_BLOCK).source());
		numbers = learn(List.of(new SessionSummary(1, both)), Map.of(), null);
		assertEquals(100, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-6);
		assertEquals(3, numbers.num(NumberId.GEMS_PER_BLOCK).basis());
	}

	@Test
	void aShaftWithHalfAFlaskCountsForNeitherState() {
		List<JournalEntry> entries = List.of(fiesta(0, 1_500_000, true, SHAFT / 2, 3));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of(), State.COLE);
		assertEquals(Source.START, numbers.num(NumberId.GEMS_PER_BLOCK).source());
		assertEquals(96 * 1.25, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(false, numbers.ownPace());
	}

	@Test
	void typedNumbersBelongToTheirState() {
		Map<String, Double> typed = Map.of("gems_per_block", 900.0, "other_cole", 300_000.0);
		YourNumbers none = learn(List.of(), typed, State.NONE);
		assertEquals(Source.SET, none.num(NumberId.GEMS_PER_BLOCK).source());
		assertEquals(900, none.get(NumberId.GEMS_PER_BLOCK));
		assertEquals(300_000, none.get(NumberId.OTHER));
		assertEquals(Source.CALCULATED, none.num(NumberId.OTHER).source());
		YourNumbers cole = learn(List.of(), typed, State.COLE);
		assertEquals(900 * 1.25, cole.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(Source.CALCULATED, cole.num(NumberId.GEMS_PER_BLOCK).source());
		assertEquals(Source.SET, cole.num(NumberId.OTHER).source());
		assertEquals(900, learn(List.of(), typed, null).get(NumberId.GEMS_PER_BLOCK));
	}

	@Test
	void coinsPerSpawnPerState() {
		long a = 1_000_000_000L;
		long b = 2_000_000_000L;
		List<JournalEntry> none = skips(a, 6, 100_000).stream().map(e -> EntryBuilder.from(e).fiesta(false, 0L).build()).toList();
		List<JournalEntry> cole = skips(b, 5, 100_000).stream().map(e -> EntryBuilder.from(e).fiesta(true, 0L).build()).toList();
		List<MiningEntry> noneMining = perSpawn(none.subList(0, 5), Map.of("Rough Jade Gemstone", 1L));
		List<MiningEntry> coleMining = new ArrayList<>();
		for (int i = 0; i < 2; i++) coleMining.addAll(perSpawn(cole, Map.of("Rough Jade Gemstone", 1L)));
		List<SessionSummary> sessions = List.of(session(b, cole).mining(coleMining).build(), session(a, none).mining(noneMining).build());
		YourNumbers numbers = learn(sessions, Map.of(), State.COLE);
		assertEquals(Source.TRACKED, numbers.num(NumberId.COINS_PER_SPAWN).source());
		assertEquals(200_000, numbers.num(NumberId.COINS_PER_SPAWN).tracked(), 1e-6);
		assertEquals((5 * 200_000 + 5 * 500_000.0 / 6 * 1.25) / 10, numbers.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(5, numbers.num(NumberId.COINS_PER_SPAWN).basis());
		Map<State, StateNum> coins = numbers.fiesta().of(NumberId.COINS_PER_SPAWN);
		assertEquals((5 * 500_000.0 / 6 + 5 * 200_000 / 1.25) / 10, coins.get(State.NONE).num().value(), 1e-6);
		assertEquals((240_000 + 500_000 / 6.0 * 1.5) / 2, coins.get(State.FLASK).num().value(), 1e-6);
		assertEquals(List.of(State.NONE, State.COLE), coins.get(State.FLASK).from());
		YourNumbers typed = learn(List.of(), Map.of("coins_per_spawn", 50_000.0, "coins_per_spawn_cole", 200_000.0), State.FLASK);
		assertEquals(240_000, typed.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(1_500_000.0 / 11, learn(sessions, Map.of(), null).get(NumberId.COINS_PER_SPAWN), 1e-6);
	}

	@Test
	void aTypedLostTicksIsIgnored() {
		MiningStats recorded = stats().millis(714_891).setup(39_675).blocks(1054).spread(180).block("green_stained_glass").boost(4.0, 140_490)
				.paused(55_500).boostBlocks(373).build();
		MiningStats made = stats().boostBlocks(400).build();
		List<JournalEntry> entries = new ArrayList<>();
		for (MiningStats stats : List.of(recorded, made, made)) {
			entries.add(EntryBuilder.from(mined(9_000_000L, 0, 0.15)).shaftId(stats == recorded ? "PERI_C" : "JASP_1").mining(stats).build());
		}
		YourNumbers plain = learn(List.of(new SessionSummary(1, entries)), Map.of());
		YourNumbers typed = learn(List.of(new SessionSummary(1, entries)), Map.of("lost_ticks", 2.5));
		for (NumberId id : NumberId.values()) assertEquals(plain.num(id), typed.num(id), id.key());
		assertEquals(plain.layouts(), typed.layouts());
	}

	@Test
	void everyGemYouSpawnOnGetsItsShareOfTheOdds() {
		List<JournalEntry> skips = skips(1_000_000_000L, 20, 100_000);
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < skips.size(); i++) {
			boolean onyx = i % 5 < 2;
			String type = i < 5 ? onyx ? "ONYX_1" : "PERI_1" : "RUBY_1";
			entries.add(EntryBuilder.from(skips.get(i)).spawnBlock(onyx ? "black_stained_glass" : "green_stained_glass").shaftId(type).build());
		}
		YourNumbers numbers = learn(List.of(new SessionSummary(1_000_000_000L, entries)), Map.of());
		double other = 0.75 / 16;
		assertEquals(0.6 * 0.25 + 0.4 * other, ShaftModel.typeChance(numbers, "PERI", DATA), 1e-9);
		assertEquals(0.4 * 0.25 + 0.6 * other, ShaftModel.typeChance(numbers, "ONYX", DATA), 1e-9);
		assertEquals(other, ShaftModel.typeChance(numbers, "RUBY", DATA), 1e-9);
	}

	@Test
	void spawnGemFromTheSavedSpawnBlock() {
		long session = 1_000_000_000L;
		List<JournalEntry> skips = skips(session, 14, 100_000);
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < skips.size(); i++) {
			String block = i < 9 ? (i % 2 == 0 ? "green_stained_glass" : "green_stained_glass_pane") : i < 12 ? "lime_stained_glass" : i == 12 ? "stone" : null;
			entries.add(EntryBuilder.from(skips.get(i)).spawnBlock(block).build());
		}
		List<MiningEntry> mining = List.of(new MiningEntry(1, session, session + 1, Map.of("Flawed Jade Gemstone", 1_000L), false, Map.of()));
		YourNumbers numbers = learn(List.of(session(session, entries).mining(mining).build()), Map.of());
		assertEquals("PERI", numbers.spawnGem());
		double rule = Learner.spawnRule(DATA);
		double hit = (5 + 8 * rule) / 20;
		assertEquals(hit, numbers.get(NumberId.SPAWN_GEM), 1e-9, "3 of 9 on Peridot and 2 of 3 on Jade");
		assertEquals(5.0 / 12, numbers.num(NumberId.SPAWN_GEM).tracked(), 1e-9);
		assertEquals(12, numbers.num(NumberId.SPAWN_GEM).basis());
		assertEquals(0.75 * hit + 0.25 * (1 - hit) / 16, ShaftModel.typeChance(numbers, "PERI", DATA), 1e-9);
		assertEquals(0.25 * hit + 0.75 * (1 - hit) / 16, ShaftModel.typeChance(numbers, "JADE", DATA), 1e-9);
		assertEquals((1 - hit) / 16, ShaftModel.typeChance(numbers, "RUBY", DATA), 1e-9);
		List<JournalEntry> few = new ArrayList<>(skips.subList(0, 6));
		for (int i = 6; i < 14; i++) few.add(entries.get(i));
		numbers = learn(List.of(session(session, few).mining(mining).build()), Map.of());
		assertEquals("JADE", numbers.spawnGem());
		assertEquals(3, numbers.num(NumberId.SPAWN_GEM).basis());
		assertEquals((2 + 17 * rule) / 20, numbers.get(NumberId.SPAWN_GEM), 1e-9);
		numbers = input(session(session, few).mining(mining).build()).outside(100_000.0).spawnGem("PERI").learn();
		assertEquals("PERI", numbers.spawnGem());
		assertEquals((1 + 17 * rule) / 20, numbers.get(NumberId.SPAWN_GEM), 1e-9);

		SessionSummary all = session(session, entries).mining(mining).build();
		numbers = input(all).outside(100_000.0).spawnGem("JADE").learn();
		assertEquals("JADE", numbers.spawnGem());
		assertEquals((2 + 17 * rule) / 20, numbers.get(NumberId.SPAWN_GEM), 1e-9);
		assertEquals(3, numbers.num(NumberId.SPAWN_GEM).basis());
		numbers = input(all).outside(100_000.0).spawnGem("PERI").learn();
		assertEquals("PERI", numbers.spawnGem());
		assertEquals((3 + 11 * rule) / 20, numbers.get(NumberId.SPAWN_GEM), 1e-9);
		numbers = input(all).outside(100_000.0).spawnGem("NOPE").learn();
		assertEquals("PERI", numbers.spawnGem());
		assertEquals(hit, numbers.get(NumberId.SPAWN_GEM), 1e-9);
	}

	private static Learner.Input picked(List<JournalEntry> entries, Map<String, Double> typed, String gem) {
		List<SessionSummary> sessions = entries.isEmpty() ? List.of() : List.of(new SessionSummary(1_000_000_000L, entries));
		return input(sessions).outside(100_000.0).typed(typed).spawnGem(gem).build();
	}

	private static List<JournalEntry> young(int n) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			out.add(EntryBuilder.entry().sessionId(1_000_000_000L).enteredAt(1_000_000_000L + i * 120_000L).durationMillis(10_000).searchMillis(100_000L)
					.shaftId("PERI_1").spawnBlock("green_stained_glass").corpses(List.of(new Corpse("Lapis", false))).extraCorpses(1).build());
		}
		return out;
	}

	@Test
	void theRuleIs750Of2350() {
		assertEquals(750.0 / 2350, Learner.spawnRule(DATA), 1e-12);
		assertEquals(0.75 * 0.5 + 0.25 * 0.25, Learner.mix(0.5, 3, 4, 0.25), 1e-12);
		assertEquals(0.9, Learner.mix(0.9, 60, 50, 0.3), 1e-12);
	}

	@Test
	void youngNumbersMixWithTheStartingValue() {
		double rule = Learner.spawnRule(DATA);
		int[] counts = {0, 1, 10, 15, 20, 30, 50, 100, 200};
		for (int n : counts) {
			YourNumbers numbers = Learner.learn(picked(young(n), Map.of(), "PERI"), DATA);
			Source expect = n == 0 ? Source.START : Source.TRACKED;
			assertEquals(expect, numbers.num(NumberId.EXTRA_CORPSE).source(), "extra " + n);
			assertEquals(n >= 30 ? 1 : (n + (30 - n) * 0.25) / 30, numbers.get(NumberId.EXTRA_CORPSE), 1e-9, "extra " + n);
			assertEquals(expect, numbers.num(NumberId.LAPIS_SHARE).source(), "lapis " + n);
			assertEquals(n >= 200 ? 1 : (n + (200 - n) * 0.5) / 200, numbers.get(NumberId.LAPIS_SHARE), 1e-9, "lapis " + n);
			assertEquals(expect, numbers.num(NumberId.SPAWN_GEM).source(), "spawn gem " + n);
			assertEquals(n >= 20 ? 1 : (n + (20 - n) * rule) / 20, numbers.get(NumberId.SPAWN_GEM), 1e-9, "spawn gem " + n);
			assertEquals(n > 0 && n < 30, numbers.num(NumberId.EXTRA_CORPSE).mixed() != null, "extra mix " + n);
			assertEquals(n > 0 && n < 200, numbers.num(NumberId.LAPIS_SHARE).mixed() != null, "lapis mix " + n);
			assertEquals(n > 0 && n < 20, numbers.num(NumberId.SPAWN_GEM).mixed() != null, "spawn gem mix " + n);
		}
		YourNumbers one = Learner.learn(picked(young(1), Map.of(), "PERI"), DATA);
		assertEquals(1.0, one.num(NumberId.EXTRA_CORPSE).tracked(), 1e-9);
		assertEquals(1, one.num(NumberId.EXTRA_CORPSE).basis());
		assertEquals(0.25, one.num(NumberId.EXTRA_CORPSE).mixed().start(), 1e-9);
		assertEquals(30, one.num(NumberId.EXTRA_CORPSE).mixed().full());
		assertEquals(rule, one.num(NumberId.SPAWN_GEM).mixed().start(), 1e-9);
		assertEquals("portals", one.num(NumberId.SPAWN_GEM).basisText());
		YourNumbers none = Learner.learn(picked(List.of(), Map.of(), "PERI"), DATA);
		assertEquals(Source.START, none.num(NumberId.SPAWN_GEM).source());
		assertEquals(rule, none.get(NumberId.SPAWN_GEM), 1e-9);
		YourNumbers unknown = learn(List.of(), Map.of());
		assertNull(unknown.spawnGem());
		assertEquals(DATA.start("spawn_gem"), unknown.get(NumberId.SPAWN_GEM), 1e-9);
	}

	@Test
	void aPickedGemDoesntBorrowOtherPortals() {
		YourNumbers numbers = Learner.learn(picked(young(12), Map.of(), "JADE"), DATA);
		assertEquals("JADE", numbers.spawnGem());
		assertEquals(Source.START, numbers.num(NumberId.SPAWN_GEM).source());
		assertEquals(Learner.spawnRule(DATA), numbers.get(NumberId.SPAWN_GEM), 1e-9);
	}

	@Test
	void theWayBackMixesWith40Seconds() {
		long session = 1_000_000_000L;
		for (int n : new int[] {0, 1, 5, 10, 12}) {
			List<JournalEntry> entries = new ArrayList<>();
			long at = session;
			for (int i = 0; i <= n; i++) {
				entries.add(EntryBuilder.from(mined(at, 0, 0.15)).sessionId(session).searchMillis(100_000L).build());
				at += 760_000 + 100_000 + 100_000;
			}
			YourNumbers numbers = learn(List.of(new SessionSummary(session, entries)), Map.of());
			assertEquals(40.0, DATA.start("back_mined"));
			assertEquals(n == 0 ? Source.START : Source.TRACKED, numbers.num(NumberId.BACK_MINED).source(), "gaps " + n);
			assertEquals(n >= 10 ? 100 : (n * 100 + (10 - n) * 40) / 10.0, numbers.get(NumberId.BACK_MINED), 1e-9, "gaps " + n);
		}
	}

	private static List<JournalEntry> skipsWithRest(long session, long... rests) {
		List<JournalEntry> entries = new ArrayList<>();
		long at = session;
		for (int i = 0; i <= rests.length; i++) {
			entries.add(EntryBuilder.entry().sessionId(session).enteredAt(at).durationMillis(10_000).searchMillis(100_000L).shaftId("JADE_1").build());
			if (i < rests.length) at += 100_000 + rests[i];
		}
		return entries;
	}

	private static double timePerSkip(long session, List<JournalEntry> entries, List<BreakEntry> breaks) {
		return learn(List.of(session(session, entries).breaks(breaks).build()), Map.of()).num(NumberId.NOT_MINING).tracked();
	}

	@Test
	void aPauseIsNotTimePerSkip() {
		long session = 1_000_000_000L;
		List<JournalEntry> entries = skipsWithRest(session, 30_000, 90_000, 30_000);
		long gap = entries.get(1).endedAt();
		assertEquals(50, timePerSkip(session, entries, List.of()), 1e-9);
		List<BreakEntry> pauses = List.of(new BreakEntry(BreakEntry.VERSION, session, gap, gap + 40_000, Pauses.SPAWN),
				new BreakEntry(BreakEntry.VERSION, session, gap + 20_000, gap + 60_000, Pauses.SPAWN));
		assertEquals(30, timePerSkip(session, entries, pauses), 1e-9);
		// a pause of 8 minutes isn't a gap that is too long either
		List<JournalEntry> parked = skipsWithRest(session, 30_000, 510_000, 30_000);
		pauses = List.of(new BreakEntry(BreakEntry.VERSION, session, gap, gap + 480_000, Pauses.SPAWN));
		assertEquals(30, timePerSkip(session, parked, pauses), 1e-9);
		pauses = List.of(new BreakEntry(BreakEntry.VERSION, session, gap, gap + 5_000, Pauses.MANUAL));
		assertEquals(30, timePerSkip(session, entries, pauses), 1e-9);
	}

	@Test
	void oneLongSkipCountsAsTwoMinutes() {
		long session = 1_000_000_000L;
		assertEquals((30 + 120 + 30) / 3.0, timePerSkip(session, skipsWithRest(session, 30_000, 400_000, 30_000), List.of()), 1e-9);
	}

	@Test
	void aPauseIsNotTheWayBack() {
		long session = 1_000_000_000L;
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i <= 3; i++) entries.add(EntryBuilder.from(mined(session + i * 960_000L, 0, 0.15)).sessionId(session).searchMillis(100_000L).build());
		List<BreakEntry> pauses = new ArrayList<>();
		for (int i = 0; i < 2; i++) pauses.add(new BreakEntry(BreakEntry.VERSION, session, entries.get(i).endedAt(), entries.get(i).endedAt() + 60_000, Pauses.SPAWN));
		assertEquals(40, learn(List.of(session(session, entries).breaks(pauses).build()), Map.of()).num(NumberId.BACK_MINED).tracked(), 1e-9);
	}

	@Test
	void extraLootRollStaysOwnFrom20() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 20; i++) {
			CorpseLoot loot = new CorpseLoot("Lapis", i < 5, List.of(), 0);
			entries.add(EntryBuilder.from(young(1).getFirst()).enteredAt(1_000_000_000L + i * 120_000L).corpses(List.of(new Corpse("Lapis", true)))
					.loots(List.of(loot)).build());
		}
		YourNumbers few = learn(List.of(new SessionSummary(1_000_000_000L, entries.subList(0, 19))), Map.of());
		assertEquals(Source.START, few.num(NumberId.EXTRA_ROLL).source());
		assertNull(few.num(NumberId.EXTRA_ROLL).mixed());
		YourNumbers twenty = learn(List.of(new SessionSummary(1_000_000_000L, entries)), Map.of());
		assertEquals(Source.TRACKED, twenty.num(NumberId.EXTRA_ROLL).source());
		assertEquals(0.25, twenty.get(NumberId.EXTRA_ROLL), 1e-9);
	}

	@Test
	void aTypedYoungNumberStillWins() {
		Map<String, Double> typed = Map.of(NumberId.EXTRA_CORPSE.key(), 0.1, NumberId.SPAWN_GEM.key(), 0.2, NumberId.LAPIS_SHARE.key(), 0.4,
				NumberId.BACK_MINED.key(), 30.0);
		YourNumbers numbers = Learner.learn(picked(young(15), typed, "PERI"), DATA);
		assertEquals(Source.SET, numbers.num(NumberId.EXTRA_CORPSE).source());
		assertEquals(0.1, numbers.get(NumberId.EXTRA_CORPSE), 1e-9);
		assertEquals(0.2, numbers.get(NumberId.SPAWN_GEM), 1e-9);
		assertEquals(0.4, numbers.get(NumberId.LAPIS_SHARE), 1e-9);
		assertEquals(30.0, numbers.get(NumberId.BACK_MINED), 1e-9);
		assertEquals(1.0, numbers.num(NumberId.EXTRA_CORPSE).tracked(), 1e-9);
		assertEquals((15 + 15 * 0.25) / 30, numbers.num(NumberId.EXTRA_CORPSE).mixed().value(numbers.num(NumberId.EXTRA_CORPSE)), 1e-9);
	}

	@Test
	void everyGemHasItsGlass() {
		assertEquals("PERI", DATA.gemOfBlock("green_stained_glass").code());
		assertEquals("SAPP", DATA.gemOfBlock("light_blue_stained_glass_pane").code());
		assertNull(DATA.gemOfBlock("infested_stone"));
		assertNull(DATA.gemOfBlock(null));
		for (GameData.Gem gem : DATA.gems()) {
			long blocks = List.of("magenta", "black", "green", "brown", "blue", "yellow", "orange", "light_blue", "purple", "lime", "white", "red")
					.stream().filter(colour -> DATA.gemOfBlock(colour + "_stained_glass") == gem).count();
			assertEquals(1, blocks, gem.name());
		}
	}

	@Test
	void badlySavedOldShaftsDontCount() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 3; i++) entries.add(mined(i * 1_000_000L, 0, 0.15));
		entries.add(EntryBuilder.from(mined(5_000_000L, 0, 0.15))
				.mining(stats().blocks(500).spread(300).ticks(10.8).blockTicks(null).build()).build());
		entries.add(EntryBuilder.from(mined(6_000_000L, 0, 0.15)).mining(stats().blocks(1_949).block("stone").ticks(7.7).boost(3.9, 140_000).blockTicks(7.7).build())
				.build());
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of());
		assertEquals(3, numbers.num(NumberId.EFFICIENCY).basis());
		assertEquals(0.1, numbers.get(NumberId.SPREAD), 1e-9);
		assertEquals(11, numbers.get(NumberId.TICKS_4000));
	}

	@Test
	void corpseOddsComeFromEveryShaft() {
		long recent = 2_000_000_000L;
		long old = 1_000_000_000L;
		List<JournalEntry> inRange = skips(recent, 12, 100_000);
		List<JournalEntry> all = new ArrayList<>();
		for (JournalEntry entry : skips(old, 20, 100_000)) {
			all.add(EntryBuilder.from(entry).corpses(List.of(new Corpse("Lapis", true), new Corpse("Lapis", false))).extraCorpses(0).build());
		}
		all.addAll(inRange);
		YourNumbers numbers = input(new SessionSummary(recent, inRange)).outside(100_000.0).allTime(all).learn();
		assertEquals(3.0 / 32, numbers.get(NumberId.EXTRA_CORPSE), 1e-9);
		assertEquals(32, numbers.num(NumberId.EXTRA_CORPSE).basis());
		assertNull(numbers.num(NumberId.EXTRA_CORPSE).mixed());
		assertEquals(0.6, numbers.get(NumberId.LAPIS_SHARE), 1e-9);
		assertEquals(52.0 / 64, numbers.num(NumberId.LAPIS_SHARE).tracked(), 1e-9);
		assertEquals(12, numbers.num(NumberId.SPAWN).basis());
	}

	@Test
	void miningNumbersFromTheNewestMinedShafts() {
		List<JournalEntry> old = new ArrayList<>();
		for (int i = 0; i < 6; i++) old.add(mined(i * 1_000_000L, 0, 0.15));
		for (int i = 6; i < 9; i++) old.add(mined(i * 1_000_000L, 0, 0.20));
		long later = 100_000_000L;
		List<JournalEntry> skips = skips(later, 8, 100_000);
		List<JournalEntry> all = new ArrayList<>(old);
		all.addAll(skips);
		List<SessionSummary> range = List.of(new SessionSummary(later, skips));
		YourNumbers ranged = input(range).outside(100_000.0).allTime(all).learn();
		assertEquals(Source.START, ranged.num(NumberId.TICKS_4000).source());
		YourNumbers newest = input(range).outside(100_000.0).allTime(all).minedShafts(5).learn();
		assertEquals(Source.TRACKED, newest.num(NumberId.FLAWED).source());
		assertEquals(0.20, newest.get(NumberId.FLAWED), 1e-5);
		assertEquals(5, newest.num(NumberId.FLAWED).basis());
		assertEquals(5, newest.num(NumberId.EFFICIENCY).basis());
		for (NumberId id : List.of(NumberId.FLAWED, NumberId.EFFICIENCY, NumberId.SETUP, NumberId.BOOST, NumberId.SPREAD, NumberId.BOOST_TICKS)) {
			assertEquals(newest.num(id).value(), ranged.num(id).value(), id.name());
			assertEquals(5, ranged.num(id).basis(), id.name());
			assertTrue(ranged.num(id).older(), id.name());
			assertFalse(newest.num(id).older(), id.name());
		}
		assertEquals(11, newest.get(NumberId.TICKS_4000));
		YourNumbers ten = input(range).outside(100_000.0).allTime(all).minedShafts(10).learn();
		assertEquals(0.15, ten.get(NumberId.FLAWED), 1e-5);
		assertEquals(9, ten.num(NumberId.FLAWED).basis());
		assertEquals(8, newest.num(NumberId.SPAWN).basis());
		assertEquals(Source.TRACKED, ranged.layouts().get("JASP_1").efficiency().source());
		assertEquals(Layouts.LAST_SHAFTS, ranged.layouts().get("JASP_1").efficiency().basis());
		assertEquals(Source.CALCULATED, ranged.layouts().get("PERI_1").efficiency().source());
	}

	@Test
	void aSimulatedRouteGrowsWithWhatYouBroke() {
		for (String exit : List.of("BYE", "DEATH")) {
			List<JournalEntry> crystals = List.of(EntryBuilder.from(leftEarly(0, 1_300, -60, exit)).shaftId("JASP_C").build());
			YourNumbers.Num route = learn(List.of(new SessionSummary(1, crystals)), Map.of()).layouts().get("JASP_C").route();
			assertEquals(1_300, route.value());
			assertEquals(Source.CALCULATED, route.source());
		}
		List<JournalEntry> fewer = List.of(EntryBuilder.from(leftEarly(0, 1_240, -60, "BYE")).shaftId("JASP_C").build());
		assertEquals(1250, learn(List.of(new SessionSummary(1, fewer)), Map.of()).layouts().get("JASP_C").route().value());
	}

	@Test
	void aLayoutKeepsItsNewestShafts() {
		List<JournalEntry> entries = new ArrayList<>();
		entries.add(EntryBuilder.from(mined(0, 0, 0.15))
				.mining(stats().blocks(1_200).build()).build());
		for (int i = 1; i <= 5; i++) entries.add(mined(i * 1_000_000L, 0, 0.15));
		YourNumbers numbers = learn(List.of(new SessionSummary(1, entries)), Map.of());
		YourNumbers.LayoutNum jasper = numbers.layouts().get("JASP_1");
		assertEquals(5, jasper.efficiency().basis());
		assertEquals(Efficiency.shown(entries.getLast().mining()), jasper.efficiency().value(), 1e-9);
		List<JournalEntry> early = new ArrayList<>();
		early.add(leftEarly(0, 2_000, -60, "BYE"));
		for (int i = 1; i <= 5; i++) early.add(leftEarly(i * 1_000_000L, 1_200 + i, -60, "BYE"));
		YourNumbers routes = learn(List.of(new SessionSummary(1, early)), Map.of());
		assertEquals(5, routes.layouts().get("JASP_1").route().basis());
		assertEquals(1_203, routes.layouts().get("JASP_1").route().value());
	}

	@Test
	void theWayBackAfterAMinedShaft() {
		long session = 1_000_000_000L;
		List<JournalEntry> entries = new ArrayList<>();
		long at = session;
		long[] back = {80_000, 60_000, 100_000, 1_200_000};
		for (int i = 0; i <= back.length; i++) {
			entries.add(EntryBuilder.from(mined(at, 0, 0.15)).sessionId(session).searchMillis(100_000L).build());
			if (i < back.length) at += 760_000 + back[i] + 100_000;
		}
		YourNumbers numbers = learn(List.of(new SessionSummary(session, entries)), Map.of());
		assertEquals((3 * 80 + 7 * 40) / 10.0, numbers.get(NumberId.BACK_MINED), 1e-9);
		assertEquals(80, numbers.num(NumberId.BACK_MINED).tracked(), 1e-9);
		assertEquals(3, numbers.num(NumberId.BACK_MINED).basis());
		long gapStart = entries.get(2).endedAt();
		List<BreakEntry> breaks = List.of(new BreakEntry(BreakEntry.VERSION, session, gapStart, gapStart + 130_000));
		numbers = learn(List.of(session(session, entries).breaks(breaks).build()), Map.of());
		assertEquals((2 * 70 + 8 * 40) / 10.0, numbers.get(NumberId.BACK_MINED), 1e-9);
		breaks = List.of(new BreakEntry(BreakEntry.VERSION, session, gapStart, gapStart + 90_000));
		numbers = learn(List.of(session(session, entries).breaks(breaks).build()), Map.of());
		assertEquals(80, numbers.num(NumberId.BACK_MINED).tracked(), 1e-9);
		breaks = List.of(new BreakEntry(BreakEntry.VERSION, session, session - 500_000, session - 100_000));
		numbers = learn(List.of(session(session, entries).breaks(breaks).build()), Map.of());
		assertEquals(80, numbers.num(NumberId.BACK_MINED).tracked(), 1e-9);
		numbers = learn(List.of(new SessionSummary(session, skips(session, 8, 100_000))), Map.of());
		assertEquals(Source.START, numbers.num(NumberId.BACK_MINED).source());
		assertEquals(40, numbers.get(NumberId.BACK_MINED));
	}

	private static JournalEntry ticksShaft(long at, String shaftId, String block, double ticks) {
		return EntryBuilder.from(mined(at, 0, 0.15, shaftId))
				.mining(stats().block(block).ticks(ticks).blockTicks(ticks).build()).build();
	}

	private static JournalEntry jasper(long at) {
		return ticksShaft(at, "JASP_1", "magenta_stained_glass", 11);
	}

	private static JournalEntry jade(long at, double ticks) {
		return ticksShaft(at, "JADE_1", "lime_stained_glass", ticks);
	}

	private static YourNumbers newest(List<JournalEntry> entries, Map<String, Double> typed) {
		return input(new SessionSummary(1, entries)).outside(100_000.0).typed(typed).allTime(entries).minedShafts(5).learn();
	}

	@Test
	void jasperAloneLeavesTopazAndBp7Open() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 5; i++) entries.add(jasper(i * 1_000_000L));
		YourNumbers numbers = newest(entries, Map.of());
		assertEquals(120_000 / 11.5, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 10.5, numbers.speed().high(), 1e-6);
		assertEquals(new YourNumbers.Open(9, 10), numbers.open(NumberId.TICKS_3500));
		assertEquals(10, numbers.get(NumberId.TICKS_3500));
		assertEquals(new YourNumbers.Open(8, 9), numbers.open(NumberId.TICKS_3000));
		assertEquals(8, numbers.get(NumberId.TICKS_3000));
		assertNull(numbers.open(NumberId.TICKS_2500));
		assertEquals(7, numbers.get(NumberId.TICKS_2500));
		assertNull(numbers.open(NumberId.TICKS_4000), "tracked");
	}

	@Test
	void jasperAndBp7KeepTopazSteady() {
		List<JournalEntry> bp9 = List.of(jasper(0), jasper(1_000_000L), jasper(2_000_000L), jade(3_000_000L, 8), jade(4_000_000L, 8));
		List<JournalEntry> bp7 = List.of(jasper(0), jasper(1_000_000L), jade(2_000_000L, 8), jade(3_000_000L, 8), jade(4_000_000L, 8));
		for (List<JournalEntry> entries : List.of(bp9, bp7)) {
			YourNumbers numbers = newest(entries, Map.of());
			assertEquals(90_000 / 8.5, numbers.speed().low(), 1e-6);
			assertEquals(120_000 / 10.5, numbers.speed().high(), 1e-6);
			assertEquals(Source.TRACKED, numbers.num(NumberId.TICKS_3000).source());
			assertEquals(new YourNumbers.Open(9, 10), numbers.open(NumberId.TICKS_3500));
			assertEquals(10, numbers.get(NumberId.TICKS_3500));
			assertEquals(7, numbers.get(NumberId.TICKS_2500));
			assertNull(numbers.open(NumberId.TICKS_2500));
		}
	}

	private static JournalEntry jasper(long at, double ticks) {
		return ticksShaft(at, "JASP_1", "magenta_stained_glass", ticks);
	}

	private static JournalEntry topaz(long at, double ticks) {
		return ticksShaft(at, "TOPA_1", "yellow_stained_glass", ticks);
	}

	private static YourNumbers inOrder(Map<String, Double> typed, JournalEntry... shafts) {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < shafts.length; i++) entries.add(EntryBuilder.from(shafts[i]).enteredAt(i * 1_000_000L).build());
		return newest(entries, typed);
	}

	private static final List<NumberId> TICKS = List.of(NumberId.TICKS_4000, NumberId.TICKS_3500, NumberId.TICKS_3000, NumberId.TICKS_2500);

	private static void assertSameTicks(YourNumbers expected, YourNumbers actual) {
		for (NumberId id : TICKS) {
			assertEquals(expected.get(id), actual.get(id), id.name());
			assertEquals(expected.num(id).source(), actual.num(id).source(), id.name());
		}
		assertEquals(expected.speed().low(), actual.speed().low(), 1e-9);
		assertEquals(expected.speed().high(), actual.speed().high(), 1e-9);
	}

	@Test
	void oneOddShaftMovesNothing() {
		YourNumbers calm = inOrder(Map.of(), topaz(0, 10), jasper(0), jasper(0), jasper(0), jasper(0));
		for (double odd : new double[] {15.5, 18, 6}) {
			YourNumbers numbers = inOrder(Map.of(), topaz(0, 10), jasper(0), jasper(0), jasper(0), jasper(0), jasper(0, odd));
			assertSameTicks(calm, numbers);
			assertEquals(4, numbers.num(NumberId.TICKS_4000).basis());
		}
		assertEquals(11, calm.get(NumberId.TICKS_4000));
		assertEquals(10, calm.get(NumberId.TICKS_3500));
		assertEquals(8, calm.get(NumberId.TICKS_3000));
		assertEquals(7, calm.get(NumberId.TICKS_2500));
		assertSameTicks(inOrder(Map.of(), jade(0, 9), jade(0, 9), jade(0, 9), jade(0, 9)),
				inOrder(Map.of(), jade(0, 9), jade(0, 9), jade(0, 9), jade(0, 9), jasper(0, 18)));
	}

	@Test
	void aNewSpeedNeedsThreeOfTheNewestFive() {
		YourNumbers two = inOrder(Map.of(), jasper(0), jasper(0), jasper(0), jasper(0, 8), jasper(0, 8));
		assertEquals(11, two.get(NumberId.TICKS_4000));
		assertEquals(8, two.get(NumberId.TICKS_3000));
		YourNumbers three = inOrder(Map.of(), jasper(0), jasper(0), jasper(0), jasper(0, 8), jasper(0, 8), jasper(0, 8));
		assertEquals(8, three.get(NumberId.TICKS_4000));
		assertEquals(3, three.num(NumberId.TICKS_4000).basis());
		assertEquals(6, three.get(NumberId.TICKS_3000));
		assertEquals(120_000 / 8.5, three.speed().low(), 1e-6);
		assertEquals(120_000 / 7.5, three.speed().high(), 1e-6);
	}

	@Test
	void asManyOnBothSpeedsTakesTheNewest() {
		YourNumbers numbers = inOrder(Map.of(), jasper(0), jasper(0), jasper(0, 8), jasper(0, 8));
		assertEquals(8, numbers.get(NumberId.TICKS_4000));
		numbers = inOrder(Map.of(), jasper(0, 8), jasper(0, 8), jasper(0), jasper(0));
		assertEquals(11, numbers.get(NumberId.TICKS_4000));
		numbers = inOrder(Map.of(), jasper(0, 8), jasper(0, 8), jasper(0), jasper(0), jasper(0, 18));
		assertEquals(11, numbers.get(NumberId.TICKS_4000));
	}

	@Test
	void aStrengthThatOnlyDisagreesIsCalculated() {
		YourNumbers numbers = inOrder(Map.of(), jasper(0), jasper(0), jade(0, 6));
		assertEquals(120_000 / 11.5, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 10.5, numbers.speed().high(), 1e-6);
		assertEquals(Source.TRACKED, numbers.num(NumberId.TICKS_4000).source());
		assertEquals(Source.CALCULATED, numbers.num(NumberId.TICKS_3000).source());
		assertEquals(8, numbers.get(NumberId.TICKS_3000));
		assertEquals(new YourNumbers.Open(8, 9), numbers.open(NumberId.TICKS_3000));
	}

	@Test
	void aTypedCountStaysWhateverTheShaftsSay() {
		YourNumbers numbers = inOrder(Map.of("ticks_4000", 11.0), topaz(0, 10), jasper(0), jasper(0), jasper(0), jasper(0, 18));
		assertEquals(Source.SET, numbers.num(NumberId.TICKS_4000).source());
		assertEquals(11, numbers.get(NumberId.TICKS_4000));
		assertEquals(11, numbers.num(NumberId.TICKS_4000).tracked());
		assertEquals(8, numbers.get(NumberId.TICKS_3000));
	}

	@Test
	void countsNextToEachOtherAgree() {
		YourNumbers numbers = inOrder(Map.of(), jade(0, 8), jade(0, 9), jade(0, 9), jasper(0, 6), jasper(0, 6));
		assertEquals(9, numbers.get(NumberId.TICKS_3000));
		assertEquals(3, numbers.num(NumberId.TICKS_3000).basis());
		assertEquals(Source.CALCULATED, numbers.num(NumberId.TICKS_4000).source());
		assertEquals(12, numbers.get(NumberId.TICKS_4000));
	}

	@Test
	void topazAndRubyMeetingAtOneSpeedBothStay() {
		YourNumbers numbers = inOrder(Map.of(), ticksShaft(0, "RUBY_1", "red_stained_glass", 7), topaz(0, 11));
		assertEquals(11, numbers.get(NumberId.TICKS_3500));
		assertEquals(Source.TRACKED, numbers.num(NumberId.TICKS_3500).source());
		assertEquals(7, numbers.get(NumberId.TICKS_2500));
		assertEquals(Source.TRACKED, numbers.num(NumberId.TICKS_2500).source());
		assertEquals(10_000, numbers.speed().low(), 1e-6);
		assertEquals(10_000, numbers.speed().high(), 1e-6);
		assertEquals(12, numbers.get(NumberId.TICKS_4000));
		assertNull(numbers.open(NumberId.TICKS_4000));
	}

	@Test
	void oneSharedSpeedInAnyOrder() {
		JournalEntry seven = ticksShaft(0, "RUBY_1", "red_stained_glass", 7);
		JournalEntry nine = ticksShaft(0, "RUBY_1", "red_stained_glass", 9);
		JournalEntry topaz = topaz(0, 11);
		YourNumbers first = inOrder(Map.of(), topaz, topaz, topaz, seven, nine);
		assertEquals(10_000, first.speed().num().value(), 1e-6);
		assertEquals(12, first.get(NumberId.TICKS_4000));
		assertEquals(9, first.get(NumberId.TICKS_3000));
		for (List<JournalEntry> order : List.of(List.of(seven, nine, topaz, topaz, topaz), List.of(nine, topaz, seven, topaz, topaz), List.of(topaz, topaz, topaz, nine, seven))) {
			assertSameTicks(first, inOrder(Map.of(), order.toArray(JournalEntry[]::new)));
		}
	}

	@Test
	void anOlderStrengthStaysWhileItFits() {
		List<JournalEntry> entries = new ArrayList<>();
		entries.add(jade(0, 8));
		for (int i = 1; i <= 5; i++) entries.add(jasper(i * 1_000_000L));
		YourNumbers numbers = newest(entries, Map.of());
		assertEquals(Source.TRACKED, numbers.num(NumberId.TICKS_3000).source());
		assertEquals(1, numbers.num(NumberId.TICKS_3000).basis());
		assertEquals(90_000 / 8.5, numbers.speed().low(), 1e-6);
		entries.set(0, jade(0, 6));
		numbers = newest(entries, Map.of());
		assertEquals(Source.CALCULATED, numbers.num(NumberId.TICKS_3000).source());
		assertEquals(new YourNumbers.Open(8, 9), numbers.open(NumberId.TICKS_3000));
		assertEquals(120_000 / 11.5, numbers.speed().low(), 1e-6);
	}

	@Test
	void aTypedCountNarrowsTheRange() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 5; i++) entries.add(jasper(i * 1_000_000L));
		YourNumbers numbers = newest(entries, Map.of("ticks_3000", 8.0));
		assertEquals(Source.SET, numbers.num(NumberId.TICKS_3000).source());
		assertEquals(90_000 / 8.5, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 10.5, numbers.speed().high(), 1e-6);
		assertEquals(new YourNumbers.Open(9, 10), numbers.open(NumberId.TICKS_3500));
		assertNull(numbers.open(NumberId.TICKS_3000), "typed");
	}

	@Test
	void aMiddleBetweenCountsCoversBoth() {
		YourNumbers numbers = newest(List.of(ticksShaft(0, "JASP_1", "magenta_stained_glass", 10.5)), Map.of());
		assertEquals(120_000 / 11.5, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 9.5, numbers.speed().high(), 1e-6);
	}

	private static JournalEntry exactJasper(long at, double exact) {
		return EntryBuilder.from(jasper(at)).mining(stats().ticks(11.0).blockTicks(11.0).exact(exact).build()).build();
	}

	private static YourNumbers fractional(List<JournalEntry> entries) {
		return input(new SessionSummary(1, entries)).outside(100_000.0).allTime(entries).minedShafts(5).fractionalTicks().learn();
	}

	@Test
	void exactTicksSetTheSpeedOnlyWithFractionalTicks() {
		List<JournalEntry> entries = List.of(exactJasper(0, 10.6), exactJasper(1_000_000L, 10.6));
		YourNumbers whole = newest(entries, Map.of());
		assertEquals(11, whole.get(NumberId.TICKS_4000));
		assertEquals(10, whole.get(NumberId.TICKS_3500));
		assertSameTicks(newest(List.of(jasper(0), jasper(1_000_000L)), Map.of()), whole);

		YourNumbers exact = fractional(entries);
		assertEquals(10.6, exact.get(NumberId.TICKS_4000));
		assertEquals(120_000 / 10.85, exact.speed().low(), 1e-6);
		assertEquals(120_000 / 10.35, exact.speed().high(), 1e-6);
		double speed = exact.speed().num().value();
		assertEquals(9, exact.get(NumberId.TICKS_3500), "9.3 rounds down");
		assertEquals(75_000 / speed, exact.get(NumberId.TICKS_2500), 0.01, "6.6 is 6.6");
		assertTrue(exact.data().fractionalTicks());
		assertFalse(whole.data().fractionalTicks());
	}

	@Test
	void olderWholeCountsStillTeachWithFractionalTicks() {
		YourNumbers numbers = fractional(List.of(jasper(0), jasper(1_000_000L)));
		assertEquals(11, numbers.get(NumberId.TICKS_4000));
		assertEquals(120_000 / 11.5, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 10.5, numbers.speed().high(), 1e-6);
		assertEquals("9 to 10", numbers.open(NumberId.TICKS_3500).text());
		assertEquals(105_000 / numbers.speed().num().value(), numbers.get(NumberId.TICKS_3500), 1e-9);
	}

	@Test
	void anOlderShaftCantPullTheSpeedOutsideWhatTheNewestAgreeOn() {
		JournalEntry before = topaz(0, 10);
		List<JournalEntry> entries = List.of(before, jasper(1_000_000L), jasper(2_000_000L), jasper(3_000_000L), exactJasper(4_000_000L, 10.5),
				exactJasper(5_000_000L, 10.5));
		YourNumbers numbers = fractional(entries);
		assertEquals(120_000 / 10.75, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 10.5, numbers.speed().high(), 1e-6);
		assertEquals(Source.CALCULATED, numbers.num(NumberId.TICKS_3500).source());
		assertEquals(9, numbers.get(NumberId.TICKS_3500));
		assertEquals(10, newest(entries, Map.of()).get(NumberId.TICKS_3500), "whole ticks still take the older Topaz");
	}

	@Test
	void oneExactShaftAloneDoesNotNarrowTheSpeed() {
		YourNumbers numbers = fractional(List.of(topaz(0, 10), jasper(1_000_000L), jasper(2_000_000L), jasper(3_000_000L), jasper(4_000_000L),
				exactJasper(5_000_000L, 10.5)));
		assertEquals(120_000 / 11.5, numbers.speed().low(), 1e-6);
		assertEquals(105_000 / 9.5, numbers.speed().high(), 1e-6);
		assertEquals(10, numbers.get(NumberId.TICKS_3500));
	}

	@Test
	void aFasterWholeCountBacksTheExactOne() {
		YourNumbers numbers = fractional(List.of(topaz(0, 10), jasper(1_000_000L), jasper(2_000_000L), jasper(3_000_000L), exactJasper(4_000_000L, 10.5),
				jasper(5_000_000L, 10)));
		assertEquals(120_000 / 10.75, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 10.5, numbers.speed().high(), 1e-6);
	}

	@Test
	void typedTicksReplaceTheMeasuredOnesInTheSpeed() {
		List<JournalEntry> entries = List.of(ticksShaft(0, "RUBY_1", "red_stained_glass", 7), jasper(1_000_000L));
		YourNumbers numbers = input(new SessionSummary(1, entries)).outside(100_000.0).typed(Map.of("ticks_4000", 12.0)).allTime(entries).minedShafts(5)
				.fractionalTicks().learn();
		assertEquals(75_000 / 7.5, numbers.speed().low(), 1e-6);
		assertEquals(120_000 / 11.5, numbers.speed().high(), 1e-6);
	}

	@Test
	void countsThatOnlyTouchStillCoverBoth() {
		YourNumbers numbers = fractional(List.of(jasper(0, 10), jasper(1_000_000L, 11)));
		assertTrue(numbers.speed().low() < numbers.speed().high());
	}

	@Test
	void theChecksLookAtTheShaftsTheNumbersCameFrom() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 5; i++) entries.add(EntryBuilder.from(jasper(i * 1_000_000L)).mining(stats().ticks(11.0).blockTicks(11.0).noBoost().build()).build());
		// 98% on whole ticks, over 100% and left out on exact ones
		entries.add(EntryBuilder.from(jasper(5_000_000L)).mining(stats().millis(306_000).paused(0).blocks(600).ticks(10.0).blockTicks(10.0).noBoost().exact(10.5).build()).build());
		LearnerInputBuilder input = input(new SessionSummary(1, entries)).outside(100_000.0).allTime(entries).minedShafts(5);
		JournalEntry oldest = entries.getFirst();
		assertFalse(new Redraw(input.build(), CalculatorSettings.KeyLoot.WIKI, false, null).mined().contains(oldest));
		assertTrue(new Redraw(input.fractionalTicks().build(), CalculatorSettings.KeyLoot.WIKI, false, null).mined().contains(oldest));
	}

	// ticks and efficiency come from the same shafts, so the pace on a gem you mined can't depend on the setting
	@Test
	void theMeasuredPaceIsTheSameEitherWay() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			entries.add(EntryBuilder.from(jasper(i * 1_000_000L)).mining(stats().ticks(11.0).blockTicks(11.0).noBoost().exact(10.6).build()).build());
		}
		YourNumbers whole = newest(entries, Map.of());
		YourNumbers exact = fractional(entries);
		assertNotEquals(whole.get(NumberId.EFFICIENCY), exact.get(NumberId.EFFICIENCY));
		assertEquals(whole.get(NumberId.EFFICIENCY) / whole.get(NumberId.TICKS_4000), exact.get(NumberId.EFFICIENCY) / exact.get(NumberId.TICKS_4000), 1e-9);
	}

	@Test
	void fourTicksHasNoTop() {
		YourNumbers numbers = newest(List.of(ticksShaft(0, "RUBY_1", "red_stained_glass", 4)), Map.of());
		assertEquals(75_000 / 4.5, numbers.speed().low(), 1e-6);
		assertEquals(Double.POSITIVE_INFINITY, numbers.speed().high());
		assertEquals(75_000 / 4.0, numbers.speed().num().value(), 1e-6);
		assertEquals(new YourNumbers.Open(4, 7), numbers.open(NumberId.TICKS_4000));
	}

	@Test
	void typedWinsAndKeepsTheTracked() {
		List<SessionSummary> sessions = List.of(new SessionSummary(1_000_000_000L, skips(1_000_000_000L, 6, 90_000)));
		YourNumbers numbers = learn(sessions, Map.of("spawn", 75.0, "ticks_3000", 6.0));
		assertEquals(Source.SET, numbers.num(NumberId.SPAWN).source());
		assertEquals(75, numbers.get(NumberId.SPAWN));
		assertEquals(90, numbers.num(NumberId.SPAWN).tracked());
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
		assertEquals(1_500_000, NumberId.COINS_PER_SPAWN.parse("1,500,000"), 1e-6);
		assertEquals(1_500_000, NumberId.COINS_PER_SPAWN.parse("1,5m"), 1e-6);
		assertEquals(1_500_000, NumberId.COINS_PER_SPAWN.parse("1,500k"), 1e-6);
		assertEquals(10.5, NumberId.TICKS_4000.parse("10,5"), 1e-9);
		assertEquals(0.645, NumberId.EFFICIENCY.parse("64,5%"), 1e-9);
		assertNull(NumberId.TICKS_4000.parse("1,5,2"));
		assertNull(NumberId.TICKS_4000.parse("1,5.2"));
		assertNull(NumberId.COINS_PER_SPAWN.parse("1e300"));
		assertNull(NumberId.TICKS_4000.parse("1000"));
		assertNull(NumberId.TICKS_4000.parse("5d"));
		assertNull(NumberId.SPAWN.parse("2e1"));
		assertNull(NumberId.SPAWN.parse("1:0x1p3"));
		assertNull(NumberId.COINS_PER_SPAWN.parse("5fk"));
		assertEquals("12:50", NumberId.FREEZE.format(770));
		assertEquals("1m 44s", NumberId.SPAWN.format(104));
	}

	private static MiningEntry tunnelLine(JournalEntry before, long coins, int blocks, long minedMillis) {
		return new MiningEntry(1, before.sessionId(), before.enteredAt() - 5_000, coins == 0 ? Map.of("Hard Stone", 900L) : Map.of(COINS, coins), false, Map.of(),
				blocks, 0, null, minedMillis, 0L, null, null, null);
	}

	private static YourNumbers spawnsWith(MiningEntry odd, List<JournalEntry> spawns) {
		List<MiningEntry> mining = new ArrayList<>();
		for (JournalEntry spawn : spawns.subList(0, 5)) mining.add(tunnelLine(spawn, 800_000, 150, 100_000));
		mining.add(odd);
		return input(List.of(session(1_000_000_000L, spawns).mining(mining).build())).outside(e -> (double) e.items().getOrDefault(COINS, 0L)).learn();
	}

	@Test
	void aSpawnWithAFullSackTeachesNothing() {
		List<JournalEntry> spawns = skips(1_000_000_000L, 6, 100_000);
		YourNumbers numbers = spawnsWith(tunnelLine(spawns.get(5), 0, 150, 100_000), spawns);
		assertEquals(800_000, numbers.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(5, numbers.num(NumberId.COINS_PER_SPAWN).basis());
		assertEquals(5, numbers.num(NumberId.SPAWN).basis());
	}

	@Test
	void aSpawnAfterASkippedPortalTeachesNothing() {
		List<JournalEntry> spawns = skips(1_000_000_000L, 6, 100_000);
		YourNumbers numbers = spawnsWith(tunnelLine(spawns.get(5), 2_400_000, 450, 300_000), spawns);
		assertEquals(800_000, numbers.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(5, numbers.num(NumberId.SPAWN).basis());
	}

	@Test
	void aShaftWithoutACorpseListSaysNothingAboutExtraCorpses() {
		List<JournalEntry> entries = new ArrayList<>(skips(1_000_000_000L, 40, 100_000));
		double before = learn(List.of(new SessionSummary(1_000_000_000L, entries)), Map.of()).get(NumberId.EXTRA_CORPSE);
		entries.add(EntryBuilder.entry().sessionId(1_000_000_000L).enteredAt(1_900_000_000L).durationMillis(3_000).shaftId("JADE_1").build());
		assertEquals(before, learn(List.of(new SessionSummary(1_000_000_000L, entries)), Map.of()).get(NumberId.EXTRA_CORPSE), 1e-9);
	}
}
