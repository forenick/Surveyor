package dev.skysurveyor.money;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.ShaftLoops;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.OldShafts;
import dev.skysurveyor.settings.MoneySettings.OwnMetal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// consumables as session costs (design 0.30 s5). prices: potato 240k + filet 155k from the 12-09 cache, rest made up
class ConsumablesTest {
	private static final Map<String, ItemPrice> TODAY = Map.of(
			"CHILLED_PRISTINE_POTATO", new ItemPrice(null, null, 250_000.0, 20_000.0),
			"FILET_O_FORTUNE", new ItemPrice(null, null, 154_687.0));
	private static final long START = 1_794_754_944_000L;
	private static final long HOUR = 3_600_000;

	private final Map<JournalEntry, Double> nets = new HashMap<>();
	private final Valuer valuer = Valuer.ofNets(nets::get, e -> 1_000_000.0);

	private JournalEntry shaft(long session, long entered, double net) {
		JournalEntry entry = EntryBuilder.entry().sessionId(session).shaftId("JADE_1").enteredAt(entered).durationMillis(600_000).build();
		nets.put(entry, net);
		return entry;
	}

	// 2 shafts, 20M + 10M, 1M outside, ends at +40 min
	private SessionSummary session() {
		JournalEntry a = shaft(START, START + 5 * 60_000, 20_000_000);
		JournalEntry b = shaft(START, START + 30 * 60_000, 10_000_000);
		MiningEntry mining = new MiningEntry(MiningEntry.VERSION, START, START + 2 * 60_000, Map.of("Flawed Jade Gemstone", 1L), false, null);
		return JournalStats.sessions(List.of(a, b), List.of(mining), List.of()).getFirst();
	}

	private static ConsumableUse use(long at, Consumable c, Double price, long session) {
		return new ConsumableUse(at, c.id(), price, session);
	}

	private static Spend spend(MoneySettings settings, ConsumableUse... uses) {
		return Spend.of(List.of(uses), settings, TODAY::get);
	}

	@Test
	void fileRoundTrip(@TempDir Path tmp) throws Exception {
		Path path = tmp.resolve(ConsumableUse.FILE);
		JsonLinesFile<ConsumableUse> file = new JsonLinesFile<>(path, ConsumableUse.class, ConsumableUse::complete, Runnable::run);
		assertEquals(List.of(), file.load().join(), "no file = no uses");
		ConsumableUse potato = use(START + 1000, Consumable.PRISTINE_POTATO, 240_000.0, START);
		ConsumableUse flask = use(START + 2000, Consumable.FIESTA_FLASK, null, START);
		file.append(potato);
		file.append(flask);
		assertEquals("{\"at\":1794754945000,\"id\":\"pristine_potato\",\"price\":240000.0,\"session\":1794754944000}",
				Files.readAllLines(path).getFirst());
		// a hand edit w/o its session is skipped, the rest stays
		Files.writeString(path, Files.readString(path) + "{\"at\":5,\"id\":\"filet_o_fortune\"}\n");
		JsonLinesFile<ConsumableUse> again = new JsonLinesFile<>(path, ConsumableUse.class, ConsumableUse::complete, Runnable::run);
		assertEquals(List.of(potato, flask), again.load().join());
		assertEquals(1, again.skipped());
	}

	@Test
	void usedInASessionIsItsAtOnce() {
		ConsumableLog log = new ConsumableLog();
		assertEquals(use(500, Consumable.FILET_O_FORTUNE, 155_000.0, START), log.used(Consumable.FILET_O_FORTUNE, 500, 155_000.0, START));
		assertEquals(0, log.waiting());
	}

	// pick 8: no session, the next one if it starts while the effect runs
	@Test
	void usedBeforeASessionGoesToTheNext() {
		ConsumableLog log = new ConsumableLog();
		assertNull(log.used(Consumable.PRISTINE_POTATO, 1000, 240_000.0, null));
		assertNull(log.used(Consumable.FIESTA_FLASK, 2000, null, null));
		assertEquals(List.of(), log.tick(null, c -> true), "still no session");
		// flask ran out before the session
		List<ConsumableUse> saved = log.tick(START, c -> c == Consumable.PRISTINE_POTATO);
		assertEquals(List.of(use(1000, Consumable.PRISTINE_POTATO, 240_000.0, START)), saved);
		assertEquals(0, log.waiting());
		assertEquals(List.of(), log.tick(START, c -> true));
	}

	@Test
	void effectGoneBeforeAnySessionCostsNothing() {
		ConsumableLog log = new ConsumableLog();
		log.used(Consumable.FILET_O_FORTUNE, 1000, 155_000.0, null);
		assertEquals(List.of(), log.tick(null, c -> false));
		assertEquals(0, log.waiting());
	}

	@Test
	void pricedAtUseThenToday() {
		MoneySettings settings = MoneySettings.DEFAULTS;
		Spend spend = spend(settings, use(START + 1000, Consumable.PRISTINE_POTATO, 240_000.0, START),
				use(START + 2000, Consumable.FILET_O_FORTUNE, null, START));
		assertEquals(List.of(new Spend.Use(START + 1000, Consumable.PRISTINE_POTATO, -240_000.0),
				new Spend.Use(START + 2000, Consumable.FILET_O_FORTUNE, -154_687.0)), spend.uses(START), "no saved price = todays");
		Spend today = spend(settings.withOldShafts(OldShafts.TODAY), use(START + 1000, Consumable.PRISTINE_POTATO, 240_000.0, START));
		assertEquals(-250_000, today.coins(START), 1e-9);
	}

	// open q 3: no market price, typed one or none
	@Test
	void noPriceIsNotCounted() {
		ConsumableUse flask = use(START + 1000, Consumable.FIESTA_FLASK, null, START);
		ConsumableUse potion = use(START + 2000, Consumable.COLD_RESISTANCE, null, START);
		Spend none = spend(MoneySettings.DEFAULTS, flask, potion);
		assertNull(none.coins(START));
		assertEquals(List.of(new Spend.Line(Consumable.COLD_RESISTANCE, 1, null), new Spend.Line(Consumable.FIESTA_FLASK, 1, null)),
				none.lines(List.of(START)));
		Spend typed = spend(MoneySettings.DEFAULTS.withFlaskPrice(300_000), flask, potion);
		assertEquals(-300_000, typed.coins(START), 1e-9);
	}

	@Test
	void dontCountLeavesThemOut() {
		Spend spend = spend(MoneySettings.DEFAULTS.withOwnMetal(OwnMetal.DONT_COUNT), use(START + 1000, Consumable.PRISTINE_POTATO, 240_000.0, START));
		assertSame(Spend.NONE, spend);
		assertEquals(30_000_000 + 1_000_000, new SessionMoney(valuer, Excluded.NONE, spend).of(session()).coins(), 1e-6);
	}

	@Test
	void ironmanAtNpcSellElseZero() {
		MoneySettings ironman = MoneySettings.DEFAULTS.withIronman(true).withOwnMetal(OwnMetal.DONT_COUNT);
		Spend spend = spend(ironman, use(START + 1000, Consumable.PRISTINE_POTATO, 240_000.0, START),
				use(START + 2000, Consumable.FILET_O_FORTUNE, 155_000.0, START));
		assertEquals(List.of(new Spend.Use(START + 1000, Consumable.PRISTINE_POTATO, -20_000.0), new Spend.Use(START + 2000, Consumable.FILET_O_FORTUNE, 0.0)),
				spend.uses(START));
	}

	@Test
	void sessionCosts() {
		SessionSummary session = session();
		Worth before = new SessionMoney(valuer, Excluded.NONE).of(session);
		Spend spend = spend(MoneySettings.DEFAULTS, use(START + 60_000, Consumable.PRISTINE_POTATO, 240_000.0, START),
				use(START + 61_000, Consumable.FILET_O_FORTUNE, 155_000.0, START),
				use(START + 62_000, Consumable.FILET_O_FORTUNE, 155_000.0, START),
				use(START + 5 * HOUR, Consumable.PRISTINE_POTATO, 240_000.0, START + 5 * HOUR));
		SessionMoney money = new SessionMoney(valuer, Excluded.NONE, spend);
		Worth after = money.of(session);
		assertEquals(-550_000, after.spent(), 1e-6);
		assertEquals(before.coins() - 550_000, after.coins(), 1e-6);
		assertEquals(before.shafts(), after.shafts(), "shaft coins stay");
		assertEquals(before.perShaft(), after.perShaft(), "coins per shaft stays");
		assertEquals(after.coins() / (before.moneyMillis() / (double) HOUR), after.perHour(), 1e-6);
		// type pbs: those shafts only
		assertNull(money.of(session, "JADE").spent());
		// breakdown, Net = the worth
		SessionMoney full = new SessionMoney(Valuer.of(e -> new ShaftValue(List.of(new Line(Part.MINED, "Fine Jade Gemstone", 1, nets.get(e))), List.of()),
				m -> List.of(new Line(Part.MINED, "Flawed Jade Gemstone", 1, 1_000_000.0))), Excluded.NONE, spend);
		MoneyStats stats = full.breakdown(session);
		assertEquals(List.of(new Spend.Line(Consumable.PRISTINE_POTATO, 1, -240_000.0), new Spend.Line(Consumable.FILET_O_FORTUNE, 2, -310_000.0)),
				stats.spent());
		assertEquals(after.coins(), stats.total(), 1e-6);
		assertEquals(-550_000, stats.costs(), 1e-6);
		assertEquals(after.coins(), full.breakdown(List.of(session), session.entries(), session.mining()).total(), 1e-6);
	}

	@Test
	void withoutTheFileNothingMoves() {
		SessionSummary session = session();
		Worth plain = new SessionMoney(valuer, Excluded.NONE).of(session);
		Worth empty = new SessionMoney(valuer, Excluded.NONE, Spend.of(List.of(), MoneySettings.DEFAULTS, TODAY::get)).of(session);
		assertEquals(plain, empty);
		assertNull(empty.spent());
	}

	// loops cut anywhere still add up, a use before the start counts in the 1st
	@Test
	void loopsAddUp() {
		SessionSummary session = session();
		Spend spend = spend(MoneySettings.DEFAULTS, use(START - 60_000, Consumable.PRISTINE_POTATO, 240_000.0, START),
				use(START + 20 * 60_000, Consumable.FILET_O_FORTUNE, 155_000.0, START));
		SessionMoney money = new SessionMoney(valuer, Excluded.NONE, spend);
		List<ShaftLoops.Loop> loops = ShaftLoops.of(session);
		List<Worth> parts = money.between(session, loops);
		assertEquals(-240_000, parts.get(0).spent(), 1e-6);
		assertEquals(-155_000, parts.get(1).spent(), 1e-6);
		Worth sum = Worth.NONE;
		for (Worth part : parts) sum = sum.plus(part);
		assertEquals(money.of(session).coins(), sum.coins(), 1e-6);
	}

	@Test
	void liveAndAllTime() {
		Spend spend = spend(MoneySettings.DEFAULTS, use(START + 1000, Consumable.PRISTINE_POTATO, 240_000.0, START),
				use(START - HOUR, Consumable.FILET_O_FORTUNE, 155_000.0, START - 2 * HOUR));
		SessionMoney money = new SessionMoney(valuer, Excluded.NONE, spend);
		Worth live = money.live(START, List.of(), List.of(), List.of(), 120_000, START + 600_000, null);
		assertEquals(-240_000, live.coins(), 1e-6);
		Worth saved = new Worth(5_000_000.0, null, null, 1, 1, 0, 0, 0);
		assertEquals(5_000_000 - 240_000 - 155_000, money.allTime(saved, Set.of(START - 2 * HOUR), START, List.of(), List.of(), null).coins(), 1e-6);
		assertEquals(5_000_000 - 155_000, money.allTime(saved, Set.of(START - 2 * HOUR), null, List.of(), List.of(), null).coins(), 1e-6);
	}

	@Test
	void hoverListsThem() {
		SessionSummary session = session();
		Spend spend = spend(MoneySettings.DEFAULTS, use(START + 60_000, Consumable.PRISTINE_POTATO, 240_000.0, START),
				use(START + 61_000, Consumable.FILET_O_FORTUNE, 155_000.0, START), use(START + 62_000, Consumable.FILET_O_FORTUNE, 155_000.0, START),
				use(START + 63_000, Consumable.FIESTA_FLASK, null, START));
		MoneyStats stats = new SessionMoney(Valuer.of(e -> new ShaftValue(List.of(new Line(Part.MINED, "Fine Jade Gemstone", 1, nets.get(e))), List.of()),
				m -> List.of()), Excluded.NONE, spend).breakdown(session);
		String text = String.join("\n", CoinBreakdown.session(stats, null, 0, null, MoneySettings.DEFAULTS, 10_000)).replaceAll("§.", "");
		assertTrue(text.contains("Spent -550.0k\n  Chilled Pristine Potato -240.0k\n  2x Filet O' Fortune -310.0k\n  Fiesta Flask no price\nNet"), text);
		String stats2 = String.join("\n", CoinBreakdown.detailed(stats, null, 0, false, null, 10_000)).replaceAll("§.", "");
		assertTrue(stats2.contains("Consumables -550.0k"), stats2);
	}
}
