package dev.skysurveyor.sell;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.SackBook.Round;
import dev.skysurveyor.sell.SackText.Slot;
import dev.skysurveyor.sell.SellAdvice.Kind;
import dev.skysurveyor.sell.SellAdvice.Step;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Ways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SellAdviceTest {
	private static final List<String> INVENTORY_AMBER = List.of("§7Instantly sell any items in your", "§7inventory that can be sold on the", "§7Bazaar.", "",
			"§r §a1§7x §5 Flawless Amber Gemstone §7for §62,420,260 coins", "", "§7You earn: §62,393,032 coins", "", "§eClick to sell!");
	private static final List<String> INVENTORY_EGGS = List.of("§7Instantly sell any items in your", "§7inventory that can be sold on the", "§7Bazaar.", "",
			"§r §a2§7x §9Glacite Jewel §7for §6119,002 coins", "§r §c0§7x §5Corrupted Fragment §7for §60.0 coins", "", "§7You earn: §6237,610 coins",
			"§cSome items can't be sold!", "§7(Not enough orders)", "", "§eClick to sell!");
	private static final List<String> ONYX_PAGE = List.of("§8 Flawless Onyx Gemstone", "", "§7Inventory: §a18 items", "", "§7Amount: §a18§7x",
			"§7Total: §652,214,895 coins", "§8Current tax: 1.1%", "", "§bRight-Click to pick amount!", "§eClick to sell!");
	private static final List<String> ONYX_LOADING = List.of("§8 Flawless Onyx Gemstone", "", "§7Inventory: §a1 item", "", "§7Amount: §a1§7x",
			"§7Total: §8Loading...", "§8Current tax: 1.1%", "");
	private static final List<String> JADE_NONE = List.of("§8 Flawless Jade Gemstone", "", "§7Inventory: §cNone!", "", "§7Price per unit: §62,620,085 coins", "",
			"§8None to sell in your inventory!");

	private static final List<String> BAZAAR_PAGE = List.of("§aSearch", "§aSell Inventory Now", "§bSell Sacks Now", "§cClose", "§aManage Orders", "§aBazaar History",
			"§aBazaar Settings");
	private static final List<String> PRODUCT_PAGE = List.of("§aBuy Instantly", "§6Sell Instantly", "§aCreate Buy Order", "§6Create Sell Offer", "§aGo Back",
			"§aManage Orders", "§aView Graphs", "§aInstasell Ignore");
	private static final List<String> HEX_GEMS = List.of("§f Rough Amber Gemstone", "§a Flawed Amber Gemstone", "§aGo Back", "§cClose");

	private static final Ways NPC = new Ways(true, false, 24, 12_500);
	private static final Ways NO_NPC = new Ways(false, false, 24, 12_500);

	private final TextPatterns patterns = TextPatterns.defaults();
	private final SackText text = new SackText(patterns);
	private final JsonObject prices = SellPlanTest.load();
	private final PriceBook book = SellPlanTest.book(prices, true);
	private final Market market = Market.of(book, SellPlanTest.weekly(prices));
	private final SackText.SellSacks lore = text.sellSacks(SackBookTest.LORE_12_18);

	private Plan plan() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		return new SellPlan().plan(sacks.held(), lore, false, market, SellPlan.tax(lore, 0.98875), new Ways(true, false, 24, 12_500), ItemRules.NONE);
	}

	@Test
	void ignoredProductGetsItsOwnStep() {
		Plan p = plan();
		Map<String, Long> held = Map.of("Flawless Jade Gemstone", 1L);
		assertEquals(Kind.SELL_INVENTORY, next(p, held, 0, Round.NONE).kind());
		Step step = SellAdvice.next(p, item -> held.getOrDefault(item, 0L), 0, true, Map.of(), item -> item.equals("Flawless Jade Gemstone"), Round.NONE);
		assertEquals(new Step(Kind.SELL_INSTANTLY, 1, 0, "Flawless Jade Gemstone"), step);
		assertEquals("Sell 1 Flawless Jade with Sell Instantly", step.text());
		assertEquals("Sell 1 Jade with Sell Instantly", step.shortText());
	}

	@Test
	void shortSupercraftDropsTheTier() {
		assertEquals("Supercraft 11 of 18 Onyx", new Step(Kind.SUPERCRAFT, 11, 18, "Flawless Onyx Gemstone").shortText());
		assertEquals("Supercraft 896 Fine Onyx", new Step(Kind.SUPERCRAFT, 896, 896, "Fine Onyx Gemstone").shortText());
		assertEquals("Gemstones Sack", Step.of(Kind.OPEN_SACK).shortText());
	}

	@Test
	void itemRulesDecideShopEdgesAndWarnings() {
		Ways npcOn = new Ways(true, false, 24, 12_500);
		Ways npcOff = new Ways(false, false, 24, 12_500);
		ItemRules rules = ItemRules.NONE.withSell(ItemRules.gem("Onyx"), ItemRules.Sell.INSTA_SELL).withSell(ItemRules.gem("Jade"), ItemRules.Sell.NPC);
		assertTrue(SellAdvice.shop("Flawless Onyx Gemstone", 1, 0.98875, market, npcOn).sell());
		assertNull(SellAdvice.shop("Flawless Onyx Gemstone", 1, 0.98875, market, SellAdvice.ways("Flawless Onyx Gemstone", npcOn, rules, market)));
		assertFalse(SellAdvice.shop("Flawless Jade Gemstone", 1, 0.98875, market, npcOff).sell());
		assertTrue(SellAdvice.shop("Flawless Jade Gemstone", 1, 0.98875, market, SellAdvice.ways("Flawless Jade Gemstone", npcOff, rules, market)).sell());
		SackText.SellSacks onyx = text.sellLore(List.of("§7Instantly sell any items in your", "§7inventory that can be sold on the", "§7Bazaar.", "",
				"§r §a1§7x §5 Flawless Onyx Gemstone §7for §62,976,683 coins", "", "§7You earn: §62,943,195 coins", "", "§eClick to sell!"));
		assertTrue(SellAdvice.inventoryLoss(onyx, 0.98875, market.npc(), item -> true) > 0);
		assertEquals(0, SellAdvice.inventoryLoss(onyx, 0.98875, market.npc(), item -> SellAdvice.ways(item, npcOn, rules, market).npc()));
	}

	@Test
	void cappedLoreAsksForTheSack() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		assertFalse(sacks.counted());
		Step step = SellAdvice.next(plan(), item -> 0L, 33, sacks.counted(), Map.of(), item -> false, Round.NONE);
		assertEquals("Open your Gemstones Sack", step.text());
	}

	@Test
	void noGemsMeansNoGemstonesSackToOpen() {
		SackBook sacks = new SackBook();
		assertFalse(sacks.counted());
		sacks.sellSacks(text.sellLore(MIXED.stream().filter(line -> !line.contains("Sapphire")).toList()), 1);
		assertTrue(sacks.counted());
		sacks.sellSacks(text.sellLore(MIXED), 2);
		assertFalse(sacks.counted());
	}

	@Test
	void roundsFollowTheFreeSlots() {
		Plan p = plan();
		assertEquals("Supercraft 896 Fine Onyx", next(p, Map.of(), 33, Round.NONE).text());
		Plan fine = fine();
		assertEquals("Supercraft 11 of 18 Flawless Onyx", next(fine, Map.of(), 11, Round.NONE).text());
		assertEquals("Supercraft 18 Flawless Onyx", next(fine, Map.of(), 80, Round.NONE).text());
		Map<String, Long> crafted = Map.of("Flawless Onyx Gemstone", 18L, "Flawless Peridot Gemstone", 15L);
		Step sell = next(p, crafted, 0, Round.NONE);
		assertEquals(new Step(Kind.SELL_NPC, 33, 0, null), sell);
		assertEquals("Sell 33 to an NPC", sell.text());
		assertEquals("Free inventory slots", next(p, Map.of(), 0, Round.NONE).text());
	}

	@Test
	void sellsTheWholeRoundBeforeCraftingAgain() {
		Plan p = plan();
		Map<String, Long> held = Map.of("Flawless Onyx Gemstone", 12L, "Flawless Peridot Gemstone", 10L);
		assertEquals("Sell 22 to an NPC", next(p, held, 1, Round.SELLING).text());
		assertEquals("Sell 22 to an NPC", next(p, held, 25, Round.SELLING).text());
		assertEquals("Supercraft 11 of 18 Flawless Onyx", next(fine(), Map.of(), 11, Round.CRAFTING).text());
		assertEquals("Supercraft 896 Fine Onyx", next(p, Map.of(), 33, Round.SELLING).text());
		assertEquals("Sell 22 to an NPC", next(p, held, 3, Round.NONE).text());
		assertEquals(Kind.SUPERCRAFT, next(p, held, 25, Round.NONE).kind());
		assertEquals("Sell 22 to an NPC", next(p, held, 0, Round.CRAFTING).text());
	}

	@Test
	void hiddenGemsSellBeforeTheNextRound() {
		Map<String, Long> held = Map.of("Flawless Jade Gemstone", 10L);
		Plan p = new SellPlan().plan(Map.of("Fine Onyx Gemstone", 800L), held, Set.of(), null, Map.of(), false, market, 0.98875, NPC, ItemRules.NONE);
		assertTrue(p.rows().stream().noneMatch(row -> row.gem().equals("Jade")));
		assertEquals(Kind.SELL_INVENTORY, next(p, held, 1, Round.SELLING).kind());
		assertEquals(Kind.SELL_INVENTORY, next(p, held, 5, Round.NONE).kind());
		assertEquals(Kind.SUPERCRAFT, next(p, Map.of(), 11, Round.SELLING).kind());
	}

	@Test
	void npcOnlyGemNeverGoesToSellInventoryNow() {
		ItemRules rules = ItemRules.NONE.withSell(ItemRules.gem("Jade"), ItemRules.Sell.NPC);
		Map<String, Long> held = Map.of("Flawless Jade Gemstone", 1L);
		Plan p = new SellPlan().plan(Map.of(), held, Set.of(), null, Map.of(), false, market, 0.98875, NPC, rules);
		assertEquals(List.of(), p.rows());
		assertEquals(new Step(Kind.SELL_NPC, 1, 0, null), next(p, held, 30, Round.NONE));
	}

	static Step next(Plan p, Map<String, Long> held, int free, Round round) {
		return SellAdvice.next(p, item -> held.getOrDefault(item, 0L), free, true, Map.of(), item -> false, round);
	}

	private Plan fine() {
		return new SellPlan().plan(Map.of("Fine Onyx Gemstone", 1_493L), null, false, market, 0.98875, NPC, ItemRules.NONE);
	}

	private Plan crafted(Map<String, Long> held) {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		held.forEach((item, count) -> {
			for (int i = 0; i < count; i++) sacks.crafted(new SackText.Crafted(item, 1, item.replace("Flawless", "Fine"), 0, true), 1);
		});
		return new SellPlan().plan(sacks.held(), lore, false, market, SellPlan.tax(lore, 0.98875), new Ways(true, false, 24, 12_500), ItemRules.NONE);
	}

	@Test
	void sacksLineCountsGemsNotCrafted() {
		Plan p = plan();
		assertEquals(p.gain(), SellAdvice.sacksLoss(p, item -> 0L), 1);
		SellAdvice.Line line = SellAdvice.sacksLine(p, next(p, Map.of(), 33, Round.NONE), item -> 0L);
		assertEquals("16.2M less if you click now", line.text());
		assertFalse(line.good());
	}

	@Test
	void sacksLineIsGreenOnTheLastStep() {
		Plan crafted = new SellPlan().plan(Map.of(), Map.of("Flawless Onyx Gemstone", 5L), Set.of(), null, Map.of(), false, market, 0.98875,
				new Ways(true, false, 24, 12_500), ItemRules.NONE);
		assertEquals(1, crafted.rows().size());
		assertEquals(0, SellAdvice.sacksLoss(crafted, item -> 0L));
		Step sell = next(crafted, Map.of("Flawless Onyx Gemstone", 5L), 30, Round.NONE);
		assertEquals(Kind.SELL_NPC, sell.kind());
		assertNull(SellAdvice.sacksLine(crafted, sell, item -> 0L));
		SellAdvice.Line last = SellAdvice.sacksLine(crafted, next(crafted, Map.of(), 30, Round.NONE), item -> 0L);
		assertEquals(new SellAdvice.Line("last step", true), last);
		assertNull(SellAdvice.sacksLine(new Plan(List.of(), List.of(), 100, 0, true), new Step(Kind.SELL_SACKS, 0, 0, null), item -> 0L));
	}

	@Test
	void sellInventoryWarnsOnlyWhenTheNpcPaysMore() {
		assertEquals(0, SellAdvice.inventoryLoss(text.sellLore(INVENTORY_AMBER), 0.98875, book::npc, item -> true));
		assertEquals(0, SellAdvice.inventoryLoss(text.sellLore(INVENTORY_EGGS), 0.98875, book::npc, item -> true));
		List<String> onyx = List.of("§r §a7§7x §5 Flawless Onyx Gemstone §7for §620,536,818 coins", "", "§7You earn: §620,305,778.8 coins");
		double lost = SellAdvice.inventoryLoss(text.sellLore(onyx), 0.98875, book::npc, item -> true);
		assertEquals(7 * 3_072_000 - 20_305_778.8, lost, 1);
		assertEquals("NPC pays 1.2M more", SellAdvice.npcLine(lost).text());
		assertNull(SellAdvice.npcLine(0));
	}

	@Test
	void sellInstantlyUsesTheGamesTotal() {
		SackText.Instantly page = text.instantly(ONYX_PAGE);
		assertEquals(new SackText.Instantly("Flawless Onyx Gemstone", 18, 52_214_895.0), page);
		double lost = SellAdvice.instantlyLoss(page, 0.98875, book::orders, book::npc, item -> true);
		assertEquals(18 * 3_072_000 - 52_214_895, lost, 0.01);
		assertEquals("NPC pays 3.1M more", SellAdvice.npcLine(lost).text());
		SackText.Instantly loading = text.instantly(ONYX_LOADING);
		assertEquals(1, loading.count());
		assertNull(loading.total());
		assertTrue(SellAdvice.instantlyLoss(loading, 0.98875, book::orders, book::npc, item -> true) > 0);
		assertEquals(0, SellAdvice.instantlyLoss(text.instantly(JADE_NONE), 0.98875, book::orders, book::npc, item -> true));
	}

	@Test
	void bazaarKeysOnItsOwnSlots() {
		assertTrue(text.bazaar(slots(BAZAAR_PAGE)));
		assertTrue(text.bazaar(slots(PRODUCT_PAGE)));
		assertFalse(text.bazaar(slots(HEX_GEMS)));
		assertFalse(text.bazaar(slots(List.of("§aManage Orders"))));
		assertEquals(SackText.Button.SELL_SACKS, text.button("§bSell Sacks Now"));
		assertEquals(SackText.Button.SELL_INSTANTLY, text.button("§6Sell Instantly"));
		assertNull(text.button("§aCreate Sell Offer"));
	}

	private static List<Slot> slots(List<String> names) {
		return names.stream().map(name -> new Slot(name, List.of())).toList();
	}

	@Test
	void recipePageSaysWhatToSupercraft() {
		Plan p = plan();
		SellAdvice.Recipe fine = SellAdvice.recipe(p, "Fine Onyx Gemstone", 33);
		assertEquals("Onyx", fine.row().gem());
		assertEquals("Supercraft 896 Fine, then 18 Flawless", fine.text());
		assertTrue(fine.edge());
		SellAdvice.Recipe flawless = SellAdvice.recipe(p, "Flawless Onyx Gemstone", 10);
		assertEquals("Supercraft 896 Fine, then 10 of 18 Flawless", flawless.text());
		assertFalse(flawless.edge());
		assertEquals("Supercraft 896 Fine", SellAdvice.recipe(p, "Fine Onyx Gemstone", 0).text());
		assertNull(SellAdvice.recipe(p, "Fine Ruby Gemstone", 33));
		assertNull(SellAdvice.recipe(p, "Enchanted Glacite", 33));
	}

	@Test
	void recipePageEdgeOnlyOnTheNextCraft() {
		Plan crafted = new SellPlan().plan(Map.of("Fine Onyx Gemstone", 1_493L), null, false, market, 0.98875, new Ways(true, false, 24, 12_500),
				ItemRules.NONE);
		SellAdvice.Recipe page = SellAdvice.recipe(crafted, "Flawless Onyx Gemstone", 33);
		assertEquals("Supercraft 18 Flawless", page.text());
		assertTrue(page.edge());
		SellAdvice.Recipe full = SellAdvice.recipe(crafted, "Flawless Onyx Gemstone", 0);
		assertEquals("Free inventory slots", full.text());
		assertFalse(full.edge());
		assertFalse(SellAdvice.recipe(crafted, "Fine Onyx Gemstone", 33).edge());
	}

	@Test
	void shopEdges() {
		double tax = SellPlan.tax(lore, 0.98875);
		SellAdvice.Shop onyx = SellAdvice.shop("Flawless Onyx Gemstone", 18, tax, market, NPC);
		assertTrue(onyx.sell());
		assertEquals(new SellAdvice.Line("sell here", true), onyx.line());
		SellAdvice.Shop jade = SellAdvice.shop("Flawless Jade Gemstone", 11, tax, market, NPC);
		assertFalse(jade.sell());
		assertTrue(jade.line().text().matches("Bazaar pays [\\d.]+[kM]? more"), jade.line().text());
		assertNull(SellAdvice.shop("Flawless Onyx Gemstone", 18, tax, market, NO_NPC));
		assertFalse(SellAdvice.shop("Flawless Jade Gemstone", 11, tax, market, NO_NPC).sell());
		assertNull(SellAdvice.shop("Sword of Bad Health", 1, tax, market, NPC));
		assertEquals("Sell the 33 green here", SellAdvice.shopStep(33).text());
	}

	@Test
	void shopMenuNamesCarryACount() {
		assertEquals("Flawless Onyx Gemstone", SackText.item("§5\ue007 Flawless Onyx Gemstone §8x1"));
		assertEquals("Enchanted Glacite", SackText.item("§9Enchanted Glacite §8x1,024"));
	}

	@Test
	void everyHeldGemGetsAnEdgeInAShop() {
		Plan p = offers(Map.of("Flawless Jade Gemstone", 11L, "Fine Jade Gemstone", 160L, "Flawless Onyx Gemstone", 1L, "Fine Onyx Gemstone", 160L));
		Ways ways = new Ways(true, true, 24, 12_500);
		assertTrue(SellAdvice.shop(p, "Flawless Onyx Gemstone", 1, 0.98875, market, NPC).sell());
		assertTrue(SellAdvice.shop(p, "Fine Onyx Gemstone", 160, 0.98875, market, NPC).sell());
		assertFalse(SellAdvice.shop(p, "Flawless Jade Gemstone", 11, 0.98875, market, ways).sell());
		assertFalse(SellAdvice.shop(p, "Fine Jade Gemstone", 160, 0.98875, market, ways).sell());
		for (String gem : List.of("Jade", "Amber", "Topaz", "Sapphire", "Onyx", "Aquamarine", "Peridot")) {
			for (String tier : List.of("Flawless", "Fine")) {
				String item = tier + " " + gem + " Gemstone";
				Plan alone = new SellPlan().plan(Map.of(item, 1L), null, false, market, 0.98875, NPC, ItemRules.NONE);
				assertNotNull(SellAdvice.shop(alone, item, 1, 0.98875, market, NPC), item);
			}
		}
	}

	@Test
	void aGemWithoutABazaarPriceGetsItsNpcEdge() {
		Market missing = new Market(id -> null, id -> 3_072_000.0, id -> null, market.ids());
		String onyx = "Flawless Onyx Gemstone";
		Plan p = new SellPlan().plan(Map.of(), Map.of(onyx, 1L), Set.of(), null, Map.of(), false, missing, 1, NPC, ItemRules.NONE);
		assertTrue(SellAdvice.shop(p, onyx, 1, 1, missing, NPC).sell());
	}

	@Test
	void theStepIsTheCraftOpenGoesTo() {
		Market fine = new Market(id -> id.equals("FINE_ONYX_GEM") ? new OrderBook(List.of(new OrderBook.Order(1_000, 100_000)), null, true) : new OrderBook(List.of(), null, true),
				id -> null, id -> null, market.ids());
		Plan p = new SellPlan().plan(Map.of("Rough Onyx Gemstone", 64_000L), null, false, fine, 1, NO_NPC, ItemRules.NONE);
		Step step = next(p, Map.of(), 30, SackBook.Round.NONE);
		assertEquals(List.of("Flawed Onyx Gemstone", 800L), List.of(step.item(), step.count()));
	}

	@Test
	void shopSaysWhenASellOfferPaysMore() {
		Market calm = new Market(id -> new OrderBook(List.of(new OrderBook.Order(2_900_000, 50)), 3_400_000.0), id -> 3_072_000.0, id -> 50_000.0, market.ids());
		Ways ways = new Ways(true, true, 24, 12_500);
		Plan p = new SellPlan().plan(Map.of("Flawless Onyx Gemstone", 5L), null, false, calm, 0.98875, ways, ItemRules.NONE);
		SellAdvice.Shop onyx = SellAdvice.shop(p, "Flawless Onyx Gemstone", 5, 0.98875, calm, ways);
		assertFalse(onyx.sell());
		assertTrue(onyx.line().text().startsWith("Sell offer pays "), onyx.line().text());
	}

	@Test
	void rowHoverShowsEveryWay() {
		Plan p = plan();
		SellPlan.Row onyx = p.rows().stream().filter(row -> row.gem().equals("Onyx")).findFirst().orElseThrow();
		List<SellAdvice.Tip> tip = SellAdvice.rowTip(onyx);
		assertEquals("§7Onyx", tip.get(0).left());
		assertEquals("§7597 Fine, 71,680 Flawed", tip.get(1).left());
		assertTrue(tip.get(2).gap());
		assertEquals("§71 §fSupercraft 896 Fine, then 18 Flawless", tip.get(3).left());
		assertEquals("§72 §fSell 18 Flawless to an NPC", tip.get(4).left());
		assertEquals("§753 Fine left for Sell Sacks Now", tip.get(5).left());
		assertTrue(tip.get(6).gap());
		List<SellAdvice.Tip> ways = tip.subList(7, tip.size());
		assertEquals("§eNPC as Flawless", ways.getFirst().left());
		assertTrue(ways.getFirst().right().startsWith("§6"));
		assertTrue(ways.stream().anyMatch(way -> way.left().equals("§7Sell Sacks Now")));
		assertTrue(ways.stream().anyMatch(way -> way.left().equals("§7Insta-sell as Fine")));
		assertEquals(ways.size(), ways.stream().map(SellAdvice.Tip::left).distinct().count());
	}

	private Plan offers(Map<String, Long> held) {
		return new SellPlan().plan(held, null, false, market, 0.98875, new Ways(true, true, 24, 12_500), ItemRules.NONE);
	}

	@Test
	void sellOfferStepThenClaim() {
		Map<String, Long> held = Map.of("Flawless Onyx Gemstone", 18L, "Flawless Amber Gemstone", 8L, "Flawless Jade Gemstone", 11L);
		Plan all = offers(held);
		assertEquals(Kind.SELL_NPC, next(all, held, 30, Round.NONE).kind());
		Map<String, Long> noOnyx = Map.of("Flawless Amber Gemstone", 8L, "Flawless Jade Gemstone", 11L);
		Step amber = next(offers(noOnyx), noOnyx, 30, Round.NONE);
		assertEquals("Sell offer 8 Flawless Amber", amber.text());
		assertEquals("Offer 8 Flawless Amber", amber.shortText());
		Map<String, Long> jade = Map.of("Flawless Jade Gemstone", 11L);
		assertEquals("Sell offer 11 Flawless Jade", next(offers(jade), jade, 30, Round.NONE).text());
		Plan done = offers(Map.of());
		assertEquals("Claim the Flawless Amber offer",
				SellAdvice.next(done, item -> 0L, 30, true, Map.of("Flawless Amber Gemstone", 8L), item -> false, Round.NONE).text());
		assertEquals("Claim your sell offers",
				SellAdvice.next(done, item -> 0L, 30, true, Map.of("Flawless Amber Gemstone", 8L, "Flawless Jade Gemstone", 11L), item -> false, Round.NONE).text());
		assertEquals(Kind.SELL_SACKS, next(done, Map.of(), 30, Round.NONE).kind());
		assertEquals(Kind.SELL_SACKS, SellAdvice.next(offers(jade), item -> 0L, 30, true, Map.of("Flawless Amber Gemstone", 8L), item -> false, Round.NONE).kind());
	}

	@Test
	void slowOfferGreyedInTheHover() {
		Plan p = new SellPlan().plan(Map.of("Flawless Onyx Gemstone", 18L), null, false, market, 0.98875, new Ways(true, true, 0.1, 12_500),
				ItemRules.NONE);
		SellPlan.Row onyx = p.all().getFirst();
		SellPlan.Option offer = onyx.options().stream().filter(o -> o.way() == SellPlan.Way.OFFER).findFirst().orElseThrow();
		assertTrue(offer.slow());
		assertEquals(18 / (10_208 / 168.0), offer.hours(), 1e-9);
		List<SellAdvice.Tip> tip = SellAdvice.rowTip(onyx);
		assertTrue(tip.stream().anyMatch(t -> t.left().equals("§8Sell offer as Flawless about 18 min") && t.right().startsWith("§8")), tip.toString());
		Plan jade = offers(Map.of("Flawless Jade Gemstone", 11L));
		List<SellAdvice.Tip> fast = SellAdvice.rowTip(jade.rows().getFirst());
		assertTrue(fast.stream().anyMatch(t -> t.left().equals("§eSell offer as Flawless §7about 5 min")), fast.toString());
	}

	private static final List<String> MIXED = List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "",
			"§r §a45§7x §9Enchanted Gold Block §7for §63,409,434 coins", "§r §a5,100§7x §aEnchanted Gold Ingot §7for §62,335,290 coins",
			"§r §a63§7x §9\ue051 Fine Sapphire Gemstone §7for §62,013,726 coins", "§r §e151,100§7x §fOther items §7for §65,841,492 coins", "",
			"§7You earn: §613,446,941 coins", "§cSome items can't be sold!", "§7(Not enough orders)", "", "§eClick to sell!");

	private Plan gold(SackBook sacks, double second) {
		Map<String, Double> npc = Map.of("ENCHANTED_GOLD_BLOCK", 76_800.0, "ENCHANTED_GOLD", 480.0);
		Map<String, OrderBook> books = Map.of("ENCHANTED_GOLD_BLOCK", new OrderBook(List.of(new OrderBook.Order(1_000, 75_765.1)), null), "ENCHANTED_GOLD",
				new OrderBook(List.of(new OrderBook.Order(100_000, 457.9)), null));
		Map<String, String> ids = Map.of("Enchanted Gold Block", "ENCHANTED_GOLD_BLOCK", "Enchanted Gold Ingot", "ENCHANTED_GOLD");
		Market now = new Market(id -> books.containsKey(id) ? books.get(id) : market.orders().apply(id),
				id -> npc.containsKey(id) ? npc.get(id) : market.npc().apply(id), id -> null, ids::get);
		return new SellPlan().plan(sacks.sackCounts(), sacks.inventory(), sacks.started(), sacks.sellSacks(), sacks.atLore(), true, now, 0.98875,
				new Ways(true, false, 24, second), ItemRules.NONE);
	}

	@Test
	void npcItemsComeOutOfTheSacksFirst() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(text.sellLore(MIXED), 1);
		Plan p = gold(sacks, 5_000);
		assertEquals(List.of("Enchanted Gold Block"), p.rows().stream().map(SellPlan.Row::gem).toList());
		Step step = next(p, Map.of(), 30, Round.NONE);
		assertEquals("Take 45 Enchanted Gold Block out of your sacks", step.text());
		assertEquals("sacks", SellGo.go(p, step, SellGo.Where.BAZAAR, null).command());
		assertNull(SellGo.go(p, step, SellGo.Where.SACKS, null));
		assertEquals(Kind.FREE_SLOTS, next(p, Map.of(), 0, Round.NONE).kind());
		assertEquals("Sell 45 to an NPC", next(p, Map.of("Enchanted Gold Block", 45L), 29, Round.NONE).text());
	}

	@Test
	void everyInventoryFullHasToBeWorthTheTrip() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(text.sellLore(MIXED), 1);
		SellPlan.Row ingot = gold(sacks, 3_000).rows().getFirst();
		assertEquals("Enchanted Gold Ingot", ingot.gem());
		assertEquals(5_100 * 480.0 - 2_335_290 * 0.98875, ingot.gain(), 0.01);
		assertEquals("Take 1,920 Enchanted Gold Ingot out of your sacks", next(gold(sacks, 3_000), Map.of(), 30, Round.NONE).text());
		assertTrue(gold(sacks, 4_000).rows().stream().noneMatch(row -> row.gem().equals("Enchanted Gold Ingot")));
	}

	@Test
	void nothingLeftAfterSellSacksNow() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(text.sellLore(MIXED), 1);
		assertEquals(Kind.SELL_SACKS, next(gold(sacks, 1e9), Map.of(), 30, Round.NONE).kind());
		sacks.bazaarSold("Enchanted Gold Ingot", 5_100, 2);
		sacks.bazaarSold("Hard Stone", 30_725, 2);
		sacks.bazaarSold("Enchanted Gold Block", 45, 2);
		sacks.bazaarSold("Fine Sapphire Gemstone", 63, 2);
		Plan sold = gold(sacks, 12_500);
		assertEquals(0, sold.total(), 0.01);
		assertEquals("Nothing left to sell", next(sold, Map.of(), 30, Round.NONE).text());
		sacks.sellSacks(text.sellLore(MIXED), 3);
		assertEquals(Kind.DONE, next(gold(sacks, 12_500), Map.of(), 30, Round.NONE).kind());
		sacks.sellSacks(text.sellLore(List.of("§r §c0§7x §9Suspicious Scrap §7for §60.0 coins", "", "§7You earn: §60.0 coins", "§cSome items can't be sold!")), 4);
		assertEquals(Kind.DONE, next(gold(sacks, 12_500), Map.of(), 30, Round.NONE).kind());
		assertEquals(Kind.SELL_SACKS, next(new SellPlan().plan(Map.of(), null, false, market, 0.98875, NPC, ItemRules.NONE), Map.of(), 30, Round.NONE).kind());
	}

	@Test
	void inventorySaleLeavesTheSacksAlone() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(text.sellLore(MIXED), 1);
		sacks.inventory(Map.of("Enchanted Gold Block", 45L), 0);
		sacks.bazaarSold("Enchanted Gold Block", 45, 2);
		assertEquals(Kind.SELL_SACKS, next(gold(sacks, 1e9), Map.of(), 30, Round.NONE).kind());
	}

	@Test
	void aboutHours() {
		assertEquals("about 1 min", SellAdvice.about(0.001));
		assertEquals("about 5 min", SellAdvice.about(0.08));
		assertEquals("about 30 h", SellAdvice.about(30.2));
		assertEquals("about 3 days", SellAdvice.about(70));
	}

	@Test
	void ironmanShopsOnlyAskTheNpc() {
		SellAdvice.Shop jade = SellAdvice.shop("Flawless Jade Gemstone", 11, 0.98875, market, Ways.ironman(12_500));
		assertTrue(jade.sell());
		assertEquals(11 * 4.0 * 512_000, jade.more(), 1e-6);
		assertNull(SellAdvice.shop("Sword of Bad Health", 1, 0.98875, market, Ways.ironman(12_500)));
	}
}
