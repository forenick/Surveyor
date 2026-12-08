package dev.skysurveyor.money;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.Crystals;
import dev.skysurveyor.settings.MoneySettings.GemTier;
import dev.skysurveyor.settings.MoneySettings.MetalTier;
import dev.skysurveyor.settings.MoneySettings.OldShafts;
import dev.skysurveyor.settings.MoneySettings.SellPrice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SessionMoneyTest {
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	// made up prices, same as OutsideCoinsTest
	private static final Map<String, ItemPrice> PRICES = Map.of(
			"FLAWLESS_JADE_GEM", new ItemPrice(8_000_000.0, 8_100_000.0, null),
			"FINE_JADE_GEM", new ItemPrice(90_000.0, 95_000.0, null),
			"GLOSSY_GEMSTONE", new ItemPrice(50_000.0, 55_000.0, null),
			"GLACITE", new ItemPrice(8.0, 9.0, null));
	private static final ItemIds IDS = ItemIds.bundled(Map.of("Glossy Gemstone", "GLOSSY_GEMSTONE", "Glacite", "GLACITE"));
	private static final MoneySettings FINE = new MoneySettings(SellPrice.INSTA_SELL, GemTier.FINE, 1.125, OldShafts.THAT_DAY, Crystals.ZERO,
			false, MetalTier.ENCHANTED, MoneySettings.OwnMetal.INSTA_BUY);

	// rec 5 hour from OutsideCoinsTest: shafts 55.58M, outside 25.78M, 68:13 long
	private static final long START = 1_794_754_944_000L;
	private static final long LAST_EXIT = START + 68 * 60_000L + 13_000;
	private static final long RATE = LAST_EXIT - START;

	private final Map<JournalEntry, ShaftValue> shafts = new HashMap<>();
	private final Map<MiningEntry, Double> outside = new HashMap<>();
	private final Valuer nets = Valuer.ofNets(e -> MoneyStats.net(shafts.get(e)), outside::get);

	private JournalEntry shaft(long session, String id, long entered, long millis, Double net) {
		JournalEntry entry = EntryBuilder.entry().sessionId(session).shaftId(id).enteredAt(entered).durationMillis(millis).build();
		if (net != null) shafts.put(entry, new ShaftValue(List.of(new Line(Part.MINED, "Fine Jasper Gemstone", 1, net)), List.of()));
		return entry;
	}

	private MiningEntry outside(long session, long at, double coins) {
		MiningEntry entry = new MiningEntry(MiningEntry.VERSION, session, at, Map.of("Flawed Jade Gemstone", 1L), false, null);
		outside.put(entry, coins);
		return entry;
	}

	private JournalEntry jasper;
	private JournalEntry jade;

	private SessionSummary hour(List<BreakEntry> breaks) {
		jasper = shaft(START, "JASP_1", START + 60_000, 60_000, 30_000_000.0);
		jade = shaft(START, "JADE_1", LAST_EXIT - 600_000, 600_000, 25_580_000.0);
		List<MiningEntry> mining = List.of(outside(START, START + 30_000, 24_090_000), outside(START, LAST_EXIT - 600_000, 1_690_000));
		return JournalStats.sessions(List.of(jasper, jade), mining, breaks).getFirst();
	}

	private static BreakEntry pause(long from, long to) {
		return new BreakEntry(BreakEntry.VERSION, START, from, to, "manual");
	}

	private static BreakEntry idle(long from, long to) {
		return new BreakEntry(BreakEntry.VERSION, START, from, to, null);
	}

	@Test
	void plainSessionAsBefore() {
		SessionSummary session = hour(List.of());
		Worth worth = new SessionMoney(nets, Excluded.NONE).of(session);
		assertEquals(55_580_000, worth.shafts(), 1e-6);
		assertEquals(25_780_000, worth.outside(), 1e-6);
		assertEquals(81_360_000, worth.coins(), 1e-6);
		assertNull(worth.inside());
		assertEquals(RATE, worth.rateMillis());
		assertEquals(RATE, worth.moneyMillis());
		// 71.6M / h in money-tracker-design.md
		assertEquals(71_560_225, worth.perHour(), 1);
		assertEquals(2, worth.counted());
		assertEquals(2, worth.valued());
		assertEquals(0, worth.excluded());
	}

	@Test
	void exclusionTakesCoinsAndTimeInside() {
		SessionSummary session = hour(List.of());
		Excluded excluded = Excluded.of(Set.of(jade.enteredAt()));
		Worth worth = new SessionMoney(nets, excluded).of(session);
		assertEquals(30_000_000, worth.shafts(), 1e-6);
		assertEquals(55_780_000, worth.coins(), 1e-6);
		assertEquals(1, worth.counted());
		assertEquals(1, worth.excluded());
		assertEquals(RATE, worth.rateMillis());
		assertEquals(RATE - 600_000, worth.moneyMillis());
		assertEquals(600_000, worth.excludedMillis());
		assertEquals(55_780_000 * 3_600_000.0 / (RATE - 600_000), worth.perHour(), 1e-3);
		// old paths
		assertEquals(excluded.moneyMillis(session), worth.moneyMillis());
		assertEquals(excluded.perHour(session, worth.coins()), worth.perHour(), 1e-6);
		assertEquals(MoneyStats.session(session, excluded.counted(shafts::get), outside::get), worth.coins(), 1e-6);
	}

	// review 12-07, ExcludedTest.pauseInsideCountsOnce
	@Test
	void pauseInsideAnExcludedShaftCountsOnce() {
		Excluded out = Excluded.of(Set.of(LAST_EXIT - 600_000));
		long from = LAST_EXIT - 600_000 + 1;
		Worth paused = new SessionMoney(nets, out).of(hour(List.of(pause(from, from + 300_000))));
		assertEquals(RATE - 300_000, paused.rateMillis());
		assertEquals(RATE - 600_000, paused.moneyMillis());
		// a break past its 2 min, same
		Worth idle = new SessionMoney(nets, out).of(hour(List.of(idle(from, from + 300_000))));
		assertEquals(RATE - 180_000, idle.rateMillis());
		assertEquals(RATE - 600_000, idle.moneyMillis());
	}

	@Test
	void outsidePerHourKeepsExcludedTime() {
		SessionSummary session = hour(List.of());
		Worth worth = new SessionMoney(nets, Excluded.of(Set.of(jade.enteredAt()))).of(session);
		assertEquals(25_780_000 * 3_600_000.0 / RATE, worth.outsidePerHour(), 1e-3);
		assertEquals(session.perHour(worth.outside(), session.end()), worth.outsidePerHour(), 1e-6);
	}

	@Test
	void everyShaftExcludedLeavesOutside() {
		SessionSummary session = hour(List.of());
		Worth worth = new SessionMoney(nets, Excluded.of(Set.of(jasper.enteredAt(), jade.enteredAt()))).of(session);
		assertNull(worth.shafts());
		assertEquals(25_780_000, worth.coins(), 1e-6);
		assertEquals(0, worth.counted());
		assertEquals(2, worth.excluded());
		assertEquals(RATE - 660_000, worth.moneyMillis());
	}

	@Test
	void noPricesGivesNullsNotZeros() {
		SessionSummary session = hour(List.of());
		Worth worth = new SessionMoney(Valuer.ofNets(e -> null, m -> null), Excluded.NONE).of(session);
		assertNull(worth.shafts());
		assertNull(worth.outside());
		assertNull(worth.coins());
		assertNull(worth.perHour());
		assertNull(worth.outsidePerHour());
		assertEquals(2, worth.counted());
		assertEquals(0, worth.valued());
		assertEquals(RATE, worth.rateMillis());

		shafts.remove(jade);
		assertEquals(1, new SessionMoney(nets, Excluded.NONE).of(session).valued());
	}

	@Test
	void noRateUnderFiveMinutes() {
		JournalEntry quick = shaft(START, "JASP_1", START + 180_000, 60_000, 1_000_000.0);
		SessionSummary session = JournalStats.sessions(List.of(quick), List.of(outside(START, START + 1_000, 500_000)), List.of()).getFirst();
		Worth worth = new SessionMoney(nets, Excluded.NONE).of(session);
		assertEquals(240_000, worth.rateMillis());
		assertEquals(1_500_000, worth.coins(), 1e-6);
		assertNull(worth.perHour());
		assertNull(worth.outsidePerHour());
	}

	// OutsideCoinsTest.taxLineAddsUpToBeforeTax: 11 fine jade 990k, 2 glossy 100k, 100 glacite 800
	@Test
	void taxLine() {
		JournalEntry key = shaft(START, "UMBE_1", START + 60_000, 60_000, null);
		shafts.put(key, new ShaftValue(List.of(new Line(Part.KEYS, "Umber Key", 1, -3_000_000.0)), List.of()));
		Map<String, Long> items = new LinkedHashMap<>();
		items.put("Flawed Jade Gemstone", 800L);
		items.put("Glossy Gemstone", 2L);
		items.put("Rough Jade Gemstone", 6_400L);
		items.put("Glacite", 100L);
		List<MiningEntry> mining = List.of(new MiningEntry(MiningEntry.VERSION, START, START + 30_000, items, false, null));
		List<JournalEntry> entries = List.of(key);

		SessionMoney money = new SessionMoney(lines(FINE, true), Excluded.NONE);
		MoneyStats taxed = money.breakdown(entries, mining);
		assertEquals(1_090_800 * 0.98875, taxed.income(), 1e-6);
		double tax = money.tax(entries, mining, taxed);
		assertEquals(1_090_800 * 0.01125, tax, 1e-6);
		assertEquals(1_090_800, taxed.income() + tax, 1e-6);
		// no twin = no tax line
		assertEquals(0, new SessionMoney(lines(FINE, false), Excluded.NONE).tax(entries, mining, taxed));
	}

	private Valuer lines(MoneySettings settings, boolean twin) {
		Valuer untaxed = twin ? lines(settings.withBazaarTax(0), false) : null;
		return new Valuer() {
			@Override
			public ShaftValue value(JournalEntry entry) {
				return shafts.get(entry);
			}

			@Override
			public List<Line> lines(MiningEntry entry) {
				return MiningValue.lines(entry, PRICES::get, settings, IDS, PATTERNS);
			}

			@Override
			public Valuer untaxed() {
				return untaxed;
			}
		};
	}

	@Test
	void rangeIsTheSumOfItsSessions() {
		SessionSummary first = hour(List.of());
		long later = START + 86_400_000L;
		JournalEntry next = shaft(later, "JASP_1", later + 60_000, 600_000, 12_000_000.0);
		SessionSummary second = JournalStats.sessions(List.of(next), List.of(outside(later, later + 30_000, 2_000_000)), List.of()).getFirst();
		Excluded excluded = Excluded.of(Set.of(jade.enteredAt()));
		SessionMoney money = new SessionMoney(nets, excluded);
		Worth range = money.of(List.of(first, second));
		Worth a = money.of(first);
		Worth b = money.of(second);
		assertEquals(a.coins() + b.coins(), range.coins(), 1e-6);
		assertEquals(a.outside() + b.outside(), range.outside(), 1e-6);
		assertEquals(a.moneyMillis() + b.moneyMillis(), range.moneyMillis());
		assertEquals(a.rateMillis() + b.rateMillis(), range.rateMillis());
		assertEquals(2, range.counted());
		assertEquals(1, range.excluded());
		assertEquals(excluded.moneyMillis(List.of(first, second)), range.moneyMillis());
		assertEquals(Worth.NONE, money.of(List.of()));
	}

	@Test
	void breakdownTotalIsTheWorthsCoins() {
		SessionSummary session = hour(List.of());
		Valuer lined = Valuer.of(shafts::get, e -> List.of(new Line(Part.MINED, "Flawed Jade Gemstone", 1, outside.get(e))));
		for (Excluded excluded : List.of(Excluded.NONE, Excluded.of(Set.of(jade.enteredAt())))) {
			SessionMoney money = new SessionMoney(lined, excluded);
			MoneyStats breakdown = money.breakdown(session);
			Worth worth = money.of(session);
			assertEquals(worth.coins(), breakdown.total(), 1e-6);
			assertEquals(worth.shafts(), breakdown.coins(), 1e-6);
			assertEquals(worth.valued(), breakdown.valued());
		}
	}

	// pbs: those shafts only, no outside coins, the whole money time
	@Test
	void sessionByShaftType() {
		SessionSummary session = hour(List.of());
		SessionMoney money = new SessionMoney(nets, Excluded.NONE);
		Worth jasp = money.of(session, "JASP");
		assertEquals(30_000_000, jasp.shafts(), 1e-6);
		assertNull(jasp.outside());
		assertEquals(30_000_000, jasp.coins(), 1e-6);
		assertEquals(1, jasp.counted());
		assertEquals(RATE, jasp.moneyMillis());
		assertEquals(money.of(session), money.of(session, null));
		assertNull(money.of(session, "TOPA").coins());

		// other types excluded time still comes off
		Worth less = new SessionMoney(nets, Excluded.of(Set.of(jade.enteredAt()))).of(session, "JASP");
		assertEquals(0, less.excluded());
		assertEquals(RATE - 600_000, less.moneyMillis());
	}

	@Test
	void liveWithAShaft() {
		JournalEntry first = shaft(START, "JASP_1", START + 60_000, 60_000, 30_000_000.0);
		List<MiningEntry> mining = List.of(outside(START, START + 30_000, 24_090_000));
		long now = START + 600_000;
		SessionMoney money = new SessionMoney(nets, Excluded.NONE);
		Worth worth = money.live(START, List.of(first), mining, List.of(), now, null);
		assertEquals(54_090_000, worth.coins(), 1e-6);
		assertEquals(600_000, worth.rateMillis());
		assertEquals(54_090_000 * 6.0, worth.perHour(), 1e-3);
		SessionSummary saved = new SessionSummary(START, List.of(first), mining, List.of());
		assertEquals(Excluded.NONE.moneyMillis(saved, now), worth.moneyMillis());

		// a pause going on now
		Worth paused = money.live(START, List.of(first), mining, List.of(pause(START + 300_000, now)), now, null);
		assertEquals(300_000, paused.rateMillis());

		// saved one excluded
		Excluded out = Excluded.of(Set.of(first.enteredAt()));
		Worth less = new SessionMoney(nets, out).live(START, List.of(first), mining, List.of(), now, null);
		assertEquals(24_090_000, less.coins(), 1e-6);
		assertEquals(540_000, less.moneyMillis());
		assertEquals(out.moneyMillis(saved, now), less.moneyMillis());
	}

	@Test
	void liveWithoutAShaftYet() {
		List<MiningEntry> mining = List.of(outside(START, START + 30_000, 24_090_000));
		Worth worth = new SessionMoney(nets, Excluded.NONE).live(START, List.of(), mining, List.of(), START + 400_000, null);
		assertNull(worth.shafts());
		assertEquals(24_090_000, worth.coins(), 1e-6);
		assertEquals(400_000, worth.rateMillis());
		assertEquals(0, worth.counted());
		assertEquals(24_090_000 * 9.0, worth.perHour(), 1e-3);
	}

	@Test
	void liveInsideAShaft() {
		JournalEntry first = shaft(START, "JASP_1", START + 60_000, 60_000, 30_000_000.0);
		List<MiningEntry> mining = List.of(outside(START, START + 30_000, 24_090_000));
		Worth worth = new SessionMoney(nets, Excluded.NONE).live(START, List.of(first), mining, List.of(), START + 600_000, 5_000_000.0);
		assertEquals(30_000_000, worth.shafts(), 1e-6);
		assertEquals(5_000_000, worth.inside(), 1e-6);
		assertEquals(59_090_000, worth.coins(), 1e-6);
		assertEquals(1, worth.counted());
		assertEquals(59_090_000 * 6.0, worth.perHour(), 1e-3);
	}

	// hud all time till slice 5: mining of a session w/o a shaft counts too, no times
	@Test
	void hudAllTimeCountsEveryMiningEntry() {
		SessionSummary session = hour(List.of());
		MiningEntry noShaft = outside(START + 10 * 3_600_000L, START + 10 * 3_600_000L + 60_000, 2_000_000);
		List<MiningEntry> mining = List.of(session.mining().get(0), session.mining().get(1), noShaft);
		SessionMoney money = new SessionMoney(nets, Excluded.of(Set.of(jade.enteredAt())));
		Worth worth = money.allTime(session.entries(), mining);
		assertEquals(30_000_000, worth.shafts(), 1e-6);
		assertEquals(27_780_000, worth.outside(), 1e-6);
		assertEquals(1, worth.counted());
		assertEquals(1, worth.excluded());
		assertEquals(0, worth.rateMillis());
		assertEquals(List.of(jasper), money.inMoney(session.entries()));
		assertEquals(mining, money.allTimeMining(mining));
	}
}
