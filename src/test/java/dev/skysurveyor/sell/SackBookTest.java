package dev.skysurveyor.sell;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.ChatParser;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.ShaftEvent.SacksChanged;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.sell.SackBook.Count;
import dev.skysurveyor.sell.SackBook.Round;
import dev.skysurveyor.sell.SackBook.Source;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SackText.Slot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SackBookTest {
	static final List<Slot> GEM_SACK = List.of(new Slot("§aJade Gemstones", List.of("§8Gemstones", "", "§r §fRough: §e568,486 §8(568,486)", "§r §aFlawed: §e72,423 §8(5,793,840)", "§r §9Fine: §e188 §8(1,203,200)", "", "§7Stored: §e7,565,526§7/23.2M", "", "§bRight-Click to pick up a stack.", "§eClick to pickup!")),
			new Slot("§8Onyx Gemstones", List.of("§8Gemstones", "", "§r §fRough: §e62 §8(62)", "§r §aFlawed: §e49 §8(3,920)", "§r §9Fine: §e3,863 §8(24,723,200)", "", "§7Stored: §e24,727,182§7/23.2M", "", "§bRight-Click to pick up a stack.", "§eClick to pickup!")),
			new Slot("§cRuby Gemstones", List.of("§8Gemstones", "", "§r §fRough: §e0 §8(0)", "§r §aFlawed: §e0 §8(0)", "§r §9Fine: §e0 §8(0)", "", "§7Stored: §80§7/23.2M", "", "§bRight-Click to pick up a stack.", "§eClick to pickup!")),
			new Slot("§aFilter", List.of("", "§a▶ None", "§7  Rough", "§7  Flawed", "§7  Fine", "", "§eClick to switch filter!", "§bRight-Click to go backwards!")));

	private static final List<Slot> LORE_12_09 = List.of(new Slot("§bSell Sacks Now", List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "", "§r §a129§7x §5Glossy Gemstone §7for §6180,970,196 coins", "§r §a3,863§7x §9\ue007 Fine Onyx Gemstone §7for §6141,003,898 coins", "§r §a934§7x §9\ue00d Fine Jasper Gemstone §7for §634,001,130 coins", "§r §a71,680§7x §a\ue00d Flawed Jasper Gemstone §7for §633,081,088 coins", "§r §a71,680§7x §a\ue00c Flawed Aquamarine Gemstone §7for §631,825,920 coins", "§r §a71,680§7x §a\ue01c Flawed Topaz Gemstone §7for §626,521,600 coins", "§r §a71,680§7x §a\ue053 Flawed Jade Gemstone §7for §621,813,512 coins", "§r §a613§7x §9\ue01c Fine Topaz Gemstone §7for §618,557,962 coins", "§r §a36,115§7x §a\ue054 Flawed Citrine Gemstone §7for §616,035,060 coins", "§r §a41,802§7x §a\ue015 Flawed Amber Gemstone §7for §614,864,791 coins", "§r §e597,718§7x §fOther items §7for §632,610,737 coins", "", "§7You earn: §6545,083,928 coins", "§cSome items can't be sold!", "§7(Not enough orders)", "", "§eClick to sell!")));

	static final List<Slot> LORE_12_18 = List.of(new Slot("§bSell Sacks Now", List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "", "§r §a57§7x §5Glossy Gemstone §7for §669,540,028 coins", "§r §a71,680§7x §a\ue007 Flawed Onyx Gemstone §7for §630,545,551 coins", "§r §a831§7x §9\ue051 Fine Peridot Gemstone §7for §630,379,781 coins", "§r §a71,680§7x §a\ue053 Flawed Jade Gemstone §7for §623,711,744 coins", "§r §a597§7x §9\ue007 Fine Onyx Gemstone §7for §621,671,456 coins", "§r §a53,992§7x §a\ue015 Flawed Amber Gemstone §7for §618,902,086 coins", "§r §a37,561§7x §a\ue00c Flawed Aquamarine Gemstone §7for §616,079,864 coins", "§r §a42,736§7x §a\ue01c Flawed Topaz Gemstone §7for §615,517,442 coins", "§r §a31,921§7x §a\ue051 Flawed Peridot Gemstone §7for §613,623,883 coins", "§r §a28,694§7x §a\ue003 Flawed Sapphire Gemstone §7for §69,842,042 coins", "§r §e584,866§7x §fOther items §7for §624,303,928 coins", "", "§7You earn: §6271,033,979 coins", "§cSome items can't be sold!", "§7(Not enough orders)", "", "§eClick to sell!")));

	private static final List<Slot> LORE_NOTHING = List.of(new Slot("§bSell Sacks Now", List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "", "§r §c0§7x §fRedstone Dust §7for §60.0 coins", "", "§7You earn: §60.0 coins", "§cSome items can't be sold!", "§7(Not enough orders)", "", "§cNo items could be matched to buyers!")));

	private static final List<Slot> KEY_PAGE = List.of(new Slot("§aBuy Instantly", List.of("§8Tungsten Key", "", "§7Price per unit: §63,055,349 coins", "§7Stack price: §6195,542,356 coins", "", "§eClick to pick amount!")),
			new Slot("§aInstasell Ignore", List.of("§7Toggle whether this product is", "§7ignored when bulk instaselling from", "§7your inventory or sacks.", "", "§7Bulk Instasell: §cIgnored!", "", "§eClick to toggle!")));

	private static final List<Slot> JADE_PAGE = List.of(new Slot("§6Sell Instantly", List.of("§8\ue053 Flawless Jade Gemstone", "", "§7Inventory: §cNone!", "", "§7Price per unit: §62,620,085 coins", "", "§8None to sell in your inventory!")),
			new Slot("§aInstasell Ignore", List.of("§7Toggle whether this product is", "§7ignored when bulk instaselling from", "§7your inventory or sacks.", "", "§7Bulk Instasell: §aAllowed!", "", "§eClick to toggle!")));

	private static final String SACKS_TEXT = "§6[Sacks] §a+1,246§e items§e, §c-99,680§e items§e.§8 (Last 7s.)";

	private static final List<String> SACKS_HOVERS = List.of("§aAdded items:\n§a  +240 §e\ue007 Fine Onyx Gemstone§8 (Gemstones Sack)§a\n§a  +1,006 §e\ue007 Flawed Onyx Gemstone§8 (Gemstones Sack)§a\n\n§8This message can be disabled in the settings.", "§cRemoved items:\n§c  -19,200 §e\ue007 Flawed Onyx Gemstone§8 (Gemstones Sack)§c\n§c  -80,480 §e\ue007 Rough Onyx Gemstone§8 (Gemstones Sack)§c\n\n§8This message can be disabled in the settings.");

	private static final List<Slot> LOADING = List.of(new Slot("§bSell Sacks Now",
			List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "", "§8Loading...")));

	private final SackText text = new SackText(TextPatterns.defaults());

	@Test
	void gemSackGivesEveryTier() {
		assertTrue(text.gemSack("§rGemstones Sack"));
		assertFalse(text.gemSack("§rSack of Sacks"));
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 100);
		assertEquals(new Count(568_486, false, Source.GEM_SACK, 100), book.sack("Rough Jade Gemstone"));
		assertEquals(72_423, book.sack("Flawed Jade Gemstone").count());
		assertEquals(188, book.sack("Fine Jade Gemstone").count());
		assertEquals(62, book.sack("Rough Onyx Gemstone").count());
		assertEquals(3_863, book.sack("Fine Onyx Gemstone").count());
		assertEquals(0, book.sack("Fine Ruby Gemstone").count());
		assertEquals(9, book.sacks().size());
	}

	@Test
	void sellSacksLore() {
		SellSacks lore = text.sellSacks(LORE_12_18);
		assertEquals(10, lore.lines().size());
		assertEquals(new SackText.SellLine("Flawed Onyx Gemstone", 71_680, 30_545_551), lore.lines().get(1));
		assertEquals(new SackText.SellLine("Fine Peridot Gemstone", 831, 30_379_781), lore.lines().get(2));
		assertEquals(584_866, lore.otherCount());
		assertEquals(24_303_928, lore.otherCoins());
		assertEquals(271_033_979, lore.earn());
		assertEquals(0.98875, lore.tax(), 1e-8);
		assertNull(text.sellSacks(LOADING));
	}

	@Test
	void nothingToSell() {
		SellSacks lore = text.sellSacks(LORE_NOTHING);
		assertNull(lore.tax());
		SackBook book = new SackBook();
		book.sellSacks(lore, 100);
		assertTrue(book.sacks().isEmpty());
	}

	@Test
	void loreFillsWhatTheSackScreenHasNotShown() {
		SackBook book = new SackBook();
		book.sellSacks(text.sellSacks(LORE_12_18), 100);
		assertEquals(new Count(71_680, true, Source.SELL_SACKS, 100), book.sack("Flawed Onyx Gemstone"));
		assertEquals(new Count(53_992, false, Source.SELL_SACKS, 100), book.sack("Flawed Amber Gemstone"));
		assertEquals(57, book.sack("Glossy Gemstone").count());
		assertEquals(0.98875, book.sellSacks().tax(), 1e-8);
	}

	@Test
	void loreNeverLowersTheSackScreen() {
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 100);
		book.sellSacks(text.sellSacks(LORE_12_09), 200);
		assertEquals(new Count(72_423, false, Source.GEM_SACK, 100), book.sack("Flawed Jade Gemstone"));
		assertEquals(new Count(3_863, false, Source.GEM_SACK, 100), book.sack("Fine Onyx Gemstone"));
		assertEquals(new Count(71_680, true, Source.SELL_SACKS, 200), book.sack("Flawed Topaz Gemstone"));
		assertEquals(36_115, book.sack("Flawed Citrine Gemstone").count());
	}

	@Test
	void newerLoreReplacesOlderLore() {
		SackBook book = new SackBook();
		book.sellSacks(text.sellSacks(LORE_12_09), 100);
		book.sellSacks(text.sellSacks(LORE_12_18), 200);
		assertEquals(new Count(53_992, false, Source.SELL_SACKS, 200), book.sack("Flawed Amber Gemstone"));
		assertEquals(new Count(597, false, Source.SELL_SACKS, 200), book.sack("Fine Onyx Gemstone"));
	}

	@Test
	void sacksMessageReadInsideItsWindowIsSkipped() {
		SacksChanged sacks = (SacksChanged) new ChatParser(TextPatterns.defaults()).parse(SACKS_TEXT, SACKS_HOVERS);
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 4_193_247);
		book.sacksMessage(sacks.windowSeconds(), sacks.added(), sacks.removed(), 4_195_085);
		assertEquals(3_863, book.sack("Fine Onyx Gemstone").count());
		assertEquals(62, book.sack("Rough Onyx Gemstone").count());
	}

	@Test
	void sacksMessageAddsOnTopOfAnOlderRead() {
		SacksChanged sacks = (SacksChanged) new ChatParser(TextPatterns.defaults()).parse(SACKS_TEXT, SACKS_HOVERS);
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 1_000);
		book.sacksMessage(sacks.windowSeconds(), sacks.added(), sacks.removed(), 60_000);
		assertEquals(new Count(4_103, false, Source.GEM_SACK, 1_000), book.sack("Fine Onyx Gemstone"));
		assertEquals(0, book.sack("Rough Onyx Gemstone").count());
		assertEquals(0, book.sack("Flawed Onyx Gemstone").count());
		assertNull(book.sack("Hard Stone"));
	}

	@Test
	void sacksMessageKeepsAFloor() {
		SacksChanged sacks = (SacksChanged) new ChatParser(TextPatterns.defaults()).parse(SACKS_TEXT, SACKS_HOVERS);
		SackBook book = new SackBook();
		book.sellSacks(text.sellSacks(LORE_12_18), 1_000);
		book.sacksMessage(sacks.windowSeconds(), sacks.added(), sacks.removed(), 60_000);
		assertEquals(new Count(71_680 + 1_006 - 19_200, true, Source.SELL_SACKS, 1_000), book.sack("Flawed Onyx Gemstone"));
		book.sellSacks(text.sellSacks(LORE_12_18), 70_000);
		assertEquals(new Count(71_680, true, Source.SELL_SACKS, 70_000), book.sack("Flawed Onyx Gemstone"));
	}

	@Test
	void instasellIgnore() {
		assertEquals(new SackText.Ignore("Tungsten Key", true), text.ignore(KEY_PAGE));
		assertEquals(new SackText.Ignore("Flawless Jade Gemstone", false), text.ignore(JADE_PAGE));
		assertNull(text.ignore(GEM_SACK));
		SackBook book = new SackBook();
		book.ignored("Tungsten Key", true);
		assertEquals(true, book.ignored("Tungsten Key"));
		assertNull(book.ignored("Flawless Jade Gemstone"));
	}

	@Test
	void inventoryAddsToHeld() {
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 100);
		book.inventory(Map.of("Fine Onyx Gemstone", 64L, "Flawless Onyx Gemstone", 3L), 0);
		assertEquals(3_863 + 64, book.held("Fine Onyx Gemstone"));
		assertEquals(3, book.held("Flawless Onyx Gemstone"));
		assertEquals(0, book.held("Flawless Jade Gemstone"));
	}

	@Test
	void itemNamesDropGemSymbols() {
		assertEquals("Flawed Onyx Gemstone", SackText.item("§a Flawed Onyx Gemstone"));
		assertEquals("Flawed Onyx Gemstone", SackText.item("§a Flawed Onyx Gemstone"));
	}

	@Test
	void chatLines() {
		assertEquals(new SackText.Crafted("Fine Peridot Gemstone", 689, "Flawed Peridot Gemstone", 80, false),
				text.chat("§eYou Supercrafted §9\ue051 Fine Peridot Gemstone §8x689§e!"));
		assertEquals(new SackText.Crafted("Flawed Peridot Gemstone", 5_334, "Rough Peridot Gemstone", 80, false),
				text.chat("§eYou Supercrafted §a Flawed Peridot Gemstone §8x5,334§e!"));
		assertEquals(new SackText.Crafted("Flawless Peridot Gemstone", 1, "Fine Peridot Gemstone", 80, true),
				text.chat("§eYou Supercrafted §5 Flawless Peridot Gemstone§e!"));
		assertEquals(new SackText.Crafted("Magma Bucket", 1, null, 0, false), text.chat("§eYou Supercrafted §6Magma Bucket§e!"));
		assertEquals(new SackText.NpcSold("Flawless Onyx Gemstone", 1), text.chat("§aYou sold §5\ue007 Flawless Onyx Gemstone§8 x1 §afor §63,072,000 Coins§a!"));
		assertEquals(new SackText.BazaarSold("Flawed Jade Gemstone", 77), text.chat("§6[Bazaar] §7Sold §a77§7x §a\ue053 Flawed Jade Gemstone §7for §624,756 coins§7!"));
		assertEquals(new SackText.BazaarSold("Enchanted Glacite", 999), text.chat("§6[Bazaar] §7Sold §a999§7x §9Enchanted Glacite §7for §61,727,770 coins§7!"));
		assertEquals(new SackText.Profile("uuid31"), text.chat("§eProfile ID: §auuid31"));
		assertNull(text.chat("§6[Bazaar] §7Executing instant sell..."));
		assertNull(text.chat("§aYou bought §6Fiesta Flask §afor §62,500,000 Coins§a!"));
	}

	@Test
	void sellOfferLines() {
		assertEquals(new SackText.Offer(SackText.OfferChange.SETUP, "Flawless Jade Gemstone", 15),
				text.chat("§6[Bazaar] §eSell Offer Setup! §a15§7x §5 Flawless Jade Gemstone §7for §647,435,825 coins§7."));
		assertEquals(new SackText.Offer(SackText.OfferChange.SETUP, "Flawless Onyx Gemstone", 18),
				text.chat("§6[Bazaar] §eSell Offer Setup! §a18§7x §5\ue007 Flawless Onyx Gemstone §7for §654,282,354 coins§7."));
		assertEquals(new SackText.Offer(SackText.OfferChange.CLAIMED, "Flawless Jade Gemstone", 15),
				text.chat("§6[Bazaar] §7Claimed §647,435,825 coins §7from selling §a15§7x §5 Flawless Jade Gemstone §7at §63,198,370 §7each!"));
		assertEquals(new SackText.Offer(SackText.OfferChange.CLAIMED, "Raw Porkchop", 1_024),
				text.chat("§6[Bazaar] §7Claimed §63,138.7 coins §7from selling §a1,024§7x §fRaw Porkchop §7at §63.1 §7each!"));
		assertEquals(new SackText.Offer(SackText.OfferChange.CANCELLED, "Flawless Onyx Gemstone", 18),
				text.chat("§6[Bazaar] §cCancelled! §7Refunded §a18§7x §5 Flawless Onyx Gemstone §7from cancelling Sell Offer!"));
		assertNull(text.chat("§6[Bazaar] §7Claimed §a3§7x §5Umber Key §7worth §611,322,114 coins §7bought for §63,774,038 §7each!"));
		assertNull(text.chat("§6[Bazaar] §cCancelled! §7Refunded §612,214,445 coins §7from cancelling Buy Order!"));
		assertNull(text.chat("§6[Bazaar] §7Claiming order..."));
	}

	@Test
	void sellOfferStaysUntilClaimed() {
		SackBook book = new SackBook();
		book.inventory(Map.of("Flawless Jade Gemstone", 15L), 0);
		book.offer((SackText.Offer) text.chat("§6[Bazaar] §eSell Offer Setup! §a15§7x §5 Flawless Jade Gemstone §7for §647,435,825 coins§7."));
		assertEquals(Map.of("Flawless Jade Gemstone", 15L), book.offers());
		assertEquals(0, book.inventory("Flawless Jade Gemstone"));
		book.offer(new SackText.Offer(SackText.OfferChange.CLAIMED, "Flawless Jade Gemstone", 6));
		assertEquals(Map.of("Flawless Jade Gemstone", 9L), book.offers());
		book.offer((SackText.Offer) text.chat("§6[Bazaar] §7Claimed §647,435,825 coins §7from selling §a9§7x §5 Flawless Jade Gemstone §7at §63,198,370 §7each!"));
		assertEquals(Map.of(), book.offers());
		book.offer(new SackText.Offer(SackText.OfferChange.SETUP, "Flawless Onyx Gemstone", 18));
		book.offer(new SackText.Offer(SackText.OfferChange.CANCELLED, "Flawless Onyx Gemstone", 18));
		assertEquals(Map.of(), book.offers());
		assertEquals(18, book.inventory("Flawless Onyx Gemstone"));
	}

	@Test
	void supercraftMovesCountsBetweenTiers() {
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 1_000);
		int before = book.changes();
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §9\ue053 Fine Jade Gemstone §8x905§e!"), 50_000);
		assertEquals(72_423 - 905 * 80, book.sack("Flawed Jade Gemstone").count());
		assertEquals(188 + 905, book.sack("Fine Jade Gemstone").count());
		assertTrue(book.changes() > before);
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §5\ue007 Flawless Onyx Gemstone§e!"), 51_000);
		assertEquals(3_863 - 80, book.sack("Fine Onyx Gemstone").count());
		assertEquals(1, book.inventory("Flawless Onyx Gemstone"));
		assertNull(book.sack("Flawless Onyx Gemstone"));
	}

	@Test
	void sacksMessageAfterASupercraftIsNotCountedTwice() {
		SacksChanged sacks = (SacksChanged) new ChatParser(TextPatterns.defaults()).parse(SACKS_TEXT, SACKS_HOVERS);
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 1_000);
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §9\ue007 Fine Onyx Gemstone §8x240§e!"), 60_000);
		book.sacksMessage(sacks.windowSeconds(), sacks.added(), sacks.removed(), 62_000);
		assertEquals(3_863 + 240, book.sack("Fine Onyx Gemstone").count());
	}

	@Test
	void sellSacksNowLowersTheSack() {
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 1_000);
		SellSacks lore = text.sellSacks(LORE_12_18);
		book.sellSacks(lore, 2_000);
		book.bazaarSold("Flawed Jade Gemstone", 71_680, 3_000);
		assertEquals(72_423 - 71_680, book.sack("Flawed Jade Gemstone").count());
		book.bazaarSold("Flawed Amber Gemstone", 53_992, 3_000);
		assertEquals(0, book.sack("Flawed Amber Gemstone").count());
		book.sellSacks(lore, 4_000);
		assertEquals(0, book.sack("Flawed Amber Gemstone").count());
		assertEquals(72_423 - 71_680, book.sack("Flawed Jade Gemstone").count());
		book.sellSacks(text.sellSacks(LORE_NOTHING), 5_000);
		book.sellSacks(lore, 6_000);
		assertEquals(53_992, book.sack("Flawed Amber Gemstone").count());
	}

	@Test
	void sacksMessageAfterABazaarSaleIsNotCountedTwice() {
		for (long at : new long[] {9_999, 10_000, 11_000}) {
			SackBook book = new SackBook();
			book.gemSack(text.gemSack(GEM_SACK), 1_000);
			book.bazaarSold("Flawed Jade Gemstone", 71_680, 3_000);
			book.sacksMessage(7, List.of(), List.of(new ItemCount("Flawed Jade Gemstone", 71_680)), at);
			assertEquals(72_423 - 71_680, book.sack("Flawed Jade Gemstone").count(), "at " + at);
		}
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 1_000);
		book.bazaarSold("Flawed Jade Gemstone", 71_680, 30_000);
		book.sacksMessage(7, List.of(new ItemCount("Flawed Jade Gemstone", 500)), List.of(new ItemCount("Flawed Jade Gemstone", 72_000)), 33_000);
		assertEquals(72_423 - 71_680 + 500 - 320, book.sack("Flawed Jade Gemstone").count());
		book.sacksMessage(7, List.of(), List.of(new ItemCount("Flawed Jade Gemstone", 100)), 60_000);
		assertEquals(72_423 - 71_680 + 500 - 320 - 100, book.sack("Flawed Jade Gemstone").count());
	}

	@Test
	void cappedOtherItemDoesNotAskForTheSack() {
		SackBook book = new SackBook();
		book.sellSacks(text.sellSacks(LORE_12_18), 1_000);
		book.sellSacks(text.sellLore(List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "", "§r §a71,680§7x §fHard Stone §7for §6100,000 coins",
				"", "§7You earn: §698,875 coins")), 2_000);
		assertFalse(book.counted());
		book.gemSack(text.gemSack(GEM_SACK), 3_000);
		assertTrue(book.sack("Hard Stone").atLeast());
		assertTrue(book.counted());
		book.sellSacks(text.sellSacks(LORE_12_18), 4_000);
		assertFalse(book.counted());
	}

	@Test
	void bazaarSaleFromTheInventory() {
		SackBook book = new SackBook();
		book.gemSack(text.gemSack(GEM_SACK), 1_000);
		book.sellSacks(text.sellSacks(LORE_12_18), 2_000);
		book.inventory(Map.of("Flawless Onyx Gemstone", 7L, "Fine Onyx Gemstone", 64L), 0);
		book.bazaarSold("Flawless Onyx Gemstone", 7, 3_000);
		assertEquals(0, book.inventory("Flawless Onyx Gemstone"));
		book.bazaarSold("Fine Onyx Gemstone", 64, 3_000);
		assertEquals(0, book.inventory("Fine Onyx Gemstone"));
		assertEquals(3_863, book.sack("Fine Onyx Gemstone").count());
		book.bazaarSold("Fine Onyx Gemstone", 597, 3_000);
		assertEquals(3_863 - 597, book.sack("Fine Onyx Gemstone").count());
	}

	private static List<Slot> supercraft(String name, String... lore) {
		return List.of(new Slot(name, List.of(lore)));
	}

	@Test
	void recipePageCorrectsTheCount() {
		List<Slot> max = supercraft("§aSupercraft §b(905x crafts)", "§r §c✖ §e7§c/72,400 §8(-72,393) §a\ue051 Flawed Peridot Gemstone", "§r  §87x from §bSacks", "",
				"§bRight-Click to set amount!", "§cMissing ingredients!");
		SackText.Tier before = text.ingredient(supercraft("§aSupercraft", "§r §a✔ §a72,407§a/80 §8(905x) §a\ue051 Flawed Peridot Gemstone",
				"§r  §880x from §bSacks", "", "§aCrafting §21 §aitem into your sacks!", "", "§bRight-Click to set amount!", "§eClick to craft!"));
		assertEquals(new SackText.Tier("Flawed Peridot Gemstone", 72_407), before);
		assertEquals(new SackText.Tier("Flawed Peridot Gemstone", 7), text.ingredient(max));
		assertNull(text.ingredient(GEM_SACK));
		SackBook book = new SackBook();
		book.gemSack(List.of(new SackText.Tier("Flawed Peridot Gemstone", 72_478), new SackText.Tier("Fine Peridot Gemstone", 1_104)), 9_161);
		book.crafted(new SackText.Crafted("Flawed Peridot Gemstone", 249, "Rough Peridot Gemstone", 80, false), 15_969);
		assertEquals(72_478, book.sack("Flawed Peridot Gemstone").count());
		book.ingredient(before, 17_413);
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §9 Fine Peridot Gemstone §8x905§e!"), 18_571);
		assertEquals(7, book.sack("Flawed Peridot Gemstone").count());
		book.ingredient(before, 18_600);
		assertEquals(7, book.sack("Flawed Peridot Gemstone").count());
		book.sacksMessage(9, List.of(new ItemCount("Fine Peridot Gemstone", 909), new ItemCount("Flawed Peridot Gemstone", 249)),
				List.of(new ItemCount("Flawed Peridot Gemstone", 72_720), new ItemCount("Rough Peridot Gemstone", 19_920)), 24_479);
		assertEquals(7, book.sack("Flawed Peridot Gemstone").count());
		assertEquals(2_013, book.sack("Fine Peridot Gemstone").count());
	}

	@Test
	void sacksMessageLateByNearlyASecond() {
		SackBook book = new SackBook();
		book.gemSack(List.of(new SackText.Tier("Rough Aquamarine Gemstone", 328_771)), 0);
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §a Flawed Aquamarine Gemstone§e!"), 43_498);
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §a Flawed Aquamarine Gemstone §8x4,108§e!"), 46_194);
		book.sacksMessage(11, List.of(), List.of(new ItemCount("Rough Aquamarine Gemstone", 328_720)), 55_600);
		assertEquals(51, book.sack("Rough Aquamarine Gemstone").count());
	}

	@Test
	void fullLoreCorrectsASackCount() {
		SackBook book = new SackBook();
		book.gemSack(List.of(new SackText.Tier("Fine Onyx Gemstone", 1_245), new SackText.Tier("Flawed Jade Gemstone", 72_423)), 1_000);
		List<String> lines = List.of("§r §a1,165§7x §9\ue007 Fine Onyx Gemstone §7for §643,105,350 coins", "§r §a71,680§7x §a Flawed Jade Gemstone §7for §621,813,512 coins",
				"", "§7You earn: §664,188,440 coins", "");
		List<String> shortLines = new java.util.ArrayList<>(lines);
		shortLines.addAll(List.of("§cSome items can't be sold!", "§7(Not enough orders)"));
		book.sellSacks(text.sellLore(shortLines), 50_000);
		assertEquals(1_245, book.sack("Fine Onyx Gemstone").count());
		book.sellSacks(text.sellLore(lines), 51_000);
		assertEquals(1_165, book.sack("Fine Onyx Gemstone").count());
		assertEquals(72_423, book.sack("Flawed Jade Gemstone").count());
		assertTrue(book.counted());
	}

	@Test
	void roundFollowsCraftsAndSales() {
		SackBook book = new SackBook();
		assertEquals(Round.NONE, book.round());
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §5\ue007 Flawless Onyx Gemstone§e!"), 1);
		assertEquals(Round.CRAFTING, book.round());
		book.inventory(Map.of("Flawless Onyx Gemstone", 2L, "Raw Iron", 64L), 0);
		book.npcSold("Raw Iron", 64);
		assertEquals(Round.CRAFTING, book.round());
		book.npcSold("Flawless Onyx Gemstone", 1);
		assertEquals(Round.SELLING, book.round());
	}

	@Test
	void buttonStaysIgnoredAfterTheSacksMessage() {
		SackBook book = new SackBook();
		book.gemSack(List.of(new SackText.Tier("Fine Onyx Gemstone", 160)), 1_000);
		book.crafted((SackText.Crafted) text.chat("§eYou Supercrafted §5\ue007 Flawless Onyx Gemstone§e!"), 20_000);
		book.inventory(Map.of(), 0);
		book.sacksMessage(5, List.of(), List.of(new ItemCount("Fine Onyx Gemstone", 80)), 20_300);
		book.ingredient(new SackText.Tier("Fine Onyx Gemstone", 160), 20_400);
		assertEquals(80, book.sack("Fine Onyx Gemstone").count());
		book.ingredient(new SackText.Tier("Fine Onyx Gemstone", 79), 21_500);
		assertEquals(79, book.sack("Fine Onyx Gemstone").count());
	}

	private static List<Slot> orders(String... lore) {
		return List.of(new Slot("§aManage Orders", List.of(lore)));
	}

	@Test
	void claimOnlyOnceFilled() {
		SackText.Offer filled = (SackText.Offer) text.chat("§r§6[Bazaar] §eYour §6Sell Offer §efor §a1§7x §6\ue007 Perfect Onyx Gemstone §ewas filled!");
		assertEquals(new SackText.Offer(SackText.OfferChange.FILLED, "Perfect Onyx Gemstone", 1), filled);
		assertNull(text.chat("§r§6[Bazaar] §eYour §aBuy Order §efor §a3§7x §5Umber Key §ewas filled!"));
		assertEquals(true, text.toClaim(orders("§7Orders: §e1", "", "§eYou have §677.7 coins §eto claim!", "", "§eClick to manage!")));
		assertEquals(false, text.toClaim(orders("§7You don't have any ongoing orders.", "", "§eClick to manage!")));
		assertNull(text.toClaim(orders("§8Loading...")));
		assertNull(text.toClaim(orders("§7You don't have any ongoing orders", "§7for this product.", "", "§8You have 1 other order.", "", "§eClick to manage!")));
		SackBook book = new SackBook();
		book.offer(new SackText.Offer(SackText.OfferChange.SETUP, "Flawless Jade Gemstone", 15));
		book.offer(filled);
		assertFalse(book.toClaim());
		book.offer(new SackText.Offer(SackText.OfferChange.FILLED, "Flawless Jade Gemstone", 15));
		assertTrue(book.toClaim());
		book.offer(new SackText.Offer(SackText.OfferChange.CLAIMED, "Flawless Jade Gemstone", 15));
		assertFalse(book.toClaim());
	}

	@Test
	void npcSaleLowersTheInventory() {
		SackBook book = new SackBook();
		book.inventory(Map.of("Flawless Peridot Gemstone", 4L), 0);
		book.npcSold("Flawless Peridot Gemstone", 1);
		assertEquals(3, book.inventory("Flawless Peridot Gemstone"));
		book.npcSold("Raw Iron", 64);
		assertEquals(0, book.inventory("Raw Iron"));
	}

	@Test
	void profileSwitchClears() {
		SackBook book = new SackBook();
		assertFalse(book.profile("uuid31"));
		book.gemSack(text.gemSack(GEM_SACK), 1_000);
		book.sellSacks(text.sellSacks(LORE_12_18), 2_000);
		assertFalse(book.profile("uuid31"));
		assertEquals(72_423, book.sack("Flawed Jade Gemstone").count());
		assertTrue(book.profile("uuid8"));
		assertTrue(book.sacks().isEmpty());
		assertNull(book.sellSacks());
		assertFalse(book.counted());
	}

	private static final String BLOCK = "Enchanted Gold Block";

	private SackBook sameInBoth() {
		SackBook book = new SackBook();
		book.sellSacks(text.sellLore(List.of("§r §a45§7x §9Enchanted Gold Block §7for §63,000,000 coins", "", "§7You earn: §62,966,250 coins")), 1_000);
		book.inventory(Map.of(BLOCK, 45L), 1_000);
		return book;
	}

	@Test
	void saleOfTheSameAmountLeavesOnlyOnePlace() {
		SackBook inventory = sameInBoth();
		inventory.bazaarSold(BLOCK, 45, 3_000);
		inventory.inventory(Map.of(), 3_500);
		inventory.inventory(Map.of(), 6_000);
		assertEquals(45, inventory.held(BLOCK));
		assertEquals(0, inventory.inventory(BLOCK));

		SackBook readFirst = sameInBoth();
		readFirst.inventory(Map.of(), 2_900);
		readFirst.bazaarSold(BLOCK, 45, 3_000);
		assertEquals(45, readFirst.sack(BLOCK).count());

		SackBook sacks = sameInBoth();
		sacks.bazaarSold(BLOCK, 45, 3_000);
		sacks.inventory(Map.of(BLOCK, 45L), 3_500);
		assertEquals(45, sacks.sack(BLOCK).count());
		sacks.inventory(Map.of(BLOCK, 45L), 4_500);
		assertEquals(0, sacks.sack(BLOCK).count());
		assertEquals(45, sacks.inventory(BLOCK));
		sacks.sacksMessage(5, List.of(), List.of(new ItemCount(BLOCK, 45)), 6_000);
		assertEquals(45, sacks.held(BLOCK));
	}

	@Test
	void sacksMessageSettlesTheSale() {
		SackBook book = sameInBoth();
		book.bazaarSold(BLOCK, 45, 3_000);
		book.sacksMessage(5, List.of(), List.of(new ItemCount(BLOCK, 45)), 3_400);
		book.inventory(Map.of(BLOCK, 45L), 5_000);
		assertEquals(0, book.sack(BLOCK).count());
		assertEquals(45, book.inventory(BLOCK));
	}

	@Test
	void takenOutOfASackCountsOnce() {
		SackBook book = sameInBoth();
		book.inventory(Map.of(), 2_000);
		assertEquals(45, book.held(BLOCK));
		book.inventory(Map.of(BLOCK, 45L), Set.of(BLOCK), 3_000);
		assertEquals(45, book.held(BLOCK));
		book.npcSold(BLOCK, 45);
		assertEquals(0, book.held(BLOCK));
		book.sacksMessage(30, List.of(), List.of(new ItemCount(BLOCK, 45)), 20_000);
		assertEquals(0, book.held(BLOCK));
	}

	@Test
	void takenOutCountsOnceWhenTheMessageIsFirst() {
		SackBook book = sameInBoth();
		book.inventory(Map.of(), 2_000);
		book.sacksMessage(5, List.of(), List.of(new ItemCount(BLOCK, 20)), 60_000);
		book.inventory(Map.of(BLOCK, 20L), Set.of(BLOCK), 60_700);
		assertEquals(45, book.held(BLOCK));
	}

	@Test
	void takenOutCountsOnceRightAfterAScreen() {
		SackBook book = sameInBoth();
		book.inventory(Map.of(), 2_000);
		book.sacksMessage(5, List.of(), List.of(new ItemCount(BLOCK, 20)), 4_000);
		book.inventory(Map.of(BLOCK, 20L), Set.of(BLOCK), 4_700);
		assertEquals(45, book.held(BLOCK));
	}

	@Test
	void anotherItemComingInDoesNotComeOutOfTheOpenSack() {
		SackBook book = sameInBoth();
		book.inventory(Map.of(), 2_000);
		book.inventory(Map.of(BLOCK, 45L), Set.of("Titanium"), 3_000);
		assertEquals(90, book.held(BLOCK));
	}

	@Test
	void onlyOtherSacksHideWhatTheyHold() {
		assertFalse(text.otherSack("§rGemstones Sack"));
		assertFalse(text.otherSack("§rSack of Sacks"));
		assertFalse(text.otherSack("§rBazaar ➜ Mining"));
		assertTrue(text.otherSack("§rMining Sack"));
	}

	@Test
	void sameLoreCountsAgainAfterAWhile() {
		SackBook book = new SackBook();
		book.gemSack(List.of(new SackText.Tier("Flawed Jade Gemstone", 200_000)), 1_000);
		SellSacks lore = text.sellSacks(LORE_12_18);
		book.sellSacks(lore, 2_000);
		book.bazaarSold("Flawed Jade Gemstone", 71_680, 3_000);
		book.sellSacks(lore, 7_000);
		assertTrue(book.sellSacks().lines().isEmpty());
		book.sellSacks(lore, 13_000);
		assertEquals(lore, book.sellSacks());
	}

	@Test
	void recipeCountHoldsAgainstALoreShortOfOrders() {
		SackBook book = new SackBook();
		book.ingredient(new SackText.Tier("Fine Onyx Gemstone", 1_245), 1_000);
		assertFalse(book.counted());
		book.sellSacks(text.sellLore(List.of("§r §a1,165§7x §9\ue007 Fine Onyx Gemstone §7for §643,105,350 coins", "", "§7You earn: §642,620,414 coins", "",
				"§cSome items can't be sold!", "§7(Not enough orders)")), 5_000);
		assertEquals(1_245, book.sack("Fine Onyx Gemstone").count());
	}

	@Test
	void sameLoreAfterAnotherCountIsAChange() {
		SackBook book = new SackBook();
		SellSacks lore = text.sellSacks(LORE_12_18);
		book.sellSacks(lore, 1_000);
		book.ingredient(new SackText.Tier("Flawed Jade Gemstone", 7), 2_000);
		int changes = book.changes();
		book.sellSacks(lore, 20_000);
		assertTrue(book.changes() > changes);
		changes = book.changes();
		book.sellSacks(lore, 21_000);
		assertEquals(changes, book.changes());
	}

	@Test
	void salesAreKeptUntilThePricesAreNewer() {
		SackBook book = new SackBook();
		book.bazaarSold("Flawless Jade Gemstone", 3, 10_000);
		book.bazaarSold("Flawless Jade Gemstone", 2, 20_000);
		assertEquals(Map.of("Flawless Jade Gemstone", 5L), book.soldAfter(9_000));
		assertEquals(Map.of("Flawless Jade Gemstone", 2L), book.soldAfter(10_000));
		assertEquals(Map.of(), book.soldAfter(20_000));
	}
}
