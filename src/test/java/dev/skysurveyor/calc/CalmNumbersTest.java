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
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;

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
		return Learner.learn(new Learner.Input(List.of(new SessionSummary(1, range)), CalmNumbersTest::value, e -> null, typed, patchStart,
				TextPatterns.defaults(), state, 1_000_000.0, all, newest), DATA);
	}

	private static YourNumbers newest(List<JournalEntry> all, State state) {
		return learn(all, all, state, 5, Map.of(), 0);
	}

	private static ShaftValue value(JournalEntry entry) {
		return new ShaftValue(List.of(new Line(Part.SCRAP, "Suspicious Scrap", 1, entry.otherDrops().getOrDefault("Suspicious Scrap", 0L) * 1.0)), List.of());
	}

	private static MiningStats mining(int blocks, long setup, Double boostTicks) {
		return new MiningStats(700_000, setup, blocks, 100, "magenta_stained_glass", 11.0, boostTicks, 140_000, 0, 11.0);
	}

	private static JournalEntry shaft(int at, Boolean fiesta, long gems, long scrap) {
		return EntryBuilder.entry().sessionId(1).enteredAt(at * STEP).shaftId("JASP_1").durationMillis(760_000).corpses(List.of())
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
		assertNull(cole.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.COLE).from());
	}

	@Test
	void aShaftThatCantTeachTakesNoPlace() {
		List<JournalEntry> all = new ArrayList<>(shafts(0, 5, null, 100, 600_000));
		for (int i = 5; i < 10; i++) {
			all.add(EntryBuilder.from(shaft(i, null, 100, 600_000)).durationMillis(1).gems(new GemYield("Jasper", 1, 9, 0, 0, 0))
					.mining(new MiningStats(700_000, -1, 1_000, -1, "magenta_stained_glass", 1.0, null, 900_000, 0, 11.0)).build());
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
					.mining(new MiningStats(700_000, 60_000, 1_000, 100, "orange_stained_glass", 8.0, 6.0, 140_000, 0, 8.0)).build());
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
			assertEquals(n < 5 ? new YourNumbers.Mixed(125, 5) : null, gems.mixed());
			assertEquals(n < 5 ? State.NONE : null, numbers.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.COLE).from());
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
	void oneSlowShaftMovesNoOtherLayoutFar() {
		double preset = Layouts.preset(newest(List.of(shaft(0, null, 100, 0)), null), DATA.layout("JASP_1"), DATA);
		double full = preset * (140_000 / 50.0 / 4 + 560_000 / 50.0 / 11);
		List<JournalEntry> all = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			all.add(EntryBuilder.from(shaft(i, null, 100, 0)).mining(mining((int) Math.round(i == 0 ? full / 2 : full), 60_000, 4.0)).build());
			YourNumbers numbers = newest(all, null);
			int n = i + 1;
			double own = i == 0 ? 0.5 : i == 1 ? 0.75 : 1;
			assertEquals((n * own + (5 - n)) / 5, numbers.level().value(), 1e-3, "shafts " + n);
			assertEquals(n < 5, numbers.level().mixed() != null);
			YourNumbers.LayoutNum unseen = numbers.layouts().get("PERI_1");
			assertTrue(unseen.efficiency().value() >= 0.899 * unseen.preset(), "shafts " + n);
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
		YourNumbers numbers = Learner.learn(new Learner.Input(List.of(new SessionSummary(1, entries, tunnel, List.of())), e -> null, outside, Map.of(), 0,
				TextPatterns.defaults(), state, null), DATA);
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
			assertEquals(n > 20 ? 0 : 750_000 / 20.0, now - before, 1e-6, "spawns " + n);
			assertEquals(n < Learner.MIN_SPAWNS ? Source.CALCULATED : Source.TRACKED, cole.num().source(), "spawns " + n);
			assertEquals(n, cole.num().basis());
			assertEquals(2_000_000, cole.num().tracked(), 1e-6);
			assertEquals(n < 20 ? State.NONE : null, cole.from());
			assertEquals(n < 20, cole.num().mixed() != null);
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
		assertEquals(150, gems.get(State.FLASK).num().value(), 1e-9);
		assertNull(gems.get(State.FLASK).num().mixed());
	}
}
