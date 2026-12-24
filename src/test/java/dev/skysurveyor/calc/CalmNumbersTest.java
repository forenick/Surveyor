package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.calc.YourNumbers.StateNum;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.money.ShaftValues;

import static dev.skysurveyor.calc.LearnerInputBuilder.input;
import static dev.skysurveyor.journal.SessionBuilder.session;
import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalmNumbersTest {
	private static final GameData DATA = GameData.defaults();
	private static final long STEP = 1_000_000;
	private static final double MINUTES = 760 / 60.0;

	private static YourNumbers learn(List<JournalEntry> range, List<JournalEntry> all, State state, int newest, Map<String, Double> typed, long patchStart) {
		return input(new SessionSummary(1, range)).values(CalmNumbersTest::value).typed(typed).patchStart(patchStart).state(state).glossy(1_000_000.0)
				.allTime(all).minedShafts(newest).learn();
	}

	private static YourNumbers newest(List<JournalEntry> all, State state) {
		return learn(all, all, state, 5, Map.of(), 0);
	}

	private static ShaftValue value(JournalEntry entry) {
		return ShaftValues.of(new Line(Part.SCRAP, "Suspicious Scrap", 1, entry.otherDrops().getOrDefault("Suspicious Scrap", 0L) * 1.0),
				new Line(Part.GLOSSY, ShaftValue.GLOSSY, 1, entry.otherDrops().getOrDefault(ShaftValue.GLOSSY, 0L) * 1_000_000.0),
				new Line(Part.OTHER, FiestaScale.MINERAL, 1, entry.otherDrops().getOrDefault(FiestaScale.MINERAL, 0L) * 100_000.0));
	}

	private static MiningStats mining(int blocks, long setup, Double boostTicks) {
		return stats().setup(setup).blocks(blocks).boost(boostTicks, 140_000).build();
	}

	private static JournalEntry shaft(int at, Boolean fiesta, long gems, long scrap) {
		return EntryBuilder.mined(at * STEP).corpses(List.of())
				.gems(new GemYield("Jasper", gems * 1_100, 0, 0, 0, 0)).mining(mining(1_000, 60_000, 4.0)).fiesta(fiesta, 0L)
				.otherDrops(Map.of("Suspicious Scrap", scrap)).build();
	}

	private static List<JournalEntry> shafts(int from, int count, Boolean fiesta, long gems, long scrap) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 0; i < count; i++) out.add(shaft(from + i, fiesta, gems, scrap));
		return out;
	}

	@Test
	void aFiestaTakesNoNormalShafts() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 20, false, 100, 600_000));
		all.addAll(shafts(20, 4, true, 125, 900_000));
		all.add(shaft(24, false, 110, 700_000));
		YourNumbers none = newest(all, State.NONE);
		for (NumberId id : List.of(NumberId.GEMS_PER_BLOCK, NumberId.OTHER)) {
			assertEquals(5, none.num(id).basis(), id.name());
			assertEquals(Source.TRACKED, none.num(id).source(), id.name());
			assertNull(none.num(id).mixed(), id.name());
		}
		assertEquals(100, none.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(600_000 / MINUTES, none.get(NumberId.OTHER), 1e-6);
		assertEquals(4, newest(all, State.COLE).num(NumberId.GEMS_PER_BLOCK).basis());
	}

	@Test
	void aStateKeepsItsOwnNumberWhenItsShaftsGetOld() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 5, true, 140, 900_000));
		all.addAll(shafts(5, 9, false, 100, 600_000));
		YourNumbers cole = newest(all, State.COLE);
		assertEquals(140, cole.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(900_000 / MINUTES, cole.get(NumberId.OTHER), 1e-6);
		assertEquals(Source.TRACKED, cole.num(NumberId.GEMS_PER_BLOCK).source());
		assertEquals(List.of(), cole.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.COLE).from());
	}

	@Test
	void aShaftThatCantTeachTakesNoPlace() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 5, null, 100, 600_000));
		for (int i = 5; i < 10; i++) {
			all.add(EntryBuilder.from(shaft(i, null, 100, 600_000)).durationMillis(1).gems(new GemYield("Jasper", 1, 9, 0, 0, 0))
					.mining(stats().setup(-1).spread(-1).ticks(1.0).boost(null, 900_000).build()).build());
		}
		YourNumbers numbers = newest(all, null);
		YourNumbers good = newest(all.subList(0, 5), null);
		for (NumberId id : List.of(NumberId.EFFICIENCY, NumberId.SETUP, NumberId.BOOST, NumberId.SPREAD, NumberId.GEMS_PER_BLOCK, NumberId.OTHER,
				NumberId.BOOST_TICKS)) {
			assertEquals(good.num(id), numbers.num(id), id.name());
			assertEquals(5, numbers.num(id).basis(), id.name());
		}
		assertEquals(good.level().basis(), numbers.level().basis());
		assertFalse(numbers.num(NumberId.GEMS_PER_BLOCK).leftOut());
	}

	@Test
	void ticksInBoostNeedJasperSinceThePatch() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 3, null, 100, 0));
		all.set(0, EntryBuilder.from(all.getFirst()).mining(mining(1_000, 60_000, 9.0)).build());
		for (int i = 3; i < 9; i++) {
			all.add(EntryBuilder.from(shaft(i, null, 100, 0)).shaftId("AMBE_1").gems(new GemYield("Amber", 110_000, 0, 0, 0, 0))
					.mining(stats().block("orange_stained_glass").ticks(8.0).boost(6.0, 140_000).blockTicks(8.0).build()).build());
		}
		Num ticks = learn(all, all, null, 5, Map.of(), STEP).num(NumberId.BOOST_TICKS);
		assertEquals(4, ticks.value());
		assertEquals(2, ticks.basis());
		assertEquals(Source.START, learn(all, all, null, 5, Map.of(), 4 * STEP).num(NumberId.BOOST_TICKS).source());
	}

	@Test
	void aRangeWithNoShaftTakesTheNewestOlderOnes() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 7, true, 140, 900_000));
		all.addAll(shafts(7, 2, false, 100, 600_000));
		List<JournalEntry> range = all.subList(7, 9);
		YourNumbers cole = learn(range, all, State.COLE, 0, Map.of(), 0);
		assertEquals(140, cole.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(5, cole.num(NumberId.GEMS_PER_BLOCK).basis());
		assertTrue(cole.num(NumberId.GEMS_PER_BLOCK).older());
		assertEquals(2, cole.num(NumberId.EFFICIENCY).basis());
		assertFalse(cole.num(NumberId.EFFICIENCY).older());
		YourNumbers none = learn(range, all, State.NONE, 0, Map.of(), 0);
		assertFalse(none.num(NumberId.GEMS_PER_BLOCK).older());
		assertEquals(2, none.num(NumberId.GEMS_PER_BLOCK).basis());
		YourNumbers wide = learn(all, all, State.COLE, 0, Map.of(), 0);
		assertEquals(7, wide.num(NumberId.GEMS_PER_BLOCK).basis());
	}

	@Test
	void aYoungStateMixesWithTheScaledOne() {
		List<JournalEntry> normal = shafts(0, 5, false, 100, 600_000);
		for (int n = 1; n <= 6; n++) {
			List<JournalEntry> all = new ArrayList<>(normal);
			all.addAll(shafts(5, n, true, 200, 600_000));
			YourNumbers numbers = newest(all, State.COLE);
			Num gems = numbers.num(NumberId.GEMS_PER_BLOCK);
			int own = Math.min(n, 5);
			assertEquals((own * 200 + (5 - own) * 125) / 5.0, gems.value(), 1e-9, "shafts " + n);
			assertEquals(Source.TRACKED, gems.source());
			assertEquals(200, gems.tracked(), 1e-9);
			assertEquals(n < 5 ? new YourNumbers.Mixed(125, 5 - n, 5) : null, gems.mixed());
			assertEquals(n < 5 ? List.of(State.NONE) : List.of(), numbers.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.COLE).from());
			double scaled = (600_000 + 1_100 * 0.0018 * 1_000_000) / MINUTES;
			assertEquals((own * 600_000 / MINUTES + (5 - own) * scaled) / 5, numbers.get(NumberId.OTHER), 1e-6, "shafts " + n);
			assertTrue(numbers.ownPace());
		}
	}

	@Test
	void aTypedStateShowsTheMixUnderIt() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 5, false, 100, 0));
		all.add(shaft(5, true, 200, 0));
		Num gems = learn(all, all, State.COLE, 5, Map.of("gems_per_block_cole", 160.0), 0).num(NumberId.GEMS_PER_BLOCK);
		assertEquals(Source.SET, gems.source());
		assertEquals(160, gems.value());
		assertEquals(140, gems.mixed().value(gems), 1e-9);
	}

	@Test
	void withoutAnotherStateTheFirstShaftCountsInFull() {
		for (Boolean fiesta : new Boolean[] {false, null}) {
			YourNumbers numbers = newest(List.of(shaft(0, fiesta, 60, 300_000)), State.NONE);
			assertEquals(60, numbers.get(NumberId.GEMS_PER_BLOCK), 1e-9);
			assertEquals(300_000 / MINUTES, numbers.get(NumberId.OTHER), 1e-6);
			assertNull(numbers.num(NumberId.GEMS_PER_BLOCK).mixed());
			assertNull(numbers.num(NumberId.OTHER).mixed());
		}
	}

	@Test
	void theLevelIsYourOwnFromTheFirstShaft() {
		double preset = Layouts.preset(newest(List.of(shaft(0, null, 100, 0)), null), DATA.layout("JASP_1"), DATA);
		double full = preset * (140_000 / 50.0 / 4 + 560_000 / 50.0 / 11);
		List<JournalEntry> all = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			all.add(EntryBuilder.from(shaft(i, null, 100, 0)).mining(mining((int) Math.round(i == 0 ? full / 2 : full), 60_000, 4.0)).build());
			YourNumbers numbers = newest(all, null);
			assertEquals(i == 0 ? 0.5 : i == 1 ? 0.75 : 1, numbers.level().value(), 1e-3, "shafts " + (i + 1));
			assertEquals(i + 1, numbers.level().basis());
			assertNull(numbers.level().mixed());
			YourNumbers.LayoutNum unseen = numbers.layouts().get("PERI_1");
			assertEquals(numbers.level().value() * unseen.preset(), unseen.efficiency().value(), 1e-9);
		}
	}

	private static List<JournalEntry> skips(int from, int count, Boolean fiesta) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			out.add(EntryBuilder.entry().sessionId(1).enteredAt((from + i) * 120_000L).durationMillis(10_000).searchMillis(100_000L).shaftId("JADE_1")
					.fiesta(fiesta, 0L).build());
		}
		return out;
	}

	private static StateNum coins(List<JournalEntry> entries, State state) {
		List<MiningEntry> tunnel = entries.stream().map(e -> new MiningEntry(1, 1, e.enteredAt() - 5_000, Map.of("Rough Jade Gemstone", e.fiesta() ? 2L : 1L),
				false, Map.of())).toList();
		Function<MiningEntry, Double> outside = e -> e.items().get("Rough Jade Gemstone") * 1_000_000.0;
		YourNumbers numbers = input(session(1, entries).mining(tunnel).build()).outside(outside).state(state).learn();
		assertEquals(numbers.num(NumberId.COINS_PER_SPAWN).source() != Source.START, numbers.ownSpawns());
		return numbers.fiesta().of(NumberId.COINS_PER_SPAWN).get(state);
	}

	@Test
	void coinsPerSpawnOfAStateMoveInSmallSteps() {
		List<JournalEntry> normal = skips(1, 20, false);
		double before = coins(normal, State.COLE).num().value();
		assertEquals(1_250_000, before, 1e-6);
		for (int n = 1; n <= 22; n++) {
			List<JournalEntry> all = new ArrayList<>(normal);
			all.addAll(skips(21, n, true));
			StateNum cole = coins(all, State.COLE);
			double now = cole.num().value();
			assertEquals(n > 10 ? 0 : 750_000 / 10.0, now - before, 1e-6, "spawns " + n);
			assertEquals(n < Learner.MIN_SPAWNS ? Source.CALCULATED : Source.TRACKED, cole.num().source(), "spawns " + n);
			assertEquals(n, cole.num().basis());
			assertEquals(2_000_000, cole.num().tracked(), 1e-6);
			assertEquals(n < 10 ? List.of(State.NONE) : List.of(), cole.from());
			assertEquals(n < 10, cole.num().mixed() != null);
			assertEquals(1_000_000, coins(all, State.NONE).num().value(), 1e-6);
			before = now;
		}
	}

	@Test
	void coinsPerSpawnWithoutAnotherStateStartAtFive() {
		for (int n = 1; n <= 6; n++) {
			Num coins = coins(skips(1, n, true), State.COLE).num();
			assertEquals(n < Learner.MIN_SPAWNS ? Source.START : Source.TRACKED, coins.source(), "spawns " + n);
			if (n >= Learner.MIN_SPAWNS) assertEquals(2_000_000, coins.value(), 1e-6);
			assertNull(coins.mixed());
			assertNull(coins.rejected());
		}
	}

	@Test
	void timePerSkipMixesUntilTen() {
		double start = DATA.start(NumberId.NOT_MINING.key());
		for (int n = 0; n <= 12; n++) {
			Num skip = newest(slowSkips(n), null).num(NumberId.NOT_MINING);
			assertEquals(n == 0 ? Source.START : Source.TRACKED, skip.source(), "gaps " + n);
			assertEquals(n >= 10 ? 60 : (n * 60 + (10 - n) * start) / 10, skip.value(), 1e-9, "gaps " + n);
			assertEquals(n > 0 && n < 10, skip.mixed() != null, "gaps " + n);
		}
	}

	private static List<JournalEntry> slowSkips(int gaps) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 0; i <= gaps; i++) {
			out.add(EntryBuilder.entry().sessionId(1).enteredAt(i * 160_000L).durationMillis(10_000).searchMillis(100_000L).shaftId("JADE_1").build());
		}
		return out;
	}

	@Test
	void layoutOddsMoveFromEvenToCounted() {
		double before = 0.5;
		for (int n = 0; n <= 25; n++) {
			List<JournalEntry> all = new ArrayList<>();
			for (int i = 0; i < n; i++) all.add(EntryBuilder.entry().sessionId(1).enteredAt(i * STEP).durationMillis(10_000).shaftId("JASP_1").build());
			Map<String, YourNumbers.LayoutNum> layouts = newest(all, null).layouts();
			double here = layouts.get("JASP_1").weight();
			assertEquals(n >= 20 ? 1 : (n + (20 - n) * 0.5) / 20, here, 1e-9, "shafts " + n);
			assertEquals(1 - here, layouts.get("JASP_C").weight(), 1e-9, "shafts " + n);
			assertTrue(here - before < 0.026, "shafts " + n);
			before = here;
		}
	}

	@Test
	void aDonorStaysAsItIs() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 5, false, 100, 600_000));
		all.add(shaft(5, true, 200, 600_000));
		Map<State, StateNum> gems = newest(all, State.COLE).fiesta().of(NumberId.GEMS_PER_BLOCK);
		assertEquals(100, gems.get(State.NONE).num().value(), 1e-9);
		assertNotNull(gems.get(State.COLE).num().mixed());
		assertEquals((5 * 150 + 200 * 1.2) / 6, gems.get(State.FLASK).num().value(), 1e-9);
		assertNull(gems.get(State.FLASK).num().mixed());
	}

	private static List<JournalEntry> spawns(int from, int count, State state, long coins) {
		return skips(from, count, state != State.NONE).stream().map(e -> EntryBuilder.from(e).fiesta(state != State.NONE, state == State.FLASK ? 10_000L : 0L)
				.otherDrops(Map.of("coins", coins)).build()).toList();
	}

	private static StateNum flaskCoins(int none, int cole, int flask) {
		List<JournalEntry> all = new ArrayList<>(spawns(1, none, State.NONE, 1_600_000));
		all.addAll(spawns(1 + none, cole, State.COLE, 3_200_000));
		all.addAll(spawns(1 + none + cole, flask, State.FLASK, 1_400_000));
		List<MiningEntry> tunnel = all.stream().map(e -> new MiningEntry(1, 1, e.enteredAt() - 5_000, Map.of("Rough Jade Gemstone", e.otherDrops().get("coins")),
				false, Map.of())).toList();
		return input(session(1, all).mining(tunnel).build()).outside(e -> e.items().get("Rough Jade Gemstone") * 1.0).state(State.FLASK).learn()
				.fiesta().of(NumberId.COINS_PER_SPAWN).get(State.FLASK);
	}

	@Test
	void aThinDonorMovesNothingAtItsFifthSpawn() {
		double before = flaskCoins(11, 0, 0).num().value();
		assertEquals(2_400_000, before, 1e-6);
		double lastStep = Double.MAX_VALUE;
		for (int cole = 1; cole <= 6; cole++) {
			StateNum flask = flaskCoins(11, cole, 0);
			assertEquals((11 * 2_400_000.0 + cole * 3_840_000.0) / (11 + cole), flask.num().value(), 1e-6, "Cole spawns " + cole);
			assertEquals(11 + cole, flask.num().basis());
			assertEquals(List.of(State.NONE, State.COLE), flask.from());
			double step = flask.num().value() - before;
			assertTrue(step > 0 && step < lastStep, "Cole spawns " + cole);
			before = flask.num().value();
			lastStep = step;
		}
	}

	@Test
	void ownSpawnsTakeOverFromThinDonorsByTen() {
		double scaled = (11 * 2_400_000.0 + 5 * 3_840_000.0) / 16;
		double before = flaskCoins(11, 5, 0).num().value();
		assertEquals(scaled, before, 1e-6);
		for (int own = 1; own <= 12; own++) {
			StateNum flask = flaskCoins(11, 5, own);
			double now = flask.num().value();
			assertEquals(own > 10 ? 0 : (scaled - 1_400_000) / 10, before - now, 1e-6, "spawns " + own);
			assertEquals(own < Learner.MIN_SPAWNS ? Source.CALCULATED : Source.TRACKED, flask.num().source(), "spawns " + own);
			if (own >= 10) assertEquals(1_400_000, now, 1e-6);
			before = now;
		}
	}

	@Test
	void fourSpawnsOfAnotherStateAreNotEnough() {
		assertEquals(Source.START, flaskCoins(4, 0, 0).num().source());
		assertEquals(2_880_000, flaskCoins(4, 2, 0).num().value(), 1e-6);
		Num own = flaskCoins(4, 0, 5).num();
		assertEquals(Source.TRACKED, own.source());
		assertEquals((5 * 1_400_000 + 4 * 2_400_000) / 9.0, own.value(), 1e-6);
	}

	@Test
	void ownAndOtherSpawnsReachFiveTogether() {
		assertEquals(Source.START, flaskCoins(3, 0, 1).num().source());
		assertEquals(Source.START, flaskCoins(0, 0, 4).num().source());
		StateNum one = flaskCoins(1, 0, 4);
		assertEquals(Source.CALCULATED, one.num().source());
		assertEquals((4 * 1_400_000 + 2_400_000) / 5.0, one.num().value(), 1e-6);
		assertEquals(4, one.num().basis());
		assertEquals(List.of(State.NONE), one.from());
		assertEquals((4 * 1_400_000 + 3 * 2_400_000) / 7.0, flaskCoins(3, 0, 4).num().value(), 1e-6);
	}

	@Test
	void twoDonorsWeighByTheirShafts() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 3, false, 100, 0));
		all.addAll(shafts(3, 2, true, 150, 0));
		StateNum flask = newest(all, State.FLASK).fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.FLASK);
		assertEquals((3 * 150 + 2 * 180) / 5.0, flask.num().value(), 1e-9);
		assertEquals(5, flask.num().basis());
		assertEquals(Source.CALCULATED, flask.num().source());
		assertEquals("No Fiesta and Fiesta", flask.fromText());
	}

	@Test
	void aDonorCountsOnlyForWhatItHas() {
		for (int none = 1; none <= 6; none++) {
			List<JournalEntry> all = new ArrayList<>(shafts(0, none, false, 100, 0));
			all.addAll(shafts(none, 2, true, 200, 0));
			Num cole = newest(all, State.COLE).num(NumberId.GEMS_PER_BLOCK);
			int counts = Math.min(none, 3);
			assertEquals(new YourNumbers.Mixed(125, counts, 5), cole.mixed());
			assertEquals((2 * 200 + counts * 125) / (2.0 + counts), cole.value(), 1e-9, "shafts " + none);
			assertEquals(cole.value(), cole.mixed().value(cole), 1e-9);
		}
	}

	@Test
	void aTypedDonorIsUsedAlone() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 2, false, 100, 0));
		all.add(shaft(2, true, 200, 0));
		Map<State, StateNum> gems = learn(all, all, State.COLE, 5, Map.of("gems_per_block", 120.0), 0).fiesta().of(NumberId.GEMS_PER_BLOCK);
		assertEquals(180, gems.get(State.FLASK).num().value(), 1e-9);
		assertEquals(List.of(State.NONE), gems.get(State.FLASK).from());
		assertEquals((200 + 4 * 150) / 5.0, gems.get(State.COLE).num().value(), 1e-9);
		assertEquals(Source.SET, gems.get(State.NONE).num().source());
		assertEquals(120, gems.get(State.NONE).num().value());
	}

	private static JournalEntry flaskShaft(int at, long scrap, long glossy, long mineral) {
		return EntryBuilder.from(shaft(at, true, 150, scrap)).fiesta(true, 760_000L)
				.otherDrops(Map.of("Suspicious Scrap", scrap, ShaftValue.GLOSSY, glossy, FiestaScale.MINERAL, mineral)).build();
	}

	private static List<JournalEntry> flaskShafts(int... glossy) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 0; i < glossy.length; i++) out.add(flaskShaft(i, 600_000, glossy[i], 0));
		return out;
	}

	@Test
	void fiestaDropsAreAnAverageInAnyOrder() {
		double five = (600_000 + 4_000_000 / 5.0) / MINUTES;
		for (int[] order : new int[][] {{0, 0, 3, 0, 1}, {3, 1, 0, 0, 0}, {0, 0, 0, 1, 3}, {1, 0, 3, 0, 0}}) {
			Num other = newest(flaskShafts(order), State.FLASK).num(NumberId.OTHER);
			assertEquals(five, other.value(), 1e-6);
			assertEquals(5, other.basis());
			assertEquals(Source.TRACKED, other.source());
		}
		YourNumbers numbers = newest(flaskShafts(0, 0, 3, 0, 1, 6), State.FLASK);
		assertEquals(five + (6_000_000 - 800_000) / 6.0 / MINUTES, numbers.get(NumberId.OTHER), 1e-6);
		assertEquals(5, numbers.num(NumberId.OTHER).basis());
		assertEquals(6, numbers.fiesta().drops(NumberId.OTHER).shafts());
	}

	@Test
	void theRestStaysTheMiddleAndRefinedMineralsGoInTheAverage() {
		List<JournalEntry> all = new ArrayList<>();
		long[] scrap = {100_000, 900_000, 200_000, 300_000, 5_000_000};
		for (int i = 0; i < scrap.length; i++) all.add(flaskShaft(i, scrap[i], 0, i == 4 ? 10 : 0));
		YourNumbers numbers = newest(all, State.FLASK);
		YourNumbers.FiestaDrops drops = numbers.fiesta().drops(NumberId.OTHER);
		assertEquals(300_000 / MINUTES, drops.rest(), 1e-6);
		assertEquals(1_000_000 / 5.0 / 1_100, drops.perBlock(), 1e-9);
		assertEquals(1_100 / MINUTES, drops.blocksPerMinute(), 1e-9);
		assertEquals(drops.total(), numbers.get(NumberId.OTHER), 1e-6);
	}

	@Test
	void aShaftThatFailsTheChecksStaysOutOfTheAverage() {
		List<JournalEntry> all = flaskShafts(0, 0, 3, 0, 1, 50);
		all.set(5, EntryBuilder.from(all.get(5)).durationMillis(1).build());
		assertEquals(newest(all.subList(0, 5), State.FLASK).num(NumberId.OTHER), newest(all, State.FLASK).num(NumberId.OTHER));
	}

	@Test
	void noFiestaKeepsTheMiddleOfEverything() {
		List<JournalEntry> all = new ArrayList<>();
		for (long scrap : new long[] {100_000, 900_000, 200_000, 300_000, 5_000_000}) all.add(shaft(all.size(), false, 100, scrap));
		YourNumbers numbers = newest(all, State.NONE);
		assertEquals(300_000 / MINUTES, numbers.get(NumberId.OTHER), 1e-6);
		assertNull(numbers.fiesta().drops(NumberId.OTHER));
	}

	@Test
	void fiestaDropsMixWithTheGamesRate() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 5, false, 100, 600_000));
		all.add(flaskShaft(5, 600_000, 3, 0));
		YourNumbers numbers = newest(all, State.FLASK);
		double game = (600_000 + 1_100 * 0.0018 * 2 * 1_000_000) / MINUTES;
		assertEquals((3_600_000 / MINUTES + 4 * game) / 5, numbers.get(NumberId.OTHER), 1e-6);
		assertEquals(3_600_000 / MINUTES, numbers.fiesta().drops(NumberId.OTHER).total(), 1e-6);
		assertNull(learn(all, all, State.FLASK, 5, Map.of("other_flask", 1.0), 0).fiesta().drops(NumberId.OTHER));
	}

	private static Num drawn(int times) {
		List<JournalEntry> entries = skips(1, 3, true);
		List<MiningEntry> tunnel = entries.stream().map(e -> new MiningEntry(1, 1, e.enteredAt() - 5_000, Map.of("Rough Jade Gemstone", 1L), false, Map.of())).toList();
		SessionSummary session = session(1, entries).mining(tunnel).build();
		return input(Collections.nCopies(times, session)).outside(1_000_000.0).state(State.COLE).learn().num(NumberId.COINS_PER_SPAWN);
	}

	@Test
	void aSessionDrawnTwiceCountsTwice() {
		assertEquals(Source.START, drawn(1).source());
		assertEquals(Source.TRACKED, drawn(2).source());
		assertEquals(6, drawn(2).basis());
		assertEquals(1_000_000, drawn(2).value(), 1e-6);
	}

	@Test
	void refinedMineralsStayInTheFiesta() {
		List<JournalEntry> all = new ArrayList<>(List.of(shaft(0, false, 100, 600_000)));
		for (int i = 1; i <= 4; i++) all.add(flaskShaft(i, 600_000, 0, i == 1 ? 8 : 0));
		YourNumbers none = newest(all, State.NONE);
		assertEquals(600_000 / MINUTES, none.get(NumberId.OTHER), 1e-6);
		assertEquals(600_000 / MINUTES, none.num(NumberId.OTHER).mixed().start(), 1e-6);
		double game = 1_100 * DATA.value("glossy_per_power") * DATA.gem("JASP").breakingPower() * 1_000_000;
		Num cole = newest(all.subList(1, 5), State.COLE).num(NumberId.OTHER);
		assertEquals((600_000 + 800_000 / 4.0 + game) / MINUTES, cole.value(), 1e-6);
		assertEquals((600_000 + game) / MINUTES, newest(all.subList(0, 1), State.COLE).get(NumberId.OTHER), 1e-6);
	}
}
