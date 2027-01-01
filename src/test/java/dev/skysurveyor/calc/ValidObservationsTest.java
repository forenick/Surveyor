package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Rejected;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.CorpseValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.money.ShaftValues;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.settings.MoneySettings;

import static dev.skysurveyor.journal.SessionBuilder.session;
import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidObservationsTest {
	private static final GameData DATA = GameData.defaults();

	private static Learner.Input input(List<JournalEntry> entries, List<MiningEntry> mining, Function<JournalEntry, ShaftValue> values,
			Function<MiningEntry, Double> outside, State state, Map<String, Double> typed) {
		return LearnerInputBuilder.input(session(1, entries).mining(mining).build()).values(values).outside(outside).typed(typed).state(state).build();
	}

	private static YourNumbers learn(List<JournalEntry> entries, Map<String, Double> typed) {
		return Learner.learn(input(entries, List.of(), e -> null, e -> null, null, typed), DATA);
	}

	private static YourNumbers learn(JournalEntry... entries) {
		return learn(List.of(entries), Map.of());
	}

	private static void assertSameNumber(NumberId id, YourNumbers without, YourNumbers with) {
		assertEquals(Source.TRACKED, without.num(id).source(), id.name());
		assertEquals(without.num(id), with.num(id), id.name());
	}

	private static JournalEntry mined(long at, MiningStats mining, double pristine, String shaftId) {
		long flawed = Math.round(1_000_000 * pristine);
		return EntryBuilder.mined(at).shaftId(shaftId).corpses(List.of())
				.gems(new GemYield("Jasper", 1_000_000 - flawed, flawed, 0, 0, 0)).mining(mining).build();
	}

	private static JournalEntry mined(long at, MiningStats mining) {
		return mined(at, mining, 0.15, "JASP_1");
	}

	private static MiningStats mining(int blocks, int spread, double ticks, double blockTicks, long boostMillis) {
		return stats().blocks(blocks).spread(spread).ticks(ticks).boost(4.0, boostMillis).blockTicks(blockTicks).build();
	}

	private static final MiningStats NORMAL = mining(1_000, 100, 11, 11, 140_000);

	@Test
	void zeroBlockTicksTeachNoTicks() {
		JournalEntry good = mined(0, NORMAL);
		JournalEntry bad = mined(1_000_000, mining(1_000, 100, 11, 0, 140_000));
		assertTrue(Learner.mined(bad));
		YourNumbers with = learn(good, bad);
		assertSameNumber(NumberId.TICKS_4000, learn(good), with);
		assertEquals(learn(good).speed().num(), with.speed().num());
		assertEquals(2, with.num(NumberId.EFFICIENCY).basis());
		assertEquals(Source.CALCULATED, with.num(NumberId.TICKS_3500).source());
		assertEquals(Source.START, learn(bad).num(NumberId.TICKS_4000).source());
	}

	@Test
	void ticksUnderTheMinimumTeachNoEfficiency() {
		JournalEntry good = mined(0, NORMAL);
		YourNumbers with = learn(good, mined(1_000_000, mining(1_000, 100, 1, 11, 140_000)));
		assertSameNumber(NumberId.EFFICIENCY, learn(good), with);
		assertEquals(learn(good).layouts().get("JASP_1").efficiency(), with.layouts().get("JASP_1").efficiency());
		assertEquals(learn(good).level(), with.level());
		assertEquals(2, with.num(NumberId.TICKS_4000).basis());
	}

	@Test
	void anImpossibleDurationTeachesNoOtherDrops() {
		ShaftValue value = ShaftValues.of(new Line(Part.OTHER, "Suspicious Scrap", 1, 700_000.0));
		JournalEntry good = mined(0, NORMAL);
		for (long millis : new long[] {1, 0, -5}) {
			JournalEntry bad = EntryBuilder.from(mined(1_000_000, NORMAL)).durationMillis(millis).build();
			YourNumbers without = Learner.learn(input(List.of(good), List.of(), e -> value, e -> null, null, Map.of()), DATA);
			YourNumbers with = Learner.learn(input(List.of(good, bad), List.of(), e -> value, e -> null, null, Map.of()), DATA);
			assertSameNumber(NumberId.OTHER, without, with);
			assertEquals(2, with.num(NumberId.GEMS_PER_BLOCK).basis());
		}
	}

	@Test
	void boostOverTheMiningTimeTeachesNoBoost() {
		JournalEntry good = mined(0, NORMAL);
		for (long boost : new long[] {900_000, -1}) {
			YourNumbers with = learn(good, mined(1_000_000, mining(1_000, 100, 11, 11, boost)));
			assertSameNumber(NumberId.BOOST, learn(good), with);
			assertSameNumber(NumberId.EFFICIENCY, learn(good), with);
			assertEquals(2, with.num(NumberId.TICKS_4000).basis());
		}
	}

	@Test
	void negativeSpreadTeachesNoBlocks() {
		JournalEntry good = mined(0, NORMAL);
		YourNumbers with = learn(good, mined(1_000_000, mining(1_000, -500, 11, 11, 140_000)));
		assertSameNumber(NumberId.SPREAD, learn(good), with);
		assertSameNumber(NumberId.GEMS_PER_BLOCK, learn(good), with);
		assertEquals(2, with.num(NumberId.EFFICIENCY).basis());
	}

	@Test
	void brokenGemCountsTeachNoPristine() {
		JournalEntry good = mined(0, NORMAL);
		JournalEntry bad = EntryBuilder.from(mined(1_000_000, NORMAL)).gems(new GemYield("Jasper", -500_000, 800_000, 0, 0, 0)).build();
		assertTrue(bad.flawedShare() > 1);
		assertSameNumber(NumberId.FLAWED, learn(good), learn(good, bad));
		assertSameNumber(NumberId.GEMS_PER_BLOCK, learn(good), learn(good, bad));
		assertEquals(Source.START, learn(bad).num(NumberId.FLAWED).source());
	}

	private static JournalEntry skip(long at, Long search, Boolean fiesta) {
		return EntryBuilder.entry().sessionId(1).enteredAt(at).durationMillis(10_000).searchMillis(search).shaftId("JADE_1").fiesta(fiesta, null).build();
	}

	private static List<JournalEntry> skips(int count, Boolean fiesta) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 1; i <= count; i++) out.add(skip(i * 120_000L, 80_000L + i * 1_000, fiesta));
		return out;
	}

	private static List<MiningEntry> tunnel(List<JournalEntry> entries) {
		return entries.stream().map(e -> new MiningEntry(1, 1, e.enteredAt() - 5_000, Map.of("Rough Jade Gemstone", e.enteredAt()), false, Map.of())).toList();
	}

	private static double coins(MiningEntry entry) {
		return entry.items().get("Rough Jade Gemstone");
	}

	@Test
	void aNegativeSearchIsNoSpawn() {
		List<JournalEntry> good = skips(6, null);
		List<JournalEntry> all = new ArrayList<>(good);
		all.add(skip(7 * 120_000L, -50_000L, null));
		YourNumbers without = Learner.learn(input(good, tunnel(good), e -> null, ValidObservationsTest::coins, null, Map.of()), DATA);
		YourNumbers with = Learner.learn(input(all, tunnel(all), e -> null, ValidObservationsTest::coins, null, Map.of()), DATA);
		assertSameNumber(NumberId.SPAWN, without, with);
		assertSameNumber(NumberId.NOT_MINING, without, with);
		assertSameNumber(NumberId.COINS_PER_SPAWN, without, with);
	}

	@Test
	void shaftsOutOfOrderAreNoWalk() {
		List<JournalEntry> good = skips(7, null);
		List<JournalEntry> all = new ArrayList<>(good);
		all.add(EntryBuilder.from(skip(8 * 120_000L, 1_000L, null)).durationMillis(100_000).build());
		all.add(skip(8 * 120_000L + 60_000, 1_000L, null));
		YourNumbers with = learn(all, Map.of());
		assertEquals(learn(good, Map.of()).num(NumberId.NOT_MINING).basis() + 1, with.num(NumberId.NOT_MINING).basis());
	}

	@Test
	void aDeathWithNoDurationTeachesNoFreeze() {
		JournalEntry good = EntryBuilder.entry().sessionId(1).enteredAt(1_000_000).shaftId("SAPP_1").durationMillis(700_000).exit("DEATH").coldAtExit(-99).build();
		for (long millis : new long[] {0, -1}) {
			JournalEntry bad = EntryBuilder.from(good).enteredAt(3_000_000).durationMillis(millis).build();
			assertEquals(FreezeClock.prior(List.of(good)), FreezeClock.prior(List.of(good, bad)));
			assertSameNumber(NumberId.FREEZE, learn(good), learn(good, bad));
			assertNull(FreezeClock.prior(List.of(bad)));
		}
	}

	@Test
	void aBrokenPriceLeavesItsSpawnOut() {
		List<JournalEntry> good = skips(6, null);
		List<JournalEntry> all = new ArrayList<>(good);
		all.add(skip(7 * 120_000L, 80_000L, null));
		for (double price : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -4_000_000}) {
			Function<MiningEntry, Double> outside = e -> e.at() > 6 * 120_000L ? price : coins(e);
			for (State state : new State[] {null, State.COLE}) {
				YourNumbers without = Learner.learn(input(good, tunnel(good), e -> null, outside, state, Map.of()), DATA);
				Learner.Input in = input(all, tunnel(all), e -> null, outside, state, Map.of());
				YourNumbers with = Learner.learn(in, DATA);
				assertSameNumber(NumberId.COINS_PER_SPAWN, without, with);
				assertEquals(6, Learner.coinSpawns(in, with.fiesta()));
				assertEquals(without.get(NumberId.SPAWN), with.get(NumberId.SPAWN));
				assertEquals(6, with.num(NumberId.SPAWN).basis());
			}
		}
	}

	@Test
	void aBrokenCorpsePriceIsLeftOut() {
		CorpseLoot lapis = new CorpseLoot("Lapis", false, List.of(), 0);
		List<JournalEntry> good = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			good.add(EntryBuilder.from(skip(i * 120_000L, null, null)).corpses(List.of(new Corpse("Lapis", true))).loots(List.of(lapis)).build());
		}
		List<JournalEntry> all = new ArrayList<>(good);
		all.add(EntryBuilder.from(good.getFirst()).enteredAt(6 * 120_000L).build());
		for (double price : new double[] {Double.NaN, -1}) {
			Function<JournalEntry, ShaftValue> values = e -> new ShaftValue(List.of(),
					List.of(new CorpseValue("Lapis", e.enteredAt() > 5 * 120_000L ? price : 150_000 + e.enteredAt(), 0, 0, List.of(), null)), null);
			assertSameNumber(NumberId.LAPIS_LOOT, Learner.learn(input(good, List.of(), values, e -> null, null, Map.of()), DATA),
					Learner.learn(input(all, List.of(), values, e -> null, null, Map.of()), DATA));
		}
	}

	@Test
	void oneDyeIsNoLapisAverage() {
		Map<String, ItemPrice> prices = Map.of("DYE_FROSTBITTEN", new ItemPrice(null, null, 272_000_000.0), "GOBLIN_EGG_RED",
				new ItemPrice(23_000.0, 25_000.0, null));
		Valuation valuation = new Valuation(prices::get, MoneySettings.DEFAULTS, ItemIds.bundled(Map.of()));
		List<JournalEntry> plain = new ArrayList<>();
		for (int i = 1; i <= 6; i++) plain.add(lapisShaft(i, new ItemCount("Red Goblin Egg", 1)));
		List<JournalEntry> lucky = new ArrayList<>(plain);
		lucky.set(5, lapisShaft(6, new ItemCount("Red Goblin Egg", 1), new ItemCount("Frostbitten Dye", 1)));
		assertSameNumber(NumberId.LAPIS_LOOT, Learner.learn(input(plain, List.of(), valuation::value, e -> null, null, Map.of()), DATA),
				Learner.learn(input(lucky, List.of(), valuation::value, e -> null, null, Map.of()), DATA));
	}

	private static JournalEntry lapisShaft(int at, ItemCount... items) {
		return EntryBuilder.from(skip(at * 120_000L, null, null)).corpses(List.of(new Corpse("Lapis", true)))
				.loots(List.of(new CorpseLoot("Lapis", false, List.of(items), 4_000))).build();
	}

	@Test
	void anUntimedShaftBringsNoCoins() {
		List<JournalEntry> timed = new ArrayList<>(skips(7, false));
		timed.remove(3);
		List<JournalEntry> all = new ArrayList<>(timed);
		all.add(3, skip(4 * 120_000L, null, false));
		for (State state : new State[] {null, State.NONE, State.COLE}) {
			Learner.Input before = input(timed, tunnel(timed), e -> null, ValidObservationsTest::coins, state, Map.of());
			Learner.Input after = input(all, tunnel(all), e -> null, ValidObservationsTest::coins, state, Map.of());
			YourNumbers without = Learner.learn(before, DATA);
			YourNumbers with = Learner.learn(after, DATA);
			assertEquals(without.num(NumberId.COINS_PER_SPAWN), with.num(NumberId.COINS_PER_SPAWN));
			assertEquals(6, with.num(NumberId.COINS_PER_SPAWN).basis());
			assertEquals(6, Learner.coinSpawns(after, with.fiesta()));
		}
	}

	@Test
	void aTrackedPristineOverHalfIsLeftOut() {
		JournalEntry bad = mined(0, NORMAL, 0.83, "JASP_1");
		Num pristine = learn(bad).num(NumberId.FLAWED);
		assertEquals(Source.START, pristine.source());
		assertEquals(learn().num(NumberId.FLAWED).value(), pristine.value());
		assertNull(pristine.tracked());
		assertEquals(new Rejected(0.83, 1, "shafts"), pristine.rejected());
		assertTrue(pristine.leftOut());
		assertEquals("Tracked 83% from 1 shaft, left out", pristine.rejected().text(NumberId.FLAWED));
		assertEquals("Gems per block: Tracked 909 from 1 shaft, left out, and 1 more", GuideText.leftOut(learn(bad)));

		Num typed = learn(List.of(bad), Map.of("flawed", 0.14)).num(NumberId.FLAWED);
		assertEquals(Source.SET, typed.source());
		assertEquals(0.14, typed.value());
		assertEquals(pristine.rejected(), typed.rejected());
		assertFalse(typed.leftOut());
		assertNull(GuideText.leftOut(learn(mined(0, NORMAL))));
	}

	@Test
	void aMeasuredLayoutOverNonstopIsLeftOut() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < 3; i++) entries.add(mined(i * 1_000_000L, NORMAL));
		entries.add(EntryBuilder.from(mined(9_000_000, NORMAL, 0.15, "PERI_1"))
				.mining(stats().blocks(2_000).block("green_stained_glass").build()).build());
		YourNumbers numbers = learn(entries, Map.of());
		YourNumbers.LayoutNum layout = numbers.layouts().get("PERI_1");
		assertEquals(Source.CALCULATED, layout.efficiency().source());
		assertEquals(numbers.scaled(layout), layout.efficiency().value());
		assertNull(layout.efficiency().tracked());
		assertEquals(0, layout.efficiency().basis());
		overNonstop(layout.efficiency());
		assertNull(numbers.num(NumberId.EFFICIENCY).rejected());
		assertNull(numbers.layouts().get("JASP_1").efficiency().rejected());
		assertEquals("Peridot 1 efficiency: Tracked 116.4% from 1 shaft, left out", GuideText.leftOut(numbers));
		assertNull(GuideText.leftOut(learn(entries, Map.of("efficiency", 0.6))), "a typed efficiency sets every layout");
	}

	private static void overNonstop(Num efficiency) {
		assertEquals(2_000 / (140_000 / 50.0 / 4 + 560_000 / 50.0 / 11), efficiency.rejected().value(), 1e-9);
		assertEquals(1, efficiency.rejected().basis());
	}

	@Test
	void anEfficiencyOverNonstopScalesNoRoute() {
		YourNumbers numbers = learn(mined(0, mining(2_000, 100, 11, 11, 140_000)));
		assertEquals(Source.START, numbers.num(NumberId.EFFICIENCY).source());
		overNonstop(numbers.num(NumberId.EFFICIENCY));
		assertFalse(numbers.ownPace());
		assertEquals(1, numbers.level().value());
		YourNumbers.LayoutNum topaz = numbers.layouts().get("TOPA_1");
		assertEquals(topaz.preset(), topaz.efficiency().value(), 1e-9);
		assertEquals("Efficiency: Tracked 116.4% from 1 shaft, left out, and 1 more", GuideText.leftOut(numbers));
	}

	@Test
	void aStateLeftOutScalesFromAnother() {
		JournalEntry none = EntryBuilder.from(mined(0, NORMAL)).gems(new GemYield("Jasper", 93_500, 16_500, 0, 0, 0)).fiesta(false, null).build();
		JournalEntry cole = EntryBuilder.from(mined(1_000_000, NORMAL)).gems(new GemYield("Jasper", 1_700_000, 300_000, 0, 0, 0)).fiesta(true, null).build();
		YourNumbers without = Learner.learn(input(List.of(none), List.of(), e -> null, e -> null, State.COLE, Map.of()), DATA);
		YourNumbers with = Learner.learn(input(List.of(none, cole), List.of(), e -> null, e -> null, State.COLE, Map.of()), DATA);
		Num gems = with.num(NumberId.GEMS_PER_BLOCK);
		assertEquals(Source.CALCULATED, gems.source());
		assertEquals(without.get(NumberId.GEMS_PER_BLOCK), gems.value());
		assertEquals(new Rejected(2_000_000.0 / 1_100, 1, "shafts"), gems.rejected());
		assertEquals(List.of(State.NONE), with.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.COLE).from());
		assertEquals(without.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.FLASK), with.fiesta().of(NumberId.GEMS_PER_BLOCK).get(State.FLASK));
	}

	@Test
	void ticksOverTheLimitSetNoSpeed() {
		YourNumbers numbers = learn(mined(0, mining(1_000, 100, 11, 300, 140_000)));
		assertEquals(Source.START, numbers.num(NumberId.TICKS_4000).source());
		assertEquals(new Rejected(300, 1, "shafts"), numbers.num(NumberId.TICKS_4000).rejected());
		assertEquals(learn().speed(), numbers.speed());
	}

	private static final MiningStats PERIDOT_OVER = stats().blocks(2_000).block("green_stained_glass").build();

	@Test
	void aPristineOverHalfTeachesNoGemsPerBlock() {
		JournalEntry good = mined(0, NORMAL);
		JournalEntry bad = EntryBuilder.from(mined(1_000_000, NORMAL)).gems(new GemYield("Jasper", 170_000, 830_000, 0, 0, 0)).build();
		YourNumbers with = learn(good, bad);
		assertSameNumber(NumberId.GEMS_PER_BLOCK, learn(good), with);
		assertSameNumber(NumberId.FLAWED, learn(good), with);

		YourNumbers alone = learn(bad);
		assertEquals(learn().get(NumberId.GEMS_PER_BLOCK), alone.get(NumberId.GEMS_PER_BLOCK));
		assertEquals(Source.START, alone.num(NumberId.GEMS_PER_BLOCK).source());
		assertTrue(alone.num(NumberId.GEMS_PER_BLOCK).leftOut());
		assertTrue(alone.num(NumberId.FLAWED).leftOut());
		assertFalse(alone.ownPace());
		assertEquals(Source.SET, learn(List.of(bad), Map.of("gems_per_block", 140.0)).num(NumberId.GEMS_PER_BLOCK).source());
	}

	private static JournalEntry during(JournalEntry entry, Boolean fiesta) {
		return EntryBuilder.from(entry).fiesta(fiesta, null).build();
	}

	@Test
	void aPristineOverHalfIsNoDonor() {
		JournalEntry cole = during(mined(0, NORMAL), true);
		List<JournalEntry> all = new ArrayList<>(List.of(cole));
		for (int i = 1; i <= 3; i++) all.add(during(mined(i * 1_000_000L, NORMAL, 0.83, "JASP_1"), false));
		for (State state : State.values()) {
			Num without = Learner.learn(input(List.of(cole), List.of(), e -> null, e -> null, state, Map.of()), DATA).num(NumberId.GEMS_PER_BLOCK);
			YourNumbers with = Learner.learn(input(all, List.of(), e -> null, e -> null, state, Map.of()), DATA);
			Num gems = with.num(NumberId.GEMS_PER_BLOCK);
			assertEquals(without.value(), gems.value());
			assertEquals(without.source(), gems.source());
			assertEquals(state == State.NONE, gems.leftOut());
		}
		JournalEntry pool = during(mined(0, NORMAL, 0.83, "JASP_1"), null);
		Num gems = Learner.learn(input(List.of(pool), List.of(), e -> null, e -> null, State.COLE, Map.of()), DATA).num(NumberId.GEMS_PER_BLOCK);
		assertEquals(Source.START, gems.source());
		assertTrue(gems.leftOut());
	}

	@Test
	void oneShaftOverNonstopRaisesNoLayout() {
		JournalEntry good = mined(0, NORMAL);
		YourNumbers without = learn(good);
		YourNumbers with = learn(good, mined(1_000_000, PERIDOT_OVER, 0.15, "PERI_1"));
		assertEquals(0.582, without.get(NumberId.EFFICIENCY), 0.001);
		assertSameNumber(NumberId.EFFICIENCY, without, with);
		assertEquals(without.level(), with.level());
		with.layouts().forEach((id, layout) -> assertEquals(without.layouts().get(id).efficiency(), layout.efficiency().withRejected(null), id));
		overNonstop(with.layouts().get("PERI_1").efficiency());
	}

	@Test
	void aLayoutKeepsItsShaftsUnderNonstop() {
		JournalEntry good = mined(0, NORMAL);
		YourNumbers with = learn(good, mined(1_000_000, mining(2_000, 100, 11, 11, 140_000)));
		assertEquals(learn(good).layouts().get("JASP_1").efficiency(), with.layouts().get("JASP_1").efficiency());
		assertNull(GuideText.leftOut(with));
	}

	private static JournalEntry amber(long at, double ticks) {
		return EntryBuilder.from(mined(at, NORMAL, 0.15, "AMBE_1"))
				.mining(stats().block("orange_stained_glass").ticks(8.0).blockTicks(ticks).build()).build();
	}

	@Test
	void oneShaftOverTheTickLimitSetsNoSpeed() {
		JournalEntry eleven = mined(0, NORMAL);
		JournalEntry amber = amber(1_000_000, 8);
		YourNumbers without = learn(eleven, amber);
		YourNumbers with = learn(eleven, amber, mined(2_000_000, mining(1_000, 100, 11, 300, 140_000)));
		assertEquals(8, without.get(NumberId.TICKS_3000));
		assertSameNumber(NumberId.TICKS_4000, without, with);
		assertSameNumber(NumberId.TICKS_3000, without, with);
		assertEquals(without.num(NumberId.TICKS_3500), with.num(NumberId.TICKS_3500));
		assertEquals(without.speed(), with.speed());
		assertNull(GuideText.leftOut(with));
	}

	@Test
	void aStrengthOverTheTickLimitIsLeftOutNextToAGoodOne() {
		JournalEntry amber = amber(0, 8);
		YourNumbers with = learn(amber, mined(1_000_000, mining(1_000, 100, 11, 300, 140_000)));
		assertEquals(learn(amber).get(NumberId.TICKS_4000), with.get(NumberId.TICKS_4000));
		assertEquals(Source.CALCULATED, with.num(NumberId.TICKS_4000).source());
		assertEquals(new Rejected(300, 1, "shafts"), with.num(NumberId.TICKS_4000).rejected());
	}

	@Test
	void calculatedTicksOverTheLimitAreTheStartingOnes() {
		YourNumbers slow = learn(amber(0, 200));
		assertEquals(200, slow.get(NumberId.TICKS_3000));
		assertEquals(Source.TRACKED, slow.num(NumberId.TICKS_3000).source());
		assertEquals(learn().num(NumberId.TICKS_4000), slow.num(NumberId.TICKS_4000));
		assertEquals(Source.CALCULATED, slow.num(NumberId.TICKS_2500).source());
	}

	private static Function<MiningEntry, Double> priced(double rough, double glossy) {
		return e -> (e.items().containsKey("Rough Jade Gemstone") ? rough : 0) + (e.items().containsKey(ShaftValue.GLOSSY) ? glossy : 0);
	}

	private static List<MiningEntry> glossyTunnel(List<JournalEntry> entries) {
		return entries.stream().map(e -> new MiningEntry(1, 1, e.enteredAt() - 5_000, Map.of("Rough Jade Gemstone", 1L, ShaftValue.GLOSSY, 1L), false, Map.of()))
				.toList();
	}

	private static YourNumbers.StateNum coinsIn(State state, List<JournalEntry> entries, Function<MiningEntry, Double> outside) {
		return Learner.learn(input(entries, glossyTunnel(entries), e -> null, outside, state, Map.of()), DATA).fiesta().of(NumberId.COINS_PER_SPAWN).get(state);
	}

	@Test
	void aBrokenPartScalesNoCoins() {
		List<JournalEntry> cole = skips(5, true);
		assertEquals(Source.CALCULATED, coinsIn(State.FLASK, cole, priced(1_000_000, 200_000)).num().source());
		for (Function<MiningEntry, Double> broken : List.of(priced(1_000_000, -800_000), priced(-800_000, 1_000_000))) {
			assertEquals(200_000, coinsIn(State.COLE, cole, broken).num().value());
			assertEquals(coinsIn(State.FLASK, List.of(), broken), coinsIn(State.FLASK, cole, broken));
			assertEquals(Source.START, coinsIn(State.FLASK, cole, broken).num().source());
		}
		Function<MiningEntry, Double> once = e -> priced(1_000_000, e.at() < 120_000 ? -800_000 : 900_000).apply(e);
		assertEquals(Source.START, coinsIn(State.FLASK, cole, once).num().source());
	}

	@Test
	void aBrokenDonorMakesRoomForTheNext() {
		List<JournalEntry> all = new ArrayList<>(skips(5, true));
		for (int i = 6; i <= 10; i++) all.add(skip(i * 120_000L, 80_000L, false));
		Function<MiningEntry, Double> outside = e -> priced(1_000_000, e.at() < 6 * 120_000L - 5_000 ? -800_000 : 100_000).apply(e);
		YourNumbers.StateNum flask = coinsIn(State.FLASK, all, outside);
		assertEquals(List.of(State.NONE), flask.from());
		assertEquals(coinsIn(State.FLASK, all.subList(5, 10), outside), flask);
	}

	@Test
	void aBrokenGlossyPriceScalesNoOtherDrops() {
		ShaftValue value = ShaftValues.of(new Line(Part.OTHER, "Suspicious Scrap", 1, 700_000.0));
		List<SessionSummary> sessions = List.of(session(1, List.of(during(mined(0, NORMAL), true))).build());
		for (double glossy : new double[] {50_000, -1, Double.NaN}) {
			Learner.Input in = LearnerInputBuilder.input(sessions).values(e -> value).state(State.FLASK).glossy(glossy).build();
			assertEquals(glossy > 0 ? Source.CALCULATED : Source.START, Learner.learn(in, DATA).num(NumberId.OTHER).source());
		}
	}

	@Test
	void aFreezeLeftOutIsNoPriorForTheHud() {
		JournalEntry good = EntryBuilder.entry().sessionId(1).enteredAt(1_000_000).shaftId("SAPP_1").durationMillis(700_000).exit("DEATH").coldAtExit(-99).build();
		JournalEntry bad = EntryBuilder.from(good).durationMillis(30_000).build();
		Double prior = FreezeClock.prior(List.of(bad));
		YourNumbers numbers = learn(bad);
		assertEquals(Source.START, numbers.num(NumberId.FREEZE).source());
		assertTrue(prior > 0);
		assertNull(FreezeClock.guidePrior(numbers, prior));
		assertNull(FreezeClock.guidePrior(null, prior));
		assertNull(FreezeClock.freezeAt(List.of(), FreezeClock.guidePrior(numbers, prior)));
		Double usual = FreezeClock.prior(List.of(good));
		assertEquals(usual, FreezeClock.guidePrior(numbers, usual));
		assertEquals(ColdModel.perColdAt(700), FreezeClock.guidePrior(learn(List.of(bad), Map.of("freeze", 700.0)), prior));
	}

	@Test
	void aPristineOverHalfLiftsNoPristine() {
		List<JournalEntry> all = List.of(mined(0, NORMAL), mined(1_000_000, NORMAL, 0.83, "JASP_1"));
		assertEquals(0.15, learn(all, Map.of()).get(NumberId.FLAWED), 1e-9);
		List<Double> bases = Learner.bases(all, Map.of(), DATA);
		assertEquals(1, bases.size());
		assertEquals(0.15, bases.getFirst(), 1e-9);
		YourNumbers none = learn(List.of(mined(0, NORMAL, 0.83, "JASP_1"), mined(1_000_000, NORMAL, 0.7, "JASP_1")), Map.of());
		assertEquals(Source.START, none.num(NumberId.FLAWED).source());
		assertEquals(2, none.num(NumberId.FLAWED).rejected().basis());
		assertEquals(0.765, none.num(NumberId.FLAWED).rejected().value(), 1e-9);
	}
}
