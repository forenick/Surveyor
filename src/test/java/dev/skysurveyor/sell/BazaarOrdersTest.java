package dev.skysurveyor.sell;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.sell.BazaarOrders.Offer;
import dev.skysurveyor.sell.SackText.Slot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BazaarOrdersTest {
	private static final double TAX = 1 - 1.125 / 100;
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final Slot CLOSE = new Slot("§cClose", List.of());
	private static final Slot CLAIM_ALL = new Slot("§aClaim All Coins", List.of("§eYou have §616,834,566 coins §eto claim!", "", "§eClick to claim!"));
	private static final Slot ONYX = new Slot("§6§lSELL §5\ue007 Flawless Onyx Gemstone", List.of("§8Worth 12.1M coins", "", "§7Offer amount: §a4§7x",
			"§7Filled: §62§7/4 §8(50%)", "", "§7Price per unit: §63,049,999.0 coins", "", "§7Single customer:", "§8- §a2§7x §a[VIP] Miner1§f §840m ago", "",
			"§eClick to view options!"));
	private static final Slot ONYX_LOWER = new Slot("§6§lSELL §5\ue007 Flawless Onyx Gemstone", List.of("§8Worth 6M coins", "", "§7Offer amount: §a2§7x", "",
			"§7Price per unit: §63,049,997.3 coins", "", "§eClick to view options!"));
	private static final Slot JADE_SOLD = new Slot("§6§lSELL §5\ue053 Flawless Jade Gemstone", List.of("§8Worth 47.4M coins", "", "§7Offer amount: §a15§7x",
			"§7Filled: §615§7/15 §a§l100%!", "", "§7Price per unit: §63,198,370.0 coins", "", "§eYou have §647,435,825 coins §eto claim!", "", "§eClick to claim!"));
	private static final Slot TUNGSTEN_HALF = new Slot("§6§lSELL §5Refined Tungsten", List.of("§8Worth 5.3M coins", "", "§7Offer amount: §a2§7x",
			"§7Filled: §61§7/2 §8(50%)", "", "§7Price per unit: §62,684,468.7 coins", "", "§eYou have §62,654,268 coins §eto claim!", "", "§eClick to claim!"));
	private static final Slot KEYS = new Slot("§a§lBUY §5Tungsten Key", List.of("§8Worth 94.8M coins", "", "§7Order amount: §a32§7x",
			"§7Filled: §a4§7/32 §8(12.5%)", "", "§7Price per unit: §62,963,172.6 coins", "", "§aYou have §24 items §ato claim!", "", "§eClick to claim!"));

	private static BazaarOrders read(Slot... slots) {
		return BazaarOrders.read(PATTERNS, List.of(slots), TAX);
	}

	@Test
	void whatSoldAndWasClaimedNoLongerCounts() {
		BazaarOrders orders = read(ONYX);
		assertEquals(2 * 3_049_999.0 * TAX, orders.ifAllSells(), 1);
		assertEquals(0, orders.toClaim());
	}

	@Test
	void offersOfOneItemAreOneRowAtTheLowestPrice() {
		BazaarOrders orders = read(CLOSE, ONYX, ONYX_LOWER);
		assertEquals(1, orders.offers().size());
		Offer onyx = orders.offers().getFirst();
		assertEquals("Flawless Onyx Gemstone", onyx.item());
		assertEquals(1, onyx.slot());
		assertEquals(4, onyx.left());
		assertEquals(3_049_997.3, onyx.each());
		assertEquals((2 * 3_049_999.0 + 2 * 3_049_997.3) * TAX, onyx.coins(), 1);
	}

	@Test
	void coinsToClaimCountAsTheyAre() {
		BazaarOrders orders = read(JADE_SOLD, TUNGSTEN_HALF, CLAIM_ALL);
		assertEquals(47_435_825 + 2_654_268, orders.toClaim());
		assertEquals(47_435_825 + 2_654_268 + 2_684_468.7 * TAX, orders.ifAllSells(), 1);
		assertEquals("Flawless Jade Gemstone", orders.offers().getFirst().item());
		assertEquals(0, orders.offers().getFirst().left());
	}

	@Test
	void buyOrdersStayApartWithoutTax() {
		BazaarOrders orders = read(ONYX_LOWER, KEYS);
		assertEquals(28 * 2_963_172.6, orders.buying(), 1);
		assertEquals(4 * 2_963_172.6, orders.bought(), 1);
		assertEquals(2 * 3_049_997.3 * TAX, orders.ifAllSells(), 1);
	}

	@Test
	void shortenedCountsGoByThePercentage() {
		Slot all = new Slot("§6§lSELL §fLapis Lazuli", List.of("§7Offer amount: §a1,344§7x", "§7Filled: §61.3k§7/1.3k §a§l100%!", "§7Price per unit: §66.0 coins",
				"§eYou have §67,973.3 coins §eto claim!"));
		assertEquals(7_973.3, read(all).ifAllSells(), 0.01);
		Slot half = new Slot("§6§lSELL §fLapis Lazuli", List.of("§7Offer amount: §a4,000§7x", "§7Filled: §61k§7/4k §8(25.1%)", "§7Price per unit: §66.0 coins"));
		assertEquals(4_000 - 1_004, read(half).offers().getFirst().left());
	}

	@Test
	void aRoundedCountIsNeverUnderWhatsReadyToClaim() {
		Slot buy = new Slot("§a§lBUY §fLapis Lazuli", List.of("§7Order amount: §a4,000§7x", "§7Filled: §a1k§7/4k §8(25.1%)", "§7Price per unit: §6100.0 coins",
				"§aYou have §21,005 items §ato claim!"));
		assertEquals(400_000, read(buy).inBuyOrders(), 0.01);
	}

	@Test
	void undercutOnlyByALowerOfferOfSomeoneElse() {
		Offer onyx = read(ONYX, ONYX_LOWER).offers().getFirst();
		assertFalse(onyx.undercut(3_049_997.3));
		assertTrue(onyx.undercut(3_049_997.2));
		assertFalse(onyx.undercut(null));
		assertFalse(read(JADE_SOLD).offers().getFirst().undercut(1.0));
	}

	@Test
	void anOrderItCantReadGivesNoTotal() {
		assertNull(read(ONYX, new Slot("§6§lSELL §9Goblin Egg", List.of("§7Loading..."))));
		assertNull(read(new Slot("§6§lSELL §9Goblin Egg", List.of("§7Offer amount: §a4§7x", "§7Filled: §62 of 4", "§7Price per unit: §6969.2 coins"))));
		assertTrue(read(CLOSE, CLAIM_ALL).isEmpty());
	}

	@Test
	void onlyTheOrdersMenu() {
		assertTrue(BazaarOrders.isMenu(PATTERNS, "§rYour Bazaar Orders"));
		assertFalse(BazaarOrders.isMenu(PATTERNS, "§rBazaar ➜ Mining"));
		assertFalse(BazaarOrders.isMenu(PATTERNS, "§rOrder options"));
	}
}
