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
import dev.skysurveyor.sell.SellGo.Go;
import dev.skysurveyor.sell.SellGo.Mark;
import dev.skysurveyor.sell.SellGo.Menu;
import dev.skysurveyor.sell.SellGo.Where;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Ways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SellGoTest {
	private final TextPatterns patterns = TextPatterns.defaults();
	private final SackText text = new SackText(patterns);
	private final JsonObject prices = SellPlanTest.load();
	private final PriceBook book = SellPlanTest.book(prices, true);
	private final Market market = Market.of(book, SellPlanTest.weekly(prices));
	private final SackText.SellSacks lore = text.sellSacks(SackBookTest.LORE_12_18);
	private final Ways ways = new Ways(true, false, 24, 12_500);

	private Plan plan() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		return new SellPlan().plan(sacks.held(), lore, false, market, SellPlan.tax(lore, 0.98875), ways, ItemRules.NONE);
	}

	private Plan crafted() {
		return new SellPlan().plan(Map.of("Fine Onyx Gemstone", 1_493L), null, false, market, 0.98875, ways, ItemRules.NONE);
	}

	private static Step step(Kind kind) {
		return Step.of(kind);
	}

	@Test
	void supercraftOpensTheFirstRecipe() {
		Plan p = plan();
		Go open = SellGo.go(p, step(Kind.SUPERCRAFT), Where.BAZAAR, null);
		assertEquals(new Go(Menu.RECIPE, "FINE_ONYX_GEM"), open);
		assertEquals("viewrecipe FINE_ONYX_GEM", open.command());
	}

	@Test
	void noButtonOnThePageItOpens() {
		assertNull(SellGo.go(plan(), step(Kind.SUPERCRAFT), Where.RECIPE, "Fine Onyx Gemstone"));
		assertEquals(new Go(Menu.RECIPE, "FLAWLESS_ONYX_GEM"), SellGo.go(crafted(), step(Kind.SUPERCRAFT), Where.RECIPE, "Fine Onyx Gemstone"));
		assertNull(SellGo.go(crafted(), step(Kind.SUPERCRAFT), Where.RECIPE, "Flawless Onyx Gemstone"));
	}

	@Test
	void rowsOpenTheirFirstCraft() {
		Plan p = plan();
		SellPlan.Row onyx = p.rows().stream().filter(row -> row.gem().equals("Onyx")).findFirst().orElseThrow();
		assertEquals(new Go(Menu.RECIPE, "FINE_ONYX_GEM"), SellGo.row(onyx));
		SellPlan.Row done = crafted().rows().stream().filter(row -> row.gem().equals("Onyx")).findFirst().orElseThrow();
		assertEquals(new Go(Menu.RECIPE, "FLAWLESS_ONYX_GEM"), SellGo.row(done));
		assertEquals(new Go(Menu.RECIPE, "FINE_PERIDOT_GEM"), SellGo.row(p.rows().get(1)));
	}

	@Test
	void labelsNameThePlace() {
		assertEquals("Fine Onyx recipe", new Go(Menu.RECIPE, "FINE_ONYX_GEM").place());
		assertEquals("Flawless Aquamarine", new Go(Menu.RECIPE, "FLAWLESS_AQUAMARINE_GEM").gem());
		assertEquals("Sacks", Go.of(Menu.SACKS, null).place());
		assertEquals("NPC sell menu", Go.of(Menu.BOOSTER_COOKIE, null).place());
	}

	@Test
	void recipePageAfterMaxOrMidCraft() {
		String title = "§rFlawed Peridot Gemstone";
		SackText.Slot table = new SackText.Slot("§aCrafting Table", List.of("§7Craft this recipe by using a crafting", "§7table or Supercraft."));
		assertEquals("Flawed Peridot Gemstone", text.recipe(title, List.of(table, new SackText.Slot("§aSupercraft §b(5,401x crafts)", List.of()))));
		assertTrue(text.supercraft("§aSupercraft §b(5,401x crafts)"));
		assertTrue(text.supercraft("§aSupercraft"));
		assertFalse(text.supercraft("§aSupercrafted"));
		assertEquals("Flawed Peridot Gemstone", text.recipe(title, List.of(table)));
		assertNull(text.recipe("§rSkyBlock Menu", List.of(table)));
	}

	@Test
	void shopAfterASale() {
		Slot hopper = new Slot("§aSell Item", List.of("§7Click items in your inventory to sell", "§7them to this Shop!"));
		Slot buyback = new Slot("§5\ue051 Flawless Peridot Gemstone", List.of("§8Collection Item", "", "§5§lEPIC GEMSTONE", "", "§7Cost", "§63,072,000 Coins", "", "§eClick to buyback!"));
		assertTrue(text.shop(List.of(hopper)));
		assertTrue(text.shop(List.of(buyback)));
		assertFalse(text.shop(List.of(new Slot("§aSell Item", List.of()))));
	}

	@Test
	void recipePageKeepsItsOwnGemFirst() {
		Go open = SellGo.go(plan(), step(Kind.SUPERCRAFT), Where.RECIPE, "Flawless Jade Gemstone");
		assertEquals(new Go(Menu.RECIPE, "FINE_JADE_GEM"), open);
	}

	@Test
	void eachStepOpensItsMenu() {
		Plan p = plan();
		assertEquals("sacks", SellGo.go(p, step(Kind.OPEN_SACK), Where.BAZAAR, null).command());
		assertNull(SellGo.go(p, step(Kind.OPEN_SACK), Where.SACKS, null));
		assertNull(SellGo.go(p, step(Kind.OPEN_SACK), Where.GEM_SACK, null));
		assertEquals("boostercookie", SellGo.go(p, step(Kind.SELL_NPC), Where.RECIPE, null).command());
		assertNull(SellGo.go(p, step(Kind.SELL_NPC), Where.SHOP, null));
		for (Kind kind : new Kind[] { Kind.SELL_INVENTORY, Kind.SELL_SACKS, Kind.SELL_OFFER, Kind.CLAIM, Kind.SELL_INSTANTLY }) {
			assertEquals("bazaar", SellGo.go(p, step(kind), Where.SHOP, null).command());
			for (Where here : new Where[] { Where.BAZAAR, Where.OFFER_PRICE, Where.OFFER_CONFIRM }) assertNull(SellGo.go(p, step(kind), here, null));
		}
		assertEquals("bazaar", SellGo.go(p, step(Kind.SELL_INVENTORY), null, null).command());
		assertNull(SellGo.go(p, step(Kind.FREE_SLOTS), Where.BAZAAR, null));
		assertNull(SellGo.go(p, step(Kind.SELL_HERE), Where.SHOP, null));
	}

	@Test
	void recipeOnlyForGemIds() {
		assertNull(Go.of(Menu.RECIPE, "BOOSTER_COOKIE"));
		assertNull(Go.of(Menu.RECIPE, "FINE_ONYX_GEM; /pay"));
		assertNull(Go.of(Menu.RECIPE, null));
		assertEquals("viewrecipe PERFECT_JADE_GEM", Go.of(Menu.RECIPE, "PERFECT_JADE_GEM").command());
	}

	@Test
	void marksWhatToClick() {
		assertEquals(Mark.GEM_SACK, SellGo.mark(step(Kind.OPEN_SACK), Where.SACKS, null));
		assertNull(SellGo.mark(step(Kind.SUPERCRAFT), Where.SACKS, null));
		assertEquals(Mark.SELL_INVENTORY, SellGo.mark(step(Kind.SELL_INVENTORY), Where.BAZAAR, null));
		assertEquals(Mark.SELL_SACKS, SellGo.mark(step(Kind.SELL_SACKS), Where.BAZAAR, null));
		assertEquals(Mark.MANAGE_ORDERS, SellGo.mark(step(Kind.CLAIM), Where.BAZAAR, null));
		assertNull(SellGo.mark(step(Kind.SELL_INVENTORY), Where.SHOP, null));
	}

	@Test
	void marksEveryClickOfASellOffer() {
		Step offer = new Step(Kind.SELL_OFFER, 7, 0, "Flawless Jade Gemstone");
		assertEquals(Mark.ITEM, SellGo.mark(offer, Where.BAZAAR, null));
		assertEquals(Mark.ITEM, SellGo.mark(offer, Where.BAZAAR, "Flawless Topaz Gemstone"));
		assertEquals(Mark.CREATE_OFFER, SellGo.mark(offer, Where.BAZAAR, "Flawless Jade Gemstone"));
		assertEquals(Mark.BEST_OFFER, SellGo.mark(offer, Where.OFFER_PRICE, "Flawless Jade Gemstone"));
		assertEquals(Mark.SUBMIT_OFFER, SellGo.mark(offer, Where.OFFER_CONFIRM, "Flawless Jade Gemstone"));
		assertNull(SellGo.mark(offer, Where.OFFER_PRICE, "Flawless Topaz Gemstone"));
		assertNull(SellGo.mark(offer, Where.OFFER_CONFIRM, null));
		assertNull(SellGo.mark(step(Kind.SELL_NPC), Where.OFFER_CONFIRM, "Flawless Jade Gemstone"));
		Step instantly = new Step(Kind.SELL_INSTANTLY, 7, 0, "Flawless Jade Gemstone");
		assertEquals(Mark.ITEM, SellGo.mark(instantly, Where.BAZAAR, null));
		assertEquals(Mark.SELL_INSTANTLY, SellGo.mark(instantly, Where.BAZAAR, "Flawless Jade Gemstone"));
	}

	@Test
	void sellOfferMenusSayWhichGem() {
		Slot create = new Slot("§6Create Sell Offer", List.of("§8\ue053 Flawless Jade Gemstone", "", "§7Top Offers:"));
		assertEquals("Flawless Jade Gemstone", text.product(List.of(create)));
		assertTrue(text.createOffer(create.name()));
		Slot best = new Slot("§6Best Offer -0.1", List.of("§8Sell Offer Setup", "", "§7Selling: §a7§7x", "§7Unit price: §62,899,997.1 coins"));
		Slot back = new Slot("§aGo Back", List.of("§7To \ue053 Flawless Jade Gemstone"));
		assertTrue(text.offerPrice("§rAt what price are you selling?"));
		assertTrue(text.bestOffer(best.name()));
		assertFalse(text.bestOffer("§6Same as Best Offer"));
		assertEquals("Flawless Jade Gemstone", text.offered(List.of(best, back)));
		Slot same = new Slot("§6Same as Best Offer", List.of("§7Unit price: §62,899,997.2 coins"));
		assertEquals(2_899_997.1, text.offerEach(List.of(same, best, back)));
		assertNull(text.offerEach(List.of(same, back)));
		Slot submit = new Slot("§6Sell Offer", List.of("§8Bazaar", "", "§7Price per unit: §62,899,997.1 coins", "", "§7Selling: §a7§7x §5\ue053 Flawless Jade Gemstone"));
		Slot pricing = new Slot("§aGo Back", List.of("§7To pricing selection."));
		assertTrue(text.offerConfirm("§rConfirm Sell Offer"));
		assertTrue(text.submitOffer(submit.name()));
		assertFalse(text.submitOffer("§cCancel Sell Offer"));
		assertEquals("Flawless Jade Gemstone", text.offered(List.of(pricing, submit)));
		assertNull(text.offered(List.of(pricing)));
		assertEquals(2_899_997.1, text.offerEach(List.of(pricing, submit)));
	}

	@Test
	void sackItemsFromTheSackOfSacks() {
		assertTrue(text.sackItem("§5Large Gemstone Sack"));
		assertTrue(text.sackItem("§aSmall Gemstone Sack"));
		assertTrue(text.sackItem("§aGemstones Sack"));
		assertFalse(text.sackItem("§5Large Mining Sack"));
		assertFalse(text.sackItem("§5Large Enchanted Mining Sack"));
	}
}
