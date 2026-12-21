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
	private final SellGo go = new SellGo(new SellAdvice(patterns));
	private final JsonObject prices = SellPlanTest.load();
	private final PriceBook book = SellPlanTest.book(prices, true);
	private final Market market = Market.of(book, SellPlanTest.weekly(prices));
	private final SackText.SellSacks lore = text.sellSacks(SackBookTest.LORE_12_18);
	private final Ways ways = new Ways(true, false, 24, 100_000);

	private Plan plan() {
		SackBook sacks = new SackBook();
		sacks.sellSacks(lore, 1);
		return new SellPlan(patterns).plan(sacks.held(), lore, false, market, SellPlan.tax(lore, 0.98875), ways, ItemRules.NONE);
	}

	private Plan crafted() {
		return new SellPlan(patterns).plan(Map.of("Fine Onyx Gemstone", 1_493L), null, false, market, 0.98875, ways, ItemRules.NONE);
	}

	private static Step step(Kind kind) {
		return Step.of(kind);
	}

	@Test
	void supercraftOpensTheFirstRecipe() {
		Plan p = plan();
		Go open = go.go(p, step(Kind.SUPERCRAFT), Where.BAZAAR, null);
		assertEquals(new Go(Menu.RECIPE, "FINE_ONYX_GEM"), open);
		assertEquals("viewrecipe FINE_ONYX_GEM", open.command());
	}

	@Test
	void noButtonOnThePageItOpens() {
		assertNull(go.go(plan(), step(Kind.SUPERCRAFT), Where.RECIPE, "Fine Onyx Gemstone"));
		assertEquals(new Go(Menu.RECIPE, "FLAWLESS_ONYX_GEM"), go.go(crafted(), step(Kind.SUPERCRAFT), Where.RECIPE, "Fine Onyx Gemstone"));
		assertNull(go.go(crafted(), step(Kind.SUPERCRAFT), Where.RECIPE, "Flawless Onyx Gemstone"));
	}

	@Test
	void rowsOpenTheirFirstCraft() {
		Plan p = plan();
		SellPlan.Row onyx = p.rows().stream().filter(row -> row.gem().equals("Onyx")).findFirst().orElseThrow();
		assertEquals(new Go(Menu.RECIPE, "FINE_ONYX_GEM"), go.row(onyx));
		SellPlan.Row done = crafted().rows().stream().filter(row -> row.gem().equals("Onyx")).findFirst().orElseThrow();
		assertEquals(new Go(Menu.RECIPE, "FLAWLESS_ONYX_GEM"), go.row(done));
		assertEquals(new Go(Menu.RECIPE, "FINE_PERIDOT_GEM"), go.row(p.rows().get(1)));
	}

	@Test
	void labelsNameThePlace() {
		assertEquals("Fine Onyx recipe", new Go(Menu.RECIPE, "FINE_ONYX_GEM").place());
		assertEquals("Flawless Aquamarine", new Go(Menu.RECIPE, "FLAWLESS_AQUAMARINE_GEM").gem());
		assertEquals("Sacks", Go.of(Menu.SACKS, null).place());
		assertEquals("Booster Cookie", Go.of(Menu.BOOSTER_COOKIE, null).place());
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
		Go open = go.go(plan(), step(Kind.SUPERCRAFT), Where.RECIPE, "Flawless Jade Gemstone");
		assertEquals(new Go(Menu.RECIPE, "FINE_JADE_GEM"), open);
	}

	@Test
	void eachStepOpensItsMenu() {
		Plan p = plan();
		assertEquals("sacks", go.go(p, step(Kind.OPEN_SACK), Where.BAZAAR, null).command());
		assertNull(go.go(p, step(Kind.OPEN_SACK), Where.SACKS, null));
		assertNull(go.go(p, step(Kind.OPEN_SACK), Where.GEM_SACK, null));
		assertEquals("boostercookie", go.go(p, step(Kind.SELL_NPC), Where.RECIPE, null).command());
		assertNull(go.go(p, step(Kind.SELL_NPC), Where.SHOP, null));
		for (Kind kind : new Kind[] { Kind.SELL_INVENTORY, Kind.SELL_SACKS, Kind.SELL_OFFER, Kind.CLAIM, Kind.SELL_INSTANTLY }) {
			assertEquals("bazaar", go.go(p, step(kind), Where.SHOP, null).command());
			assertNull(go.go(p, step(kind), Where.BAZAAR, null));
		}
		assertEquals("bazaar", go.go(p, step(Kind.SELL_INVENTORY), null, null).command());
		assertNull(go.go(p, step(Kind.FREE_SLOTS), Where.BAZAAR, null));
		assertNull(go.go(p, step(Kind.SELL_HERE), Where.SHOP, null));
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
		assertEquals(Mark.GEM_SACK, SellGo.mark(step(Kind.OPEN_SACK), Where.SACKS));
		assertNull(SellGo.mark(step(Kind.SUPERCRAFT), Where.SACKS));
		assertEquals(Mark.SELL_INVENTORY, SellGo.mark(step(Kind.SELL_INVENTORY), Where.BAZAAR));
		assertEquals(Mark.SELL_SACKS, SellGo.mark(step(Kind.SELL_SACKS), Where.BAZAAR));
		assertEquals(Mark.MANAGE_ORDERS, SellGo.mark(step(Kind.CLAIM), Where.BAZAAR));
		assertNull(SellGo.mark(step(Kind.SELL_INVENTORY), Where.SHOP));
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
