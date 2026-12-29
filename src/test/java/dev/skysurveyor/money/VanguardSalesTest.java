package dev.skysurveyor.money;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.ShaftLoops;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.IoThread;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanguardSalesTest {
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final long START = 1_794_754_944_000L;
	private static final long MIN = 60_000;
	private static final MoneySettings ON = MoneySettings.DEFAULTS.withVanguardSales(true);

	private static final String MENU_TITLE = "§rYou                  Player299";
	private static final List<VanguardSales.Item> MENU = List.of(
			new VanguardSales.Item(0, "§610M coins", List.of("§7Lump-sum amount", "", "§6Total Coins Offered:", "§710M", "§8(10,000,000)")),
			new VanguardSales.Item(4, "§7⇦ Your stuff", List.of("§7Their stuff ⇨")),
			new VanguardSales.Item(5, "§667 coins", List.of("§7Lump-sum amount", "", "§6Total Coins Offered:", "§767")),
			new VanguardSales.Item(36, "§6Coins transaction", List.of("", "§7Daily limit: §a0§7/10B", "", "§eClick to add gold!")),
			new VanguardSales.Item(41, "§ePending their confirm",
					List.of("§7Trading with §b[MVP§6+§b] Player299§7.", "§7Waiting for them to confirm...")));
	private static final String DONE = "§6Trade completed with §b[MVP§6+§b] Player299§6!";
	private static final String IN_67 = "§r §a§l+ §667 coins";
	private static final String OUT_10M = "§r §c§l- §610M coins";
	private static final String OUT_6M = "§r §c§l- §66M coins";
	private static final String DONE_187 = "§6Trade completed with §b[MVP§6+§b] Player187§6!";
	private static final String OUT_HIDE = "§r §c§l- §848x §9Enchanted Rabbit Hide";
	private static final String IN_BOOK = "§r §a§l+ §81x §fEnchanted Book";
	private static final String IN_ONYX = " + 1x  Flawless Onyx Gemstone";

	private static final Function<String, Double> NO_PRICE = item -> null;

	private final Map<JournalEntry, Double> nets = new HashMap<>();

	private static JournalEntry shaft(long session, long entered, String... corpses) {
		List<Corpse> list = new ArrayList<>();
		for (String type : corpses) list.add(new Corpse(type, true));
		return EntryBuilder.entry().sessionId(session).shaftId("TUNG_1").enteredAt(entered).durationMillis(10 * MIN).corpses(list).build();
	}

	private static String clean(String legacy) {
		return TextPatterns.clean(legacy);
	}

	@Test
	void aSaleMovesChanges(@TempDir Path dir) {
		LiveSettings settings = new LiveSettings();
		settings.start(dir, Runnable::run);
		settings.change(s -> s.withMoney(ON));
		IoThread io = new IoThread("test");
		LiveMoney money = new LiveMoney(settings, io);
		money.start(dir, "test", Set::of);
		JournalEntry vanguard = shaft(START, START, "Vanguard");
		money.onShaftLeft(vanguard);
		CompletableFuture<Void> loaded = new CompletableFuture<>();
		io.execute(() -> loaded.complete(null));
		loaded.join();
		long at = vanguard.endedAt() + MIN;
		money.onTradeChat(DONE, at);
		int before = money.changes();
		money.onTradeChat(IN_67, at + 10);
		assertEquals(1, money.sales(START).size());
		assertEquals(before + 1, money.changes());
		money.close();
		io.close();
	}

	@Test
	void aSaleTheFileWasBusyForGoesInOnQuit(@TempDir Path dir) throws Exception {
		LiveSettings settings = new LiveSettings();
		settings.start(dir, Runnable::run);
		settings.change(m -> m.withMoney(ON));
		LiveMoney money = new LiveMoney(settings, Runnable::run);
		money.start(dir, "test", Set::of);
		JournalEntry vanguard = shaft(START, START, "Vanguard");
		money.onShaftLeft(vanguard);
		Path busy = Files.createDirectory(dir.resolve(Sale.FILE));
		money.onTradeChat(DONE, vanguard.endedAt() + MIN);
		money.onTradeChat(IN_67, vanguard.endedAt() + MIN + 10);
		assertEquals(1, money.unwrittenLines());
		Files.delete(busy);
		money.close();
		assertEquals(0, money.unwrittenLines());
		assertEquals(1, Files.readAllLines(busy).size());
	}

	@Test
	void patternsOnRealLines() {
		assertEquals("Player299", PATTERNS.match("trade.done", clean(DONE)).group("name"));
		assertEquals("Player187", PATTERNS.match("trade.done", clean(DONE_187)).group("name"));
		assertEquals("67", PATTERNS.match("trade.coins_in", clean(IN_67)).group("amount"));
		assertEquals("10M", PATTERNS.match("trade.coins_out", clean(OUT_10M)).group("amount"));
		assertEquals("6M", PATTERNS.match("trade.coins_out", clean(OUT_6M)).group("amount"));
		assertNull(PATTERNS.match("trade.coins_in", clean(OUT_10M)));
		assertNull(PATTERNS.match("trade.coins_out", clean(IN_67)));
		assertNull(PATTERNS.match("trade.coins_out", clean(OUT_HIDE)));
		assertNull(PATTERNS.match("trade.coins_in", clean(IN_BOOK)));
		assertEquals("Player299", PATTERNS.match("trade.menu", clean(MENU_TITLE)).group("name"));
		assertEquals("10M", PATTERNS.match("trade.menu_coins", clean("§610M coins")).group("amount"));
		assertNull(PATTERNS.match("trade.menu_coins", clean("§6Coins transaction")));
		assertEquals("10,000,000", PATTERNS.match("trade.menu_exact", clean("§8(10,000,000)")).group("coins"));
	}

	@Test
	void amounts() {
		assertEquals(67, VanguardSales.amount("67"));
		assertEquals(10_000_000, VanguardSales.amount("10M"));
		assertEquals(6_000_000, VanguardSales.amount("6M"));
		assertEquals(2_500_000, VanguardSales.amount("2.5M"));
		assertEquals(250_000, VanguardSales.amount("250k"));
		assertEquals(1_200_000_000, VanguardSales.amount("1.2B"), 1e-3);
		assertEquals(1_500, VanguardSales.amount("1,500"));
		assertEquals(1_000_000, VanguardSales.step("10M"));
		assertEquals(100_000, VanguardSales.step("2.5M"), 1e-6);
		assertEquals(1, VanguardSales.step("67"));
	}

	@Test
	void realTradeAfterAVanguard() {
		VanguardSales sales = new VanguardSales(PATTERNS);
		JournalEntry vanguard = shaft(START, START, "Lapis", "Vanguard");
		sales.onShaftLeft(vanguard);
		long left = vanguard.endedAt();
		assertTrue(sales.onMenu(MENU_TITLE, MENU));
		assertNull(sales.onChat(DONE, left + MIN, 3, NO_PRICE));
		assertEquals(new Sale(left + MIN + 2, START, 67, START), sales.onChat(IN_67, left + MIN + 2, 3, NO_PRICE));
		assertEquals(new Sale(left + MIN + 3, START, -10_000_000, START), sales.onChat(OUT_10M, left + MIN + 3, 3, NO_PRICE));
		assertNull(sales.onChat(DONE, left + 16 * MIN, 3, NO_PRICE));
		assertNull(sales.onChat(OUT_6M, left + 16 * MIN + 1, 3, NO_PRICE));
	}

	@Test
	void itemsOnlyTradeSellsNothing() {
		VanguardSales sales = new VanguardSales(PATTERNS);
		JournalEntry vanguard = shaft(START, START, "Vanguard");
		sales.onShaftLeft(vanguard);
		long at = vanguard.endedAt() + MIN;
		assertNull(sales.onChat(DONE_187, at, 3, NO_PRICE));
		assertNull(sales.onChat(OUT_HIDE, at + 4, 3, NO_PRICE));
		assertNull(sales.onChat(IN_BOOK, at + 5, 3, NO_PRICE));
	}

	@Test
	void receivedItemsCountAtTheirPrice() {
		VanguardSales sales = new VanguardSales(PATTERNS);
		JournalEntry vanguard = shaft(START, START, "Vanguard");
		sales.onShaftLeft(vanguard);
		long at = vanguard.endedAt() + MIN;
		Function<String, Double> price = item -> item.equals("Flawless Onyx Gemstone") ? 3_072_000.0 : null;
		assertNull(sales.onChat(DONE_187, at, 3, price));
		assertEquals(new Sale(at + 16, START, 3_072_000, START), sales.onChat(IN_ONYX, at + 16, 3, price));
		assertNull(sales.onChat(DONE_187, at + 100, 3, price));
		assertNull(sales.onChat(IN_BOOK, at + 105, 3, price), "no price");
		assertNull(sales.onChat(OUT_HIDE, at + 106, 3, price), "given away");
		assertNull(sales.onChat(DONE_187, at + 200, 3, price));
		assertNull(sales.onChat(OUT_HIDE, at + 204, 3, price));
		assertNull(sales.onChat(IN_ONYX, at + 205, 3, price), "a swap");
	}

	@Test
	void windowEdges() {
		JournalEntry vanguard = shaft(START, START, "Vanguard");
		long left = vanguard.endedAt();
		assertEquals(67, trade(vanguard, left + 3 * MIN, 3).coins(), "just in");
		assertNull(trade(vanguard, left + 3 * MIN + 1, 3), "just out");
		assertEquals(67, trade(vanguard, left + 9 * MIN, 10).coins(), "10 min setting");
		assertEquals(67, trade(vanguard, left, 3).coins(), "right as u leave");
		assertNull(trade(vanguard, left - 1, 3), "before leaving");
		assertNull(trade(vanguard, left + MIN, 0), "setting off");
		assertNull(trade(shaft(START, START, "Lapis", "Umber"), left + MIN, 3), "no vanguard");
		assertNull(trade(shaft(START, START), left + MIN, 3), "no corpses");
	}

	@Test
	void latestVanguardWins() {
		VanguardSales sales = new VanguardSales(PATTERNS);
		JournalEntry first = shaft(START, START, "Vanguard");
		JournalEntry second = shaft(START, START + 20 * MIN, "Vanguard");
		sales.onShaftLeft(first);
		sales.onShaftLeft(second);
		sales.onShaftLeft(shaft(START, START + 31 * MIN, "Lapis"));
		sales.onChat(DONE, second.endedAt() + MIN, 3, NO_PRICE);
		assertEquals(second.enteredAt(), sales.onChat(IN_67, second.endedAt() + MIN + 2, 3, NO_PRICE).shaft());
	}

	private static Sale trade(JournalEntry shaft, long at, int minutes) {
		VanguardSales sales = new VanguardSales(PATTERNS);
		sales.onShaftLeft(shaft);
		sales.onChat(DONE, at, minutes, NO_PRICE);
		return sales.onChat(IN_67, at + 2, minutes, NO_PRICE);
	}

	@Test
	void coinLinesOnlyRightAfterTheDoneLine() {
		VanguardSales sales = new VanguardSales(PATTERNS);
		JournalEntry vanguard = shaft(START, START, "Vanguard");
		sales.onShaftLeft(vanguard);
		long at = vanguard.endedAt() + MIN;
		assertNull(sales.onChat(IN_67, at, 3, NO_PRICE), "no done line");
		sales.onChat(DONE, at, 3, NO_PRICE);
		assertNull(sales.onChat(IN_67, at + VanguardSales.LINES_MILLIS + 1, 3, NO_PRICE));
	}

	@Test
	void exactOrChatAmount() {
		JournalEntry vanguard = shaft(START, START, "Vanguard");
		long at = vanguard.endedAt() + MIN;
		assertEquals(-10_000_000, sale(vanguard, null, null, OUT_10M, at).coins());
		assertEquals(-10_000_000, sale(vanguard, "§rYou                  Player187", MENU, OUT_10M, at).coins());
		List<VanguardSales.Item> exact = List.of(new VanguardSales.Item(5, "§610M coins", List.of("§8(10,420,000)")));
		assertEquals(10_420_000, sale(vanguard, MENU_TITLE, exact, "§r §a§l+ §610M coins", at).coins());
		assertEquals(2_549_000, sale(vanguard, MENU_TITLE, List.of(new VanguardSales.Item(6, "§62.5M coins", List.of("§8(2,549,000)"))),
				"§r §a§l+ §62.5M coins", at).coins());
		List<VanguardSales.Item> off = List.of(new VanguardSales.Item(5, "§65M coins", List.of("§8(5,000,000)")));
		assertEquals(10_000_000, sale(vanguard, MENU_TITLE, off, "§r §a§l+ §610M coins", at).coins());
		assertEquals(67, sale(vanguard, MENU_TITLE, MENU, IN_67, at).coins());
		assertNull(sale(vanguard, MENU_TITLE, List.of(), "§r §a§l+ §610M coins", at + 10 * MIN));
	}

	private static Sale sale(JournalEntry shaft, String title, List<VanguardSales.Item> menu, String line, long at) {
		VanguardSales sales = new VanguardSales(PATTERNS);
		sales.onShaftLeft(shaft);
		if (title != null) sales.onMenu(title, menu);
		sales.onChat(DONE, at, 3, NO_PRICE);
		return sales.onChat(line, at + 2, 3, NO_PRICE);
	}

	@Test
	void notATradeMenu() {
		VanguardSales sales = new VanguardSales(PATTERNS);
		assertFalse(sales.onMenu("Glacite Mineshaft", MENU));
		assertFalse(sales.onMenu("You", MENU));
	}

	@Test
	void fileRoundTrip(@TempDir Path tmp) throws Exception {
		Path path = tmp.resolve(Sale.FILE);
		JsonLinesFile<Sale> file = new JsonLinesFile<>(path, Sale.class, Sale::complete, Runnable::run);
		assertEquals(List.of(), file.load().join(), "no file = no sales");
		Sale in = new Sale(START + 1000, START, 10_000_000, START);
		Sale out = new Sale(START + 2000, START, -67, START);
		file.append(in);
		file.append(out);
		assertEquals("{\"at\":1794754945000,\"shaft\":1794754944000,\"coins\":1.0E7,\"session\":1794754944000}", Files.readAllLines(path).getFirst());
		Files.writeString(path, Files.readString(path) + "{\"at\":5,\"coins\":3.0}\n");
		JsonLinesFile<Sale> again = new JsonLinesFile<>(path, Sale.class, Sale::complete, Runnable::run);
		assertEquals(List.of(in, out), again.load().join());
		assertEquals(1, again.skipped());
	}

	private SessionSummary session() {
		JournalEntry a = shaft(START, START + 5 * MIN, "Vanguard");
		JournalEntry b = shaft(START, START + 30 * MIN, "Lapis");
		nets.put(a, 20_000_000.0);
		nets.put(b, 10_000_000.0);
		return JournalStats.sessions(List.of(a, b), List.of(), List.of()).getFirst();
	}

	private Valuer valuer() {
		return Valuer.of(e -> ShaftValues.of(new Line(Part.MINED, "Fine Jade Gemstone", 1, nets.get(e))), m -> List.of());
	}

	private static Spend sold(MoneySettings settings, Sale... sales) {
		return Spend.NONE.withSales(Sales.of(List.of(sales), settings));
	}

	@Test
	void sessionSums() {
		SessionSummary session = session();
		Spend spend = sold(ON, new Sale(START + 17 * MIN, START + 5 * MIN, 12_000_000, START),
				new Sale(START + 42 * MIN, START + 5 * MIN, -2_000_000, START));
		SessionMoney money = new SessionMoney(valuer(), Excluded.NONE, spend);
		Worth plain = new SessionMoney(valuer(), Excluded.NONE).of(session);
		Worth worth = money.of(session);
		assertEquals(10_000_000, worth.sold(), 1e-6);
		assertEquals(plain.coins() + 10_000_000, worth.coins(), 1e-6);
		assertEquals(plain.perHour() * (40_000_000.0 / 30_000_000), worth.perHour(), 1e-3);
		assertEquals(plain.shafts(), worth.shafts());
		assertEquals(plain.perShaft(), worth.perShaft());
		assertNull(money.of(session, "TUNG").sold());
		MoneyStats stats = money.breakdown(session);
		assertEquals(worth.coins(), stats.total(), 1e-6);
		assertEquals(30_000_000 + 10_000_000, stats.income(), 1e-6);
		assertEquals(0, stats.costs(), 1e-6);
		assertEquals(worth.coins(), money.breakdown(List.of(session), session.entries(), session.mining()).total(), 1e-6);
		assertEquals(0, MoneyStats.tax(stats, new SessionMoney(valuer(), Excluded.NONE).breakdown(session.entries(), session.mining())), 1e-6);
	}

	@Test
	void anExcludedShaftTakesItsSaleOut() {
		SessionSummary session = session();
		JournalEntry vanguard = session.entries().get(0);
		JournalEntry other = session.entries().get(1);
		Sale sale = new Sale(START + 17 * MIN, vanguard.enteredAt(), 12_000_000, START);
		SessionMoney out = new SessionMoney(valuer(), Excluded.of(Set.of(vanguard.enteredAt())), sold(ON, sale));
		assertNull(out.of(session).sold());
		assertEquals(10_000_000, out.of(session).coins(), 1e-6);
		assertNull(out.between(session, session.start(), session.end()).sold());
		assertEquals(10_000_000, out.breakdown(session).total(), 1e-6);
		assertNull(out.sold(List.of(START)));
		assertEquals(0, out.paidAfter(START, START), 1e-6);
		assertEquals(12_000_000, out.sold(vanguard), 1e-6, "its own row");
		SessionMoney keeps = new SessionMoney(valuer(), Excluded.of(Set.of(other.enteredAt())), sold(ON, sale));
		assertEquals(12_000_000, keeps.of(session).sold(), 1e-6);
	}

	@Test
	void eachShaftShowsItsOwnSale() {
		SessionSummary session = session();
		JournalEntry vanguard = session.entries().get(0);
		JournalEntry lapis = session.entries().get(1);
		Spend spend = sold(ON, new Sale(START + 17 * MIN, START + 5 * MIN, 4_000_000, START), new Sale(START + 18 * MIN, START + 5 * MIN, 3_000_000, START));
		SessionMoney money = new SessionMoney(valuer(), Excluded.NONE, spend);
		assertEquals(27_000_000, money.withSales(vanguard), 1e-6);
		assertEquals(10_000_000, money.withSales(lapis), 1e-6);
		assertEquals(20_000_000, new SessionMoney(valuer(), Excluded.NONE, sold(MoneySettings.DEFAULTS, new Sale(START + 17 * MIN, START + 5 * MIN, 4_000_000, START))).withSales(vanguard), 1e-6);
	}

	@Test
	void settingOffOrNoFileNothingMoves() {
		SessionSummary session = session();
		Worth plain = new SessionMoney(valuer(), Excluded.NONE).of(session);
		assertEquals(plain, new SessionMoney(valuer(), Excluded.NONE, sold(MoneySettings.DEFAULTS)).of(session));
		assertFalse(MoneySettings.DEFAULTS.vanguardSalesOn(), "off by default");
		Spend off = sold(MoneySettings.DEFAULTS, new Sale(START + 17 * MIN, START + 5 * MIN, 12_000_000, START));
		assertEquals(plain, new SessionMoney(valuer(), Excluded.NONE, off).of(session));
	}

	@Test
	void loopsAddUp() {
		SessionSummary session = session();
		Spend spend = sold(ON, new Sale(START + 17 * MIN, START + 5 * MIN, 12_000_000, START),
				new Sale(START + 50 * MIN, START + 30 * MIN, 3_000_000, START));
		SessionMoney money = new SessionMoney(valuer(), Excluded.NONE, spend);
		List<Worth> parts = money.between(session, ShaftLoops.of(session));
		Worth sum = Worth.NONE;
		for (Worth part : parts) sum = sum.plus(part);
		assertEquals(15_000_000, sum.sold(), 1e-6);
		assertEquals(money.of(session).coins(), sum.coins(), 1e-6);
	}

	@Test
	void liveAndAllTime() {
		Spend spend = sold(ON, new Sale(START + 15 * MIN, START, 8_000_000, START),
				new Sale(START - 50 * MIN, START - 2 * 3_600_000, 1_000_000, START - 2 * 3_600_000));
		SessionMoney money = new SessionMoney(valuer(), Excluded.NONE, spend);
		Worth live = money.live(START, List.of(), List.of(), List.of(), 120_000, START + 20 * MIN, null);
		assertEquals(8_000_000, live.coins(), 1e-6);
		Worth saved = new Worth(5_000_000.0, null, null, 1, 1, 0, 0, 0, null, null);
		assertEquals(14_000_000, money.allTime(saved, Set.of(START - 2 * 3_600_000), START, List.of(), List.of(), null).coins(), 1e-6);
	}

	@Test
	void hoverLine() {
		SessionSummary session = session();
		MoneyStats stats = new SessionMoney(valuer(), Excluded.NONE,
				sold(ON, new Sale(START + 17 * MIN, START + 5 * MIN, 12_000_000, START))).breakdown(session);
		String text = String.join("\n", CoinBreakdown.session(stats, null, 0, null, MoneySettings.DEFAULTS, 10_000)).replaceAll("§.", "");
		assertTrue(text.contains("Shafts +30.0M\n"), text);
		assertTrue(text.contains("Vanguard sales +12.0M\n"), text);
		assertTrue(text.contains("Earned +42.0M"), text);
		String detailed = String.join("\n", CoinBreakdown.detailed(stats, null, 0, false, null, 10_000)).replaceAll("§.", "");
		assertTrue(detailed.contains("Vanguard sales +12.0M"), detailed);
		assertTrue(CoinBreakdown.sources(stats, 10_000).stream().anyMatch(s -> s.name().equals("Vanguard sales")));
	}
}
