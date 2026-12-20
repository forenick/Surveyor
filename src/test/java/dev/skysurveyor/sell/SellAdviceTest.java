package dev.skysurveyor.sell;

import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.SackText.Slot;
import dev.skysurveyor.sell.SellAdvice.Kind;
import dev.skysurveyor.sell.SellAdvice.Step;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Ways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

	private final TextPatterns patterns = TextPatterns.defaults();
	private final SackText text = new SackText(patterns);
	private final SellAdvice advice = new SellAdvice(patterns);
	private final JsonObject prices = SellPlanTest.load();
	private final PriceBook book = SellPlanTest.book(prices, true);
	private final Market market = Market.of(book, SellPlanTest.weekly(prices));
	private final SackText.SellSacks lore = text.sellSacks(SackBookTest.LORE_12_18);

	private Plan plan() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		return new SellPlan(patterns).plan(sacks.held(), lore, false, market, SellPlan.tax(lore, 0.98875), new Ways(true, false, 24, 100_000), ItemRules.NONE);
	}

	@Test
	void cappedLoreAsksForTheSack() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		assertFalse(sacks.counted());
		Step step = SellAdvice.next(plan(), item -> 0L, 33, sacks.counted());
		assertEquals("Open your Gemstones Sack", step.text());
	}

	@Test
	void roundsFollowTheFreeSlots() {
		Plan p = plan();
		assertEquals("Supercraft 33 of 67 Flawless", SellAdvice.next(p, item -> 0L, 33, true).text());
		assertEquals("Supercraft 67 Flawless", SellAdvice.next(p, item -> 0L, 80, true).text());
		Map<String, Long> crafted = Map.of("Flawless Onyx Gemstone", 18L, "Flawless Peridot Gemstone", 15L);
		Step sell = SellAdvice.next(p, item -> crafted.getOrDefault(item, 0L), 0, true);
		assertEquals(new Step(Kind.SELL_NPC, 33, 0, null), sell);
		assertEquals("Sell 33 to an NPC", sell.text());
		assertEquals("Free inventory slots", SellAdvice.next(p, item -> 0L, 0, true).text());
	}

	@Test
	void sacksLineCountsGemsNotCrafted() {
		Plan p = plan();
		assertEquals(p.gain(), SellAdvice.sacksLoss(p), 1);
		SellAdvice.Line line = SellAdvice.sacksLine(p, SellAdvice.next(p, item -> 0L, 33, true));
		assertEquals("16.2M less if you click now", line.text());
		assertFalse(line.good());
	}

	@Test
	void sacksLineIsGreenOnTheLastStep() {
		Plan crafted = new SellPlan(patterns).plan(Map.of("Flawless Onyx Gemstone", 5L), null, false, market, 0.98875, new Ways(true, false, 24, 100_000),
				ItemRules.NONE);
		assertEquals(1, crafted.rows().size());
		assertEquals(0, SellAdvice.sacksLoss(crafted));
		Step sell = SellAdvice.next(crafted, item -> 5L, 30, true);
		assertEquals(Kind.SELL_NPC, sell.kind());
		assertNull(SellAdvice.sacksLine(crafted, sell));
		SellAdvice.Line last = SellAdvice.sacksLine(crafted, SellAdvice.next(crafted, item -> 0L, 30, true));
		assertEquals(new SellAdvice.Line("last step", true), last);
		assertNull(SellAdvice.sacksLine(new Plan(List.of(), List.of(), 100), new Step(Kind.SELL_SACKS, 0, 0, null)));
	}

	@Test
	void sellInventoryWarnsOnlyWhenTheNpcPaysMore() {
		assertEquals(0, advice.inventoryLoss(text.sellLore(INVENTORY_AMBER), 0.98875, book::npc));
		assertEquals(0, advice.inventoryLoss(text.sellLore(INVENTORY_EGGS), 0.98875, book::npc));
		List<String> onyx = List.of("§r §a7§7x §5 Flawless Onyx Gemstone §7for §620,536,818 coins", "", "§7You earn: §620,305,778.8 coins");
		double lost = advice.inventoryLoss(text.sellLore(onyx), 0.98875, book::npc);
		assertEquals(7 * 3_072_000 - 20_305_778.8, lost, 1);
		assertEquals("NPC pays 1.2M more", SellAdvice.npcLine(lost).text());
		assertNull(SellAdvice.npcLine(0));
	}

	@Test
	void sellInstantlyUsesTheGamesTotal() {
		SackText.Instantly page = text.instantly(ONYX_PAGE);
		assertEquals(new SackText.Instantly("Flawless Onyx Gemstone", 18, 52_214_895.0), page);
		double lost = advice.instantlyLoss(page, 0.98875, book::orders, book::npc);
		assertEquals(18 * 3_072_000 - 52_214_895, lost, 0.01);
		assertEquals("NPC pays 3.1M more", SellAdvice.npcLine(lost).text());
		SackText.Instantly loading = text.instantly(ONYX_LOADING);
		assertEquals(1, loading.count());
		assertNull(loading.total());
		assertTrue(advice.instantlyLoss(loading, 0.98875, book::orders, book::npc) > 0);
		assertEquals(0, advice.instantlyLoss(text.instantly(JADE_NONE), 0.98875, book::orders, book::npc));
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
}
