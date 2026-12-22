package dev.skysurveyor.money;

import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.SellPrice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PriceRulesTest {
	private static final Map<String, ItemPrice> PRICES = Map.of(
			"BAZAAR_WINS", new ItemPrice(1000.0, 1200.0, null, 900.0),
			"TAX_DECIDES", new ItemPrice(1000.0, 1200.0, null, 995.0),
			"NO_NPC", new ItemPrice(1000.0, 1200.0, null),
			"ON_THE_AH", new ItemPrice(null, null, 5000.0),
			"NPC_ONLY", new ItemPrice(null, null, null, 7.0));

	private static PriceRules rules(MoneySettings settings) {
		return new PriceRules(PRICES::get, settings, ItemIds.bundled(Map.of()), TextPatterns.defaults());
	}

	private static PriceRules selling(SellPrice price) {
		return rules(MoneySettings.DEFAULTS.withSellPrice(price));
	}

	@Test
	void bazaarSalesLoseTheTax() {
		assertEquals(1000 * (1 - 1.125 / 100), selling(SellPrice.INSTA_SELL).sell("NO_NPC"), 1e-9);
		assertEquals(1200 * (1 - 1.125 / 100), selling(SellPrice.SELL_OFFER).sell("NO_NPC"), 1e-9);
	}

	@Test
	void theTaxIsTheOneInTheSettings() {
		assertEquals(1000 * (1 - 1.25 / 100), rules(MoneySettings.DEFAULTS.withBazaarTax(1.25)).sell("NO_NPC"), 1e-9);
	}

	@Test
	void auctionAndNpcSalesAreUntaxed() {
		for (SellPrice price : SellPrice.values()) {
			assertEquals(5000, selling(price).sell("ON_THE_AH"));
			assertEquals(7, selling(price).sell("NPC_ONLY"));
		}
	}

	@Test
	void bestIsTheHigherOfTaxedBazaarAndNpc() {
		PriceRules best = selling(SellPrice.BEST);
		assertEquals(1000 * (1 - 1.125 / 100), best.sell("BAZAAR_WINS"), 1e-9);
		assertEquals(995, best.sell("TAX_DECIDES"));
		assertEquals(1000 * (1 - 1.125 / 100), best.sell("NO_NPC"), 1e-9);
	}

	@Test
	void instaSellIgnoresAHigherNpcPrice() {
		assertEquals(1000 * (1 - 1.125 / 100), selling(SellPrice.INSTA_SELL).sell("TAX_DECIDES"), 1e-9);
	}

	@Test
	void ironmanSellsToTheNpcAndBuysNothing() {
		PriceRules ironman = rules(MoneySettings.DEFAULTS.withIronman(true));
		assertEquals(900, ironman.sell("BAZAAR_WINS"));
		assertNull(ironman.sell("NO_NPC"));
		assertNull(ironman.sell("ON_THE_AH"));
		assertEquals(0, ironman.buy("BAZAAR_WINS"));
	}

	@Test
	void buyingTakesTheSellOfferUntaxed() {
		assertEquals(1200, rules(MoneySettings.DEFAULTS).buy("BAZAAR_WINS"));
		assertEquals(5000, rules(MoneySettings.DEFAULTS).buy("ON_THE_AH"));
	}
}
