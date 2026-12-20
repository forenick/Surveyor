package dev.skysurveyor.sell;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ItemRules.Sell;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SellPlan.Craft;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Round;
import dev.skysurveyor.sell.SellPlan.Row;
import dev.skysurveyor.sell.SellPlan.Way;
import dev.skysurveyor.sell.SellPlan.Ways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SellPlanTest {
	private static final double SETTING_TAX = 0.98875;
	private static final Ways DEFAULT = new Ways(true, false, 24, 100_000);
	private static final Ways NO_NPC = new Ways(false, false, 24, 100_000);
	private static final Ways OFFERS = new Ways(true, true, 24, 100_000);

	private final TextPatterns patterns = TextPatterns.defaults();
	private final SellPlan plan = new SellPlan(patterns);
	private final SellSacks lore = new SackText(patterns).sellSacks(SackBookTest.LORE_12_18);
	private final JsonObject prices = load();
	private final PriceBook book = book(prices, true);
	private final Market market = Market.of(book, weekly(prices));

	private record Expect(String gem, Way way, long count, double gain, double coins) {
	}

	@Test
	void sameDayDefault() {
		Plan p = run(DEFAULT);
		assertEquals(274_794_101, p.sacks(), 2);
		assertEquals(16_155_399, p.gain(), 2);
		assertEquals(290_949_500, p.total(), 2);
		assertEquals(67, p.flawless());
		assertEquals(102_646_802, p.sacksAfter(), 2);
		rows(p, List.of(new Expect("Onyx", Way.NPC, 18, 3_844_803, 57_232_402), new Expect("Peridot", Way.NPC, 15, 2_910_724, 47_178_137),
				new Expect("Jade", Way.INSTA, 11, 2_832_448, 27_269_492), new Expect("Amber", Way.INSTA, 8, 2_461_018, 20_980_132),
				new Expect("Topaz", Way.NPC, 6, 1_766_832, 17_010_832), new Expect("Aquamarine", Way.NPC, 5, 1_491_330, 17_902_220),
				new Expect("Sapphire", Way.INSTA, 4, 848_245, 10_588_075)));
	}

	@Test
	void npcOff() {
		Plan p = run(NO_NPC);
		assertEquals(10_792_196, p.gain(), 2);
		rows(p, List.of(new Expect("Jade", Way.INSTA, 11, 2_832_448, 27_269_492), new Expect("Amber", Way.INSTA, 8, 2_461_018, 20_980_132),
				new Expect("Onyx", Way.INSTA, 18, 1_526_322, 54_913_922), new Expect("Topaz", Way.INSTA, 6, 1_232_596, 16_476_596),
				new Expect("Peridot", Way.INSTA, 15, 1_027_861, 45_295_273), new Expect("Aquamarine", Way.INSTA, 5, 863_706, 17_274_597),
				new Expect("Sapphire", Way.INSTA, 4, 848_245, 10_588_075)));
	}

	@Test
	void offersOn() {
		Plan p = run(OFFERS);
		assertEquals(18_884_064, p.gain(), 2);
		rows(p, List.of(new Expect("Amber", Way.OFFER, 8, 3_888_680, 22_407_794), new Expect("Onyx", Way.NPC, 18, 3_844_803, 57_232_402),
				new Expect("Jade", Way.OFFER, 11, 3_683_817, 28_120_860), new Expect("Peridot", Way.NPC, 15, 2_910_724, 47_178_137),
				new Expect("Topaz", Way.NPC, 6, 1_766_832, 17_010_832), new Expect("Aquamarine", Way.NPC, 5, 1_491_330, 17_902_220),
				new Expect("Sapphire", Way.OFFER, 4, 1_297_879, 11_037_709)));
		assertEquals(67, p.flawless());
		assertEquals(0.08, row(p, "Jade").best().hours(), 0.005);
	}

	@Test
	void slowerWayMustBeatSimplerByMinGain() {
		Plan p = run(new Ways(true, true, 24, 1_000_000));
		assertEquals(Way.INSTA, row(p, "Jade").best().way());
		assertEquals(Way.OFFER, row(p, "Amber").best().way());
		assertEquals(Way.INSTA, row(p, "Topaz").best().way());
		assertEquals(Way.NPC, row(p, "Onyx").best().way());
		assertTrue(p.rows().stream().noneMatch(row -> row.gem().equals("Sapphire")));
	}

	@Test
	void offerTooSlowForTheWait() {
		Plan p = run(new Ways(true, true, 0.01, 100_000));
		assertTrue(p.rows().stream().noneMatch(row -> row.best().way() == Way.OFFER));
		assertEquals(16_155_399, p.gain(), 2);
	}

	@Test
	void offerWithoutVolumeIsNoOffer() {
		Plan p = plan.plan(held(), lore, false, Market.of(book, Map.of()), tax(), OFFERS, ItemRules.NONE);
		assertEquals(16_155_399, p.gain(), 2);
	}

	@Test
	void craftsFromHeldCounts() {
		Plan p = run(DEFAULT);
		Row onyx = row(p, "Onyx");
		assertEquals(List.of(new Craft("Fine Onyx Gemstone", 896), new Craft("Flawless Onyx Gemstone", 18)), onyx.best().crafts());
		assertEquals(Map.of("Fine Onyx Gemstone", 53L), onyx.best().left());
		Row peridot = row(p, "Peridot");
		assertEquals(List.of(new Craft("Fine Peridot Gemstone", 399), new Craft("Flawless Peridot Gemstone", 15)), peridot.best().crafts());
		assertEquals(Map.of("Flawed Peridot Gemstone", 1L, "Fine Peridot Gemstone", 30L), peridot.best().left());
	}

	@Test
	void sackScreenCountBeatsCappedLine() {
		SackBook sacks = new SackBook();
		sacks.gemSack(List.of(new SackText.Tier("Flawed Onyx Gemstone", 100_000), new SackText.Tier("Fine Onyx Gemstone", 597)), 1);
		sacks.sellSacks(lore, 2);
		Plan p = plan.plan(sacks.held(), lore, true, market, tax(), DEFAULT, ItemRules.NONE);
		Row onyx = row(p, "Onyx");
		assertEquals(List.of(new Craft("Fine Onyx Gemstone", 1_250), new Craft("Flawless Onyx Gemstone", 23)), onyx.best().crafts());
		assertEquals(Map.of("Fine Onyx Gemstone", 7L), onyx.best().left());
		OrderBook flawed = book.orders("FLAWED_ONYX_GEM");
		double expected = (30_545_551 + 21_671_456 + flawed.walk(100_000) - flawed.walk(71_680)) * tax();
		assertEquals(expected, onyx.baseline(), 0.01);
	}

	@Test
	void roundsFitFreeSlots() {
		Plan p = run(DEFAULT);
		List<Round> rounds = p.rounds(33);
		assertEquals(3, rounds.size());
		Round first = rounds.getFirst();
		assertEquals(33, first.craft());
		assertEquals(67, first.toCraft());
		assertEquals(Map.of(Way.NPC, 33L), first.sells());
		assertEquals(List.of("Onyx", "Peridot"), first.parts().stream().map(part -> part.row().gem()).toList());
		Round second = rounds.get(1);
		assertEquals(33, second.craft());
		assertEquals(Map.of(Way.INSTA, 22L, Way.NPC, 11L), second.sells());
		assertEquals(3, second.parts().getLast().craft());
		assertEquals(1, rounds.get(2).craft());
		assertEquals(Map.of(Way.INSTA, 1L), rounds.get(2).sells());
	}

	@Test
	void flawlessInInventoryNeedNoCraft() {
		Map<String, Long> held = new HashMap<>(held());
		held.put("Flawless Onyx Gemstone", 18L);
		held.put("Flawed Onyx Gemstone", 0L);
		held.put("Fine Onyx Gemstone", 53L);
		Plan p = plan.plan(held, null, false, market, tax(), DEFAULT, ItemRules.NONE);
		Row onyx = row(p, "Onyx");
		assertEquals(List.of(), onyx.best().crafts());
		assertEquals(0, onyx.toCraft());
		Round round = p.round(0);
		assertNotNull(round);
		assertEquals(Map.of(Way.NPC, 18L), round.sells());
	}

	@Test
	void itemRuleWins() {
		ItemRules rules = ItemRules.NONE.withSell(ItemRules.gem("Onyx"), Sell.INSTA_SELL);
		Plan p = plan.plan(held(), lore, false, market, tax(), DEFAULT, rules);
		assertEquals(Way.INSTA, row(p, "Onyx").best().way());
		assertEquals(Way.NPC, row(p, "Peridot").best().way());
	}

	@Test
	void ironmanSellsToNpcOnly() {
		Plan p = plan.plan(held(), null, false, market, 1, Ways.ironman(100_000), ItemRules.NONE);
		assertEquals(List.of(), p.rows());
		assertTrue(p.all().stream().allMatch(row -> row.options().stream().allMatch(o -> o.way() == Way.SACKS || o.way() == Way.NPC)));
	}

	@Test
	void emptyPlan() {
		Plan p = plan.plan(Map.of(), null, false, market, tax(), DEFAULT, ItemRules.NONE);
		assertEquals(List.of(), p.rows());
		assertEquals(0, p.gain());
		assertEquals(0, p.total());
		assertEquals(List.of(), p.rounds(30));
	}

	@Test
	void taxFromLoreBeforeSetting() {
		assertEquals(SETTING_TAX, SellPlan.tax(lore, 0.5), 1e-8);
		assertEquals(0.5, SellPlan.tax(null, 0.5));
	}

	@Test
	void depthFallsBackToTopOrder() {
		PriceBook top = book(prices, false);
		OrderBook onyx = top.orders("FLAWED_ONYX_GEM");
		assertEquals(1, onyx.orders().size());
		assertEquals(445.7 * 71_680, onyx.walk(71_680), 0.01);
		assertEquals(12, book.orders("FLAWED_ONYX_GEM").orders().size());
		assertEquals(546.3, book.orders("FLAWED_ONYX_GEM").offer());
	}

	private Plan run(Ways ways) {
		return plan.plan(held(), lore, false, market, tax(), ways, ItemRules.NONE);
	}

	private double tax() {
		return SellPlan.tax(lore, SETTING_TAX);
	}

	private Map<String, Long> held() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		return sacks.held();
	}

	private static void rows(Plan p, List<Expect> expected) {
		assertEquals(expected.size(), p.rows().size());
		for (int i = 0; i < expected.size(); i++) {
			Expect e = expected.get(i);
			Row row = p.rows().get(i);
			assertEquals(e.gem(), row.gem());
			assertEquals(e.way(), row.best().way(), e.gem());
			assertEquals(SellPlan.FLAWLESS, row.best().tier(), e.gem());
			assertEquals(e.count(), row.best().count(), e.gem());
			assertEquals(e.gain(), row.gain(), 2, e.gem());
			assertEquals(e.coins(), row.best().coins(), 2, e.gem());
		}
	}

	private static Row row(Plan p, String gem) {
		return p.all().stream().filter(row -> row.gem().equals(gem)).findFirst().orElseThrow();
	}

	private static PriceBook book(JsonObject prices, boolean depth) {
		JsonObject bazaar = prices.getAsJsonObject("bazaar");
		Map<String, ItemPrice> top = PriceBook.parseBazaar(bazaar);
		PriceBook book = depth ? PriceBook.EMPTY.withBazaar(top, PriceBook.parseDepth(bazaar), 1) : PriceBook.EMPTY.withBazaar(top, 1);
		return book.withNpc(numbers(prices, "npc"));
	}

	private static Map<String, Double> weekly(JsonObject prices) {
		return numbers(prices, "weekly");
	}

	private static Map<String, Double> numbers(JsonObject prices, String key) {
		Map<String, Double> out = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : prices.getAsJsonObject(key).entrySet()) out.put(e.getKey(), e.getValue().getAsDouble());
		return out;
	}

	private static JsonObject load() {
		try (InputStream in = SellPlanTest.class.getResourceAsStream("/sell/prices-12-20.json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
