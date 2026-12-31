package dev.skysurveyor.sell;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ItemRules.Sell;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SellPlan.Craft;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Row;
import dev.skysurveyor.sell.SellPlan.Way;
import dev.skysurveyor.sell.SellPlan.Ways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SellPlanTest {
	private static final double SETTING_TAX = 0.98875;
	private static final Ways DEFAULT = new Ways(true, false, 24, 12_500);
	private static final Ways NO_NPC = new Ways(false, false, 24, 12_500);
	private static final Ways OFFERS = new Ways(true, true, 24, 12_500);

	private final TextPatterns patterns = TextPatterns.defaults();
	private final SellPlan plan = new SellPlan();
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
		assertEquals(16_155_393, p.gain(), 2);
		assertEquals(290_949_494, p.total(), 2);
		assertEquals(102_646_796, p.sacksAfter(), 2);
		rows(p, List.of(new Expect("Onyx", Way.NPC, 18, 3_844_803, 57_232_402), new Expect("Peridot", Way.NPC, 15, 2_910_724, 47_178_137),
				new Expect("Jade", Way.INSTA, 11, 2_832_448, 27_269_492), new Expect("Amber", Way.INSTA, 8, 2_461_017, 20_980_131),
				new Expect("Topaz", Way.NPC, 6, 1_766_827, 17_010_828), new Expect("Aquamarine", Way.NPC, 5, 1_491_330, 17_902_220),
				new Expect("Sapphire", Way.INSTA, 4, 848_244, 10_588_074)));
	}

	@Test
	void npcOff() {
		Plan p = run(NO_NPC);
		assertEquals(10_792_189, p.gain(), 2);
		rows(p, List.of(new Expect("Jade", Way.INSTA, 11, 2_832_448, 27_269_492), new Expect("Amber", Way.INSTA, 8, 2_461_017, 20_980_131),
				new Expect("Onyx", Way.INSTA, 18, 1_526_322, 54_913_922), new Expect("Topaz", Way.INSTA, 6, 1_232_591, 16_476_591),
				new Expect("Peridot", Way.INSTA, 15, 1_027_861, 45_295_273), new Expect("Aquamarine", Way.INSTA, 5, 863_706, 17_274_597),
				new Expect("Sapphire", Way.INSTA, 4, 848_244, 10_588_074)));
	}

	@Test
	void offersOn() {
		Plan p = run(OFFERS);
		assertEquals(18_884_058, p.gain(), 2);
		rows(p, List.of(new Expect("Amber", Way.OFFER, 8, 3_888_679, 22_407_793), new Expect("Onyx", Way.NPC, 18, 3_844_803, 57_232_402),
				new Expect("Jade", Way.OFFER, 11, 3_683_817, 28_120_860), new Expect("Peridot", Way.NPC, 15, 2_910_724, 47_178_137),
				new Expect("Topaz", Way.NPC, 6, 1_766_827, 17_010_828), new Expect("Aquamarine", Way.NPC, 5, 1_491_330, 17_902_220),
				new Expect("Sapphire", Way.OFFER, 4, 1_297_878, 11_037_708)));
		assertEquals(0.08, row(p, "Jade").best().hours(), 0.005);
	}

	@Test
	void offersFromTheBooksOwnVolumes() {
		JsonObject bazaar = prices.getAsJsonObject("bazaar");
		PriceBook own = PriceBook.EMPTY.withBazaar(PriceBook.parseBazaar(bazaar), PriceBook.parseDepth(bazaar), weekly(prices), 1).withNpc(numbers(prices, "npc"));
		Plan p = plan.plan(held(), lore, false, Market.of(own, ItemIds.bundled(Map.of())), tax(), OFFERS, ItemRules.NONE);
		assertEquals(18_884_058, p.gain(), 2);
		assertEquals(Way.OFFER, row(p, "Amber").best().way());
	}

	@Test
	void slowerWayMustBeatSimplerByItsTime() {
		assertEquals(Way.OFFER, row(run(new Ways(true, true, 24, 170_000)), "Amber").best().way());
		assertEquals(Way.INSTA, row(run(new Ways(true, true, 24, 190_000)), "Amber").best().way());
	}

	@Test
	void offerTooSlowForTheWait() {
		Plan p = run(new Ways(true, true, 0.01, 12_500));
		assertTrue(p.rows().stream().noneMatch(row -> row.best().way() == Way.OFFER));
		assertEquals(16_155_393, p.gain(), 2);
	}

	@Test
	void offerWithoutVolumeIsNoOffer() {
		Plan p = plan.plan(held(), lore, false, Market.of(book, Map.of()), tax(), OFFERS, ItemRules.NONE);
		assertEquals(16_155_393, p.gain(), 2);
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
	void flawlessInInventoryNeedNoCraft() {
		Map<String, Long> held = new HashMap<>(held());
		held.put("Flawless Onyx Gemstone", 18L);
		held.put("Flawed Onyx Gemstone", 0L);
		held.put("Fine Onyx Gemstone", 53L);
		Plan p = plan.plan(held, null, false, market, tax(), DEFAULT, ItemRules.NONE);
		Row onyx = row(p, "Onyx");
		assertEquals(List.of(), onyx.best().crafts());
		assertEquals(0, onyx.toCraft());
		assertEquals(Way.NPC, onyx.best().way());
		assertEquals(18, onyx.best().count());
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
		Plan p = plan.plan(held(), null, false, market, 1, Ways.ironman(12_500), ItemRules.NONE);
		assertEquals(List.of(), p.rows());
		assertTrue(p.all().stream().allMatch(row -> row.options().stream().allMatch(o -> o.way() == Way.SACKS || o.way() == Way.NPC)));
	}

	@Test
	void emptyPlan() {
		Plan p = plan.plan(Map.of(), null, false, market, tax(), DEFAULT, ItemRules.NONE);
		assertEquals(List.of(), p.rows());
		assertEquals(0, p.gain());
		assertEquals(0, p.total());
	}

	@Test
	void otherItemsGetTheNpcCheck() {
		SellSacks lore = new SackText(patterns).sellLore(List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "",
				"§r §a139§7x §9 Fine Jasper Gemstone §7for §65,090,291 coins", "§r §a5,063§7x §aEnchanted Hard Stone §7for §62,780,600 coins",
				"§r §a76§7x §9 Fine Amber Gemstone §7for §62,261,087 coins", "§r §a68§7x §9 Fine Jade Gemstone §7for §61,879,166 coins",
				"§r §a59§7x §9 Fine Topaz Gemstone §7for §61,778,466 coins", "§r §a999§7x §9Enchanted Glacite §7for §61,727,770 coins",
				"§r §a5§7x §9Concentrated Stone §7for §61,509,022 coins", "§r §a1,144§7x §aTarantula Web §7for §61,061,174 coins",
				"§r §a24§7x §9 Fine Aquamarine Gemstone §7for §6876,079 coins", "§r §a22§7x §9 Fine Onyx Gemstone §7for §6805,075 coins",
				"§r §e195,441§7x §fOther items §7for §63,114,716 coins", "", "§7You earn: §622,626,008 coins"));
		Map<String, OrderBook> books = Map.of("ENCHANTED_GLACITE", new OrderBook(List.of(new OrderBook.Order(10_000, 1_804.8)), 1_928.4), "GLACITE",
				new OrderBook(List.of(new OrderBook.Order(1_000_000, 10.0)), 17.4), "ENCHANTED_HARD_STONE", new OrderBook(List.of(), 0.5));
		Map<String, Double> npc = Map.of("ENCHANTED_GLACITE", 1_920.0, "GLACITE", 12.0, "ENCHANTED_HARD_STONE", 576.0);
		Market withOthers = new Market(id -> books.containsKey(id) ? books.get(id) : book.orders(id), id -> npc.containsKey(id) ? npc.get(id) : book.npc(id),
				id -> null, name -> name.equals("Enchanted Hard Stone") ? "ENCHANTED_HARD_STONE" : market.ids().apply(name));
		double tax = SellPlan.tax(lore, SETTING_TAX);
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		Plan p = plan.plan(sacks.held(), lore, true, withOthers, tax, DEFAULT, ItemRules.NONE);
		Row glacite = row(p, "Enchanted Glacite");
		assertFalse(glacite.tiered());
		assertEquals(Way.NPC, glacite.best().way());
		assertEquals(999 * 1_920.0 - 1_727_770 * tax, glacite.gain(), 0.01);
		assertTrue(p.rows().contains(glacite));
		Row hardStone = row(p, "Enchanted Hard Stone");
		assertEquals(Way.SACKS, hardStone.best().way());
		assertFalse(p.rows().contains(hardStone));
		assertEquals(p.sacks() - glacite.baseline(), p.sacksAfter(), 0.01);
		assertTrue(plan.plan(sacks.held(), lore, true, withOthers, tax, NO_NPC, ItemRules.NONE).all().stream().allMatch(Row::tiered));
		Plan ruled = plan.plan(sacks.held(), lore, true, withOthers, tax, DEFAULT, ItemRules.NONE.withSell("ENCHANTED_GLACITE", ItemRules.Sell.INSTA_SELL));
		assertTrue(ruled.rows().stream().noneMatch(row -> row.gem().equals("Enchanted Glacite")));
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

	@Test
	void loreGoesStaleAfterASupercraft() {
		SellSacks onyx = lore("§r §a160§7x §9 Fine Onyx Gemstone §7for §65,912,256 coins", "", "§7You earn: §65,845,743 coins");
		double tax = SellPlan.tax(onyx, SETTING_TAX);
		SackBook sacks = new SackBook();
		sacks.sellSacks(onyx, 1);
		sacks.crafted((SackText.Crafted) new SackText(patterns).chat("§eYou Supercrafted §5\ue007 Flawless Onyx Gemstone§e!"), 2);
		Plan p = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), onyx, sacks.atLore(), true, market, tax, DEFAULT, ItemRules.NONE);
		Row row = row(p, "Onyx");
		assertEquals(Way.NPC, row.best().way());
		assertEquals(2, row.best().count());
		assertEquals(1, row.toCraft());
		OrderBook fine = book.orders("FINE_ONYX_GEM");
		double inSacks = (5_912_256 - fine.walk(160) + fine.walk(80)) * tax;
		double inInventory = book.orders("FLAWLESS_ONYX_GEM").walk(1) * tax;
		assertEquals(inSacks + inInventory, row.baseline(), 0.01);
		assertEquals(inInventory, row.inInventory(), 0.01);
		assertEquals(inSacks, p.sacks(), 0.01);
		assertEquals(2 * 3_072_000, p.total(), 0.01);
	}

	@Test
	void inventoryGemsAreNotInSellSacksNow() {
		SellSacks nothing = lore("§r §c0§7x §fRedstone Dust §7for §60.0 coins", "", "§7You earn: §60.0 coins");
		Plan p = plan.plan(Map.of(), Map.of("Flawless Onyx Gemstone", 5L), Set.of(), nothing, Map.of(), false, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(0, p.sacks(), 0.01);
		assertEquals(5 * 3_072_000, p.total(), 0.01);
		assertEquals(0, p.sacksAfter(), 0.01);
		assertEquals(Way.NPC, row(p, "Onyx").best().way());
	}

	@Test
	void craftedFlawlessStillNeedsItsSale() {
		SackBook sacks = new SackBook();
		sacks.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 80)), 1);
		Plan before = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), null, Map.of(), false, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals("Supercraft 1 Flawless Jade", SellAdviceTest.next(before, sacks.inventory(), 33, SackBook.Round.NONE).text());
		sacks.crafted((SackText.Crafted) new SackText(patterns).chat("§eYou Supercrafted §a\ue053 Flawless Jade Gemstone§e!"), 2);
		Plan after = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), null, Map.of(), false, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(List.of(), after.rows());
		assertEquals(SellAdvice.Kind.SELL_INVENTORY, SellAdviceTest.next(after, sacks.inventory(), 33, SackBook.Round.NONE).kind());
		assertEquals(before.total(), after.total(), 0.01);
	}

	@Test
	void noBuyersPastTheEndOfTheBook() {
		OrderBook one = new OrderBook(List.of(new OrderBook.Order(1, 2_700_000)), null, true);
		Market thin = new Market(id -> id.equals("FLAWLESS_JADE_GEM") ? one : book.orders(id), book::npc, id -> null, market.ids());
		Plan p = plan.plan(Map.of("Fine Jade Gemstone", 800L), null, false, thin, SETTING_TAX, NO_NPC, ItemRules.NONE);
		Row jade = row(p, "Jade");
		assertEquals(1, jade.best().count());
		assertEquals((2_700_000 + book.orders("FINE_JADE_GEM").walk(720)) * SETTING_TAX, jade.options().stream().filter(o -> o.way() == Way.INSTA && o.tier() == TierGroup.GEMS.top()).findFirst().orElseThrow().coins(), 0.01);
		OrderBook kept = new OrderBook(List.of(new OrderBook.Order(1, 2_700_000)), null, false);
		assertEquals(10 * 2_700_000, kept.walk(10), 0.01);
		assertEquals(2_700_000, one.walk(10), 0.01);
	}

	@Test
	void npcRuleNeverInstaSells() {
		ItemRules rules = ItemRules.NONE.withSell(ItemRules.gem("Jade"), Sell.NPC);
		Plan p = plan.plan(Map.of("Fine Jade Gemstone", 80L), null, false, market, SETTING_TAX, DEFAULT, rules);
		assertTrue(row(p, "Jade").options().stream().noneMatch(o -> o.way() == Way.INSTA));
		assertTrue(p.rows().stream().noneMatch(row -> row.best().way() == Way.INSTA));
	}

	@Test
	void emptyLoreLineNeedsNoPrice() {
		SellSacks onyx = lore("§r §a160§7x §9 Fine Onyx Gemstone §7for §65,912,256 coins", "§r §c0§7x §f Rough Onyx Gemstone §7for §60.0 coins", "",
				"§7You earn: §65,845,743 coins");
		Plan p = plan.plan(Map.of("Fine Onyx Gemstone", 160L), onyx, false, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(Way.NPC, row(p, "Onyx").best().way());
	}

	@Test
	void leftoversWalkTheBook() {
		OrderBook fine = new OrderBook(List.of(new OrderBook.Order(1, 50_000), new OrderBook.Order(500, 39_000)), null);
		Market thin = new Market(id -> id.equals("FINE_ONYX_GEM") ? fine : null, book::npc, id -> null, market.ids());
		Plan p = plan.plan(Map.of("Fine Onyx Gemstone", 159L), null, false, thin, 1, DEFAULT, ItemRules.NONE);
		assertEquals(List.of(), p.rows());
		SellPlan.Option npc = row(p, "Onyx").options().stream().filter(o -> o.way() == Way.NPC).findFirst().orElseThrow();
		assertEquals(3_072_000 + 50_000 + 78 * 39_000, npc.coins(), 0.01);
	}

	@Test
	void newTierCountsInSellSacksNow() {
		SellSacks flawed = lore("§r §a6,400§7x §a Flawed Onyx Gemstone §7for §62,800,000 coins", "", "§7You earn: §62,768,500 coins");
		double tax = SellPlan.tax(flawed, SETTING_TAX);
		SackBook sacks = new SackBook();
		sacks.gemSack(List.of(new SackText.Tier("Flawed Onyx Gemstone", 6_400), new SackText.Tier("Fine Onyx Gemstone", 0)), 1);
		sacks.sellSacks(flawed, 2);
		sacks.crafted(new SackText.Crafted("Fine Onyx Gemstone", 80, "Flawed Onyx Gemstone", 80, false), 3);
		Plan p = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), flawed, sacks.atLore(), true, market, tax, DEFAULT, ItemRules.NONE);
		assertEquals(book.orders("FINE_ONYX_GEM").walk(80) * tax, p.sacks(), 1);
		assertEquals(3_072_000, p.total(), 1);
		assertEquals(0, p.sacksAfter(), 1);
	}

	@Test
	void countReadAfterTheLoreIsNoChange() {
		SellSacks jade = lore("§r §a100§7x §9 Fine Jade Gemstone §7for §62,000,000 coins", "", "§7You earn: §61,977,500 coins");
		SackBook sacks = new SackBook();
		sacks.sellSacks(jade, 1);
		sacks.gemSack(List.of(new SackText.Tier("Fine Onyx Gemstone", 40)), 2);
		Plan p = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), jade, sacks.atLore(), true, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(1_977_500, p.sacks(), 0.01);
	}

	@Test
	void tierWithoutBuyersKeepsTheRow() {
		Market noRough = new Market(id -> id.equals("ROUGH_ONYX_GEM") ? new OrderBook(List.of(), 5.0) : book.orders(id), book::npc, id -> null, market.ids());
		Plan p = plan.plan(Map.of("Fine Onyx Gemstone", 800L, "Rough Onyx Gemstone", 1L), null, false, noRough, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(Way.NPC, p.rows().getFirst().best().way());
		assertEquals(10, p.rows().getFirst().best().count());
	}

	@Test
	void oneFlawlessIsWorthItsRecipe() {
		Plan p = plan.plan(Map.of("Fine Topaz Gemstone", 80L), null, false, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(1, p.rows().size());
		assertEquals(Way.NPC, p.rows().getFirst().best().way());
		assertEquals(122_786, p.gain(), 1);
	}

	@Test
	void aGainHasToBeatTheTimeItTakes() {
		Map<String, Long> held = Map.of("Fine Topaz Gemstone", 80L);
		for (double second : new double[] {14_000, 15_000}) {
			Plan p = plan.plan(held, null, false, market, SETTING_TAX, new Ways(true, false, 24, second), ItemRules.NONE);
			assertEquals(second < 14_600 ? 1 : 0, p.rows().size());
		}
		Plan started = plan.plan(held, Map.of("Flawless Topaz Gemstone", 1L), Set.of("Flawless Topaz Gemstone"), null, held, false, market, SETTING_TAX,
				new Ways(true, false, 24, 15_000), ItemRules.NONE);
		assertEquals(2, started.rows().getFirst().best().count());
	}

	@Test
	void tierWithoutAPriceKeepsTheRestOfTheGem() {
		Market noRough = new Market(id -> id.startsWith("ROUGH_") ? null : book.orders(id), book::npc, id -> null, market.ids());
		Plan p = plan.plan(Map.of("Rough Onyx Gemstone", 500L, "Fine Onyx Gemstone", 800L), null, false, noRough, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(10, p.rows().getFirst().best().count());
	}

	private SellSacks lore(String... lines) {
		List<String> all = new ArrayList<>(List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", ""));
		all.addAll(List.of(lines));
		return new SackText(patterns).sellLore(all);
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
			assertEquals(TierGroup.GEMS.top(), row.best().tier(), e.gem());
			assertEquals(e.count(), row.best().count(), e.gem());
			assertEquals(e.gain(), row.gain(), 2, e.gem());
			assertEquals(e.coins(), row.best().coins(), 2, e.gem());
		}
	}

	private static Row row(Plan p, String gem) {
		return p.all().stream().filter(row -> row.gem().equals(gem)).findFirst().orElseThrow();
	}

	static PriceBook book(JsonObject prices, boolean depth) {
		JsonObject bazaar = prices.getAsJsonObject("bazaar");
		Map<String, ItemPrice> top = PriceBook.parseBazaar(bazaar);
		PriceBook book = depth ? PriceBook.EMPTY.withBazaar(top, PriceBook.parseDepth(bazaar), 1) : PriceBook.EMPTY.withBazaar(top, 1);
		return book.withNpc(numbers(prices, "npc"));
	}

	static Map<String, Double> weekly(JsonObject prices) {
		return numbers(prices, "weekly");
	}

	private static Map<String, Double> numbers(JsonObject prices, String key) {
		Map<String, Double> out = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : prices.getAsJsonObject(key).entrySet()) out.put(e.getKey(), e.getValue().getAsDouble());
		return out;
	}

	static JsonObject load() {
		try (InputStream in = SellPlanTest.class.getResourceAsStream("/sell/prices-12-20.json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@Test
	void restOverTheCapStillSells() {
		SellSacks onyx = lore("§r §a71,680§7x §a Flawed Onyx Gemstone §7for §632,000,000 coins", "", "§7You earn: §631,640,000 coins");
		SackBook sacks = new SackBook();
		sacks.gemSack(List.of(new SackText.Tier("Flawed Onyx Gemstone", 143_360)), 1);
		sacks.sellSacks(onyx, 2);
		sacks.bazaarSold("Flawed Onyx Gemstone", 71_680, 3);
		double rest = book.orders("FLAWED_ONYX_GEM").walk(71_680) * SETTING_TAX;
		Plan none = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), sacks.sellSacks(), sacks.atLore(), true, market, SETTING_TAX,
				new Ways(true, false, 24, 1e12), ItemRules.NONE);
		assertEquals(rest, none.sacks(), 0.01);
		assertFalse(none.soldOut());
		Plan p = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), sacks.sellSacks(), sacks.atLore(), true, market, SETTING_TAX, DEFAULT,
				ItemRules.NONE);
		assertTrue(p.sacksAfter() >= -0.01);
	}

	@Test
	void craftedGemKeepsItsWay() {
		SackBook sacks = new SackBook();
		sacks.gemSack(List.of(new SackText.Tier("Fine Topaz Gemstone", 80)), 1);
		sacks.crafted(new SackText.Crafted("Flawless Topaz Gemstone", 1, "Fine Topaz Gemstone", 80, true), 2);
		Plan p = plan.plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), null, Map.of(), false, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertEquals(Way.NPC, p.rows().getFirst().best().way());
		assertEquals(89_039, p.gain(), 1);
		assertEquals(SellAdvice.Kind.SELL_NPC, SellAdviceTest.next(p, sacks.inventory(), 30, sacks.round()).kind());
	}

	@Test
	void craftsNoMoreThanTheBazaarBuys() {
		Market few = new Market(id -> id.equals("FLAWLESS_ONYX_GEM") ? new OrderBook(List.of(new OrderBook.Order(1, 3_500_000)), 4e6, true)
				: new OrderBook(List.of(new OrderBook.Order(1_000, 20_000)), 3e4, true), id -> null, id -> null, market.ids());
		Plan p = plan.plan(Map.of("Fine Onyx Gemstone", 160L), null, false, few, 1, NO_NPC, ItemRules.NONE);
		Row onyx = p.rows().getFirst();
		assertEquals(1, onyx.best().count());
		assertEquals(5_100_000, onyx.best().coins(), 0.01);
		assertEquals(List.of(new Craft("Flawless Onyx Gemstone", 1)), onyx.best().crafts());
		assertEquals(Map.of("Fine Onyx Gemstone", 80L), onyx.best().left());
	}

	@Test
	void lowerTiersStopWhereTheLastBuyerDoes() {
		Map<String, OrderBook> books = Map.of("FLAWED_ONYX_GEM", new OrderBook(List.of(new OrderBook.Order(100_000, 400)), null, true),
				"FINE_ONYX_GEM", new OrderBook(List.of(new OrderBook.Order(1_000, 20_000)), null, true),
				"FLAWLESS_ONYX_GEM", new OrderBook(List.of(new OrderBook.Order(1, 4_000_000)), null, true));
		Market one = new Market(books::get, id -> null, id -> null, id -> null);
		Row onyx = holding(Map.of("Flawed Onyx Gemstone", 12_800L), Map.of(), null, one, NO_NPC).rows().getFirst();
		assertEquals(6_560_000, onyx.best().coins(), 0.01);
		assertEquals(List.of(new Craft("Fine Onyx Gemstone", 80), new Craft("Flawless Onyx Gemstone", 1)), onyx.best().crafts());
	}

	@Test
	void anOfferPaysUntilAnotherWayPaysMore() {
		Plan p = run(OFFERS);
		Row jade = row(p, "Jade");
		assertEquals(Way.OFFER, jade.best().way());
		assertTrue(jade.offerPays(book.orders("FLAWLESS_JADE_GEM").offer() - SellPlan.OFFER_UNDERCUT, tax()));
		assertFalse(jade.offerPays(1_900_000, tax()));
		assertTrue(row(p, "Onyx").offerPays(1, tax()));
	}

	@Test
	void craftsUpToTheOrderThatStillPays() {
		Market falling = onyx(30_000, List.of(new OrderBook.Order(1, 3_500_000), new OrderBook.Order(1, 1_000_000)), null);
		Row onyx = holding(Map.of("Fine Onyx Gemstone", 160L), Map.of(), null, falling, NO_NPC).rows().getFirst();
		assertEquals(1, onyx.best().count());
		assertEquals(5_900_000, onyx.best().coins(), 0.01);
	}

	@Test
	void lowerTiersStillGoUpNextToAFlawless() {
		Market flawless = onyx(30_000, List.of(new OrderBook.Order(100, 3_500_000)), null);
		Market cheap = new Market(id -> id.equals("FLAWED_ONYX_GEM") ? new OrderBook(List.of(new OrderBook.Order(100_000, 100)), null, true) : flawless.orders().apply(id),
				flawless.npc(), flawless.weekly(), flawless.ids());
		Row row = holding(Map.of("Flawless Onyx Gemstone", 1L, "Flawed Onyx Gemstone", 5_600L), Map.of(), null, cheap, NO_NPC).rows().getFirst();
		assertEquals(3_500_000 + 70 * 30_000, row.best().coins(), 0.01);
	}

	@Test
	void nothingLeftToCraftIsNoGain() {
		Map<String, Long> sacks = Map.of("Fine Onyx Gemstone", 57L, "Flawed Onyx Gemstone", 40L);
		SellSacks lore = lore("§r §a57§7x §9 Fine Onyx Gemstone §7for §62,097,600 coins", "", "§7You earn: §62,097,600 coins");
		Set<String> started = Set.of("Flawless Onyx Gemstone");
		assertEquals(List.of(), plan.plan(sacks, Map.of(), started, lore, sacks, true, onyx(37_000, List.of(), null), 1, NO_NPC, ItemRules.NONE).rows());
	}

	@Test
	void aLoreWithoutBuyersBeatsOlderOrders() {
		Map<String, Long> sacks = Map.of("Fine Onyx Gemstone", 80L);
		SellSacks lore = lore("§r §c0§7x §9 Fine Onyx Gemstone §7for §60.0 coins", "", "§7You earn: §60.0 coins");
		Plan p = holding(sacks, Map.of(), lore, onyx(40_000, List.of(), 3_072_000.0), DEFAULT);
		assertEquals(0, p.sacks(), 0.01);
		assertEquals(Way.NPC, p.rows().getFirst().best().way());
		Plan mined = plan.plan(sacks, Map.of(), Set.of(), lore, Map.of(), true, onyx(40_000, List.of(), null), 1, NO_NPC, ItemRules.NONE);
		assertEquals(3_200_000, row(mined, "Onyx").baseline(), 0.01);
	}

	@Test
	void sellSacksNowDoesNotLoseWhatTheInventoryGains() {
		Market even = new Market(id -> id.equals("FLAWLESS_ONYX_GEM") ? new OrderBook(List.of(new OrderBook.Order(10, 2_000_000)), 4e6, true)
				: new OrderBook(List.of(new OrderBook.Order(1_000, 37_500)), 5e4, true), id -> 3e6, id -> null, market.ids());
		Map<String, Long> held = Map.of("Flawless Onyx Gemstone", 1L);
		Plan p = plan.plan(Map.of("Fine Onyx Gemstone", 80L), held, Set.of(), null, Map.of(), false, even, 1, DEFAULT, ItemRules.NONE);
		assertEquals(1_000_000, p.gain(), 0.01);
		assertEquals(0, SellAdvice.sacksLoss(p, item -> held.getOrDefault(item, 0L)), 0.01);
	}

	private static Market onyx(double fine, List<OrderBook.Order> flawless, Double npc) {
		OrderBook top = flawless == null ? null : new OrderBook(flawless, null, true);
		return new Market(id -> id.equals("FLAWLESS_ONYX_GEM") ? top : new OrderBook(List.of(new OrderBook.Order(1_000, fine)), null, true),
				id -> id.equals("FLAWLESS_ONYX_GEM") ? npc : null, id -> null, id -> null);
	}

	private Plan holding(Map<String, Long> sacks, Map<String, Long> inventory, SellSacks lore, Market market, Ways ways) {
		return plan.plan(sacks, inventory, Set.of(), lore, sacks, lore != null, market, 1, ways, ItemRules.NONE);
	}

	@Test
	void leftoversSellAtTheNewerPrice() {
		Map<String, Long> sacks = Map.of("Fine Onyx Gemstone", 159L);
		SellSacks lore = lore("§r §a159§7x §9\ue007 Fine Onyx Gemstone §7for §66,678,000 coins", "", "§7You earn: §66,678,000 coins");
		Plan p = holding(sacks, Map.of(), lore, onyx(48_000, List.of(), 3_072_000.0), DEFAULT);
		assertEquals(0, p.rows().size());
		assertEquals(3_072_000 + 79 * 42_000, p.all().getFirst().options().getLast().coins(), 0.01);
	}

	@Test
	void aBuyerOnlyBuysOnce() {
		Market one = onyx(30_000, List.of(new OrderBook.Order(1, 3_500_000)), null);
		assertEquals(1, holding(Map.of("Fine Onyx Gemstone", 160L), Map.of(), null, one, NO_NPC).rows().size());
		Market sold = one.without(Map.of("Flawless Onyx Gemstone", 1L));
		assertEquals(0, holding(Map.of("Fine Onyx Gemstone", 80L), Map.of(), null, sold, NO_NPC).rows().size());
	}

	@Test
	void aNpcRoundIsGreenInTheShop() {
		Market market = onyx(34_000, List.of(new OrderBook.Order(1, 3_200_000), new OrderBook.Order(1, 2_500_000)), 3_072_000.0);
		String flawless = "Flawless Onyx Gemstone";
		Plan p = holding(Map.of("Fine Onyx Gemstone", 80L), Map.of(flawless, 1L), null, market, DEFAULT);
		assertEquals(Way.NPC, p.rows().getFirst().best().way());
		assertFalse(SellAdvice.shop(flawless, 1, 1, market, DEFAULT).sell());
		assertTrue(SellAdvice.shop(p, flawless, 1, 1, market, DEFAULT).sell());
	}

	@Test
	void flawlessWithoutABazaarPriceStillGoesToAnNpc() {
		Map<String, Long> held = Map.of("Flawless Onyx Gemstone", 1L);
		Plan p = holding(Map.of(), held, null, onyx(36_000, null, 3_072_000.0), DEFAULT);
		assertEquals(SellAdvice.Kind.SELL_NPC, SellAdviceTest.next(p, held, 30, SackBook.Round.NONE).kind());
	}

	@Test
	void aGemNobodyBuysIsNoStep() {
		Map<String, Long> held = Map.of("Flawless Onyx Gemstone", 1L);
		Plan p = holding(Map.of(), held, null, onyx(36_000, List.of(), 3_072_000.0), NO_NPC);
		assertEquals(SellAdvice.Kind.SELL_SACKS, SellAdviceTest.next(p, held, 30, SackBook.Round.NONE).kind());
	}

	@Test
	void anNpcGemInYourInventoryCountsAtTheNpc() {
		ItemRules rules = ItemRules.NONE.withSell(ItemRules.gem("Jade"), Sell.NPC);
		Map<String, Long> jade = Map.of("Flawless Jade Gemstone", 3L);
		double npc = 3 * book.npc("FLAWLESS_JADE_GEM");
		Plan bazaar = plan.plan(Map.of(), jade, Set.of(), null, Map.of(), false, market, SETTING_TAX, DEFAULT, ItemRules.NONE);
		assertTrue(bazaar.total() > npc, "the Bazaar pays more");
		Plan p = plan.plan(Map.of(), jade, Set.of(), null, Map.of(), false, market, SETTING_TAX, DEFAULT, rules);
		assertEquals(SellAdvice.Kind.SELL_NPC, SellAdviceTest.next(p, jade, 33, SackBook.Round.NONE).kind());
		assertEquals(npc, p.total(), 0.01);
	}
}
