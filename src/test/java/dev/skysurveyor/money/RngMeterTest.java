package dev.skysurveyor.money;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RngMeterTest {
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final ItemIds IDS = ItemIds.bundled(Map.of());
	private static final String NAME = "§dFrozen Corpses RNG Meter";
	private static final List<String> LORE = List.of("§7Your §bFrozen Corpse RNG Meter §7fills", "§7with varying amounts of §9XP §7every",
			"§7time you loot a §bFrozen Corpse §7while", "§7in the §bGlacite Mineshafts§7!", "", "§9Lapis §bCorpse§f: §9500 XP",
			"§6Umber§f/§7Tungsten §bCorpse§f: §92,500 XP", "§fVanguard §bCorpse§f: §925,000 XP", "", "§7Your selected §dRNG Drop §7will be",
			"§7guaranteed to appear in a viable", "§bFrozen Corpse §7once your RNG Meter", "§7is full!", "", "§7Selected Drop",
			"§6Shattered Locket", "", "§7Progress: §d51.3§5%", "§d§l§m             §f§l§m            §r §d1,282,450§5/§d2.5M", "", "§eClick to view!");
	private static final List<String> PITY = List.of("§8Global", "", "§7Your §dRNG Meter §7fills §a+10% §7faster.", "", "§7Source: §6Daemon Shard §8(L18)",
			"§7Rarity: §6§lLEGENDARY", "§7Enabled: §aYes", "", "§7Attribute Level: §a10 §7(§c§lMAX!§7)");
	private static final RngMeter LOCKET = RngMeter.NONE.read(PATTERNS, NAME, LORE).read(PATTERNS, "§6Pity X", PITY);
	private static final Map<String, ItemPrice> PRICES = Map.of("SHATTERED_PENDANT", new ItemPrice(null, null, 584_000_000.0), "SUSPICIOUS_SCRAP",
			new ItemPrice(80_000.0, 90_000.0, null), "SKELETON_KEY", new ItemPrice(null, null, 40_000_000.0), "GOBLIN_EGG_BLUE",
			new ItemPrice(1_800_000.0, 1_900_000.0, null));
	private static final long START = 1_800_000_000_000L;

	private static ShaftValue.Prices prices(RngMeter meter) {
		return ShaftValue.Prices.of(PRICES::get, meter);
	}

	private static PriceRules rules(RngMeter meter, MoneySettings settings) {
		return new PriceRules(prices(meter), settings, IDS, PATTERNS);
	}

	private static RngMeter picked(String item, double need) {
		return new RngMeter(item, need, LOCKET.xp(), LOCKET.boost(), LOCKET.stored(), true);
	}

	private static JournalEntry shaft(CorpseLoot... loots) {
		return EntryBuilder.entry().sessionId(START).shaftId("TUNG_1").enteredAt(START).durationMillis(600_000).loots(List.of(loots)).build();
	}

	private static CorpseLoot corpse(String type, String item) {
		return new CorpseLoot(type, false, List.of(new ItemCount(item, 1)), 9_000);
	}

	private static Worth worth(JournalEntry entry, RngMeter meter, MoneySettings settings) {
		return new SessionMoney(new Valuation(prices(meter), settings, IDS), Excluded.NONE).of(JournalStats.sessions(List.of(entry)).getFirst());
	}

	@Test
	void readsTheMenus() {
		assertEquals(new RngMeter("Shattered Locket", 2_500_000, Map.of("Lapis", 500.0, "Umber", 2_500.0, "Tungsten", 2_500.0, "Vanguard", 25_000.0), 10, 1_282_450.0, true), LOCKET);
		for (String title : List.of("§rRNG Meter", "§rFrozen Corpses RNG Meter", "§rFrozen Corpse Milestones", "§r(11/12) Attribute Menu")) {
			assertTrue(RngMeter.isMenu(PATTERNS, title), title);
		}
		assertFalse(RngMeter.isMenu(PATTERNS, "§rCrystal Nucleus RNG Meter"));
	}

	@Test
	void otherItemsChangeNothing() {
		assertEquals(LOCKET, LOCKET.read(PATTERNS, "§dCrystal Nucleus RNG Meter", LORE));
		assertEquals(LOCKET, LOCKET.read(PATTERNS, "§cClose", List.of()));
		assertEquals(LOCKET, LOCKET.read(PATTERNS, NAME, List.of()), "lore not in yet");
	}

	@Test
	void neverPickedCountsNothing() {
		RngMeter none = RngMeter.NONE.read(PATTERNS, "§6Pity X", PITY).read(PATTERNS, NAME, LORE.subList(0, 14));
		assertNull(none.item());
		assertEquals(10, none.boost());
		assertEquals(0, rules(none, MoneySettings.DEFAULTS).meterCoins("Umber"));
	}

	@Test
	void aResetKeepsTheLastPick() {
		RngMeter reset = LOCKET.read(PATTERNS, NAME, LORE.subList(0, 14));
		assertEquals(new RngMeter(LOCKET.item(), LOCKET.need(), LOCKET.xp(), LOCKET.boost(), 1_282_450.0, false), reset);
		assertTrue(reset.sameCoins(LOCKET));
		assertEquals(642_400, rules(reset, MoneySettings.DEFAULTS).meterCoins("Umber"), 1e-6);
		assertEquals(LOCKET, LOCKET.read(PATTERNS, NAME, LORE.subList(0, 16)), "its XP line can't be read");
		List<String> none = LORE.subList(0, 16).stream().map(line -> line.replace("Shattered Locket", "None")).toList();
		assertEquals(reset, LOCKET.read(PATTERNS, NAME, none));
	}

	@Test
	void theDropsShowTheXpWithNothingPicked() {
		RngMeter none = LOCKET.read(PATTERNS, NAME, LORE.subList(0, 14));
		List<String> plate = List.of("§7Odds: §9Rare §7(4.5519%)", "", "§7Frozen Corpse XP: §d1,284,100§5/§d60,000", "", "§eClick to select!");
		RngMeter read = none.read(PATTERNS, "§9Refined Umber", plate);
		assertEquals(1_284_100, read.stored());
		assertEquals(false, read.selected());
	}

	// 1,282,450 to 1,284,100 between two menus, with three Lapis corpses looted
	@Test
	void corpsesFillIt() {
		RngMeter filled = LOCKET;
		for (int i = 0; i < 3; i++) filled = filled.looted(corpse("Lapis", "Suspicious Scrap"));
		assertEquals(1_284_100, filled.stored(), 1e-6);
		assertEquals(1_282_450 + 27_500, LOCKET.looted(corpse("Vanguard", "Suspicious Scrap")).stored(), 1e-6);
		assertTrue(filled.sameCoins(LOCKET));
		RngMeter unseen = new RngMeter("Shattered Locket", 2_500_000, LOCKET.xp(), 10);
		assertEquals(unseen, unseen.looted(corpse("Lapis", "Suspicious Scrap")));
	}

	@Test
	void theDropItselfEmptiesIt() {
		CorpseLoot vanguard = corpse("Vanguard", "Shattered Locket");
		assertEquals(27_500, LOCKET.looted(vanguard).stored(), 1e-6);
		RngMeter off = new RngMeter(LOCKET.item(), LOCKET.need(), LOCKET.xp(), 10, 1_282_450.0, false);
		assertEquals(1_309_950, off.looted(vanguard).stored(), 1e-6);
		RngMeter full = new RngMeter(LOCKET.item(), LOCKET.need(), LOCKET.xp(), 10, 2_600_000.0, true);
		assertEquals(127_500, full.looted(vanguard).stored(), 1e-6);
	}

	@Test
	void paceFromYourCorpses() {
		MeterSwitch.Pace pace = LOCKET.pace(Map.of("Lapis", 100, "Umber", 10, "Vanguard", 2), 0.4);
		assertEquals(27_500 / 2.5e6, pace.vanguard(), 1e-12);
		assertEquals((55_000 + 27_500) / 2 / 2.5e6, pace.others(), 1e-12);
		assertEquals(6.9, pace.rolls(), 1e-12);
		assertNull(picked("Skeleton Key", 1_250_000).pace(Map.of(), 0));
	}

	@Test
	void anotherPickReplacesTheLast() {
		List<String> key = LORE.stream().map(line -> line.replace("Shattered Locket", "Skeleton Key").replace("2.5M", "1.25M")).toList();
		assertEquals(picked("Skeleton Key", 1_250_000), LOCKET.read(PATTERNS, NAME, LORE.subList(0, 14)).read(PATTERNS, NAME, key));
	}

	@Test
	void aBookCountsByEitherName() {
		for (String name : List.of("Ice Cold I", "Enchanted Book (Ice Cold I)")) {
			List<String> book = LORE.stream().map(line -> line.replace("Shattered Locket", name).replace("2.5M", "60,000")).toList();
			RngMeter read = RngMeter.NONE.read(PATTERNS, NAME, book);
			assertEquals("Enchanted Book (Ice Cold I)", read.item());
			assertTrue(read.picked("ENCHANTMENT_ICE_COLD_1"));
			assertEquals(read, read.read(PATTERNS, NAME, book));
		}
	}

	// in no loot table, but the menu has it
	@Test
	void theDyeCountsOnce() {
		RngMeter dye = picked("Frostbitten Dye", 5_000_000);
		ShaftValue.Prices prices = ShaftValue.Prices.of(id -> id.equals("DYE_FROSTBITTEN") ? new ItemPrice(null, null, 245_000_000.0) : PRICES.get(id), dye);
		assertEquals(134_750, new PriceRules(prices, MoneySettings.DEFAULTS, IDS, PATTERNS).meterCoins("Umber"), 1e-6);
		Worth dropped = new SessionMoney(new Valuation(prices, MoneySettings.DEFAULTS, IDS), Excluded.NONE)
				.of(JournalStats.sessions(List.of(shaft(corpse("Umber", "Frostbitten Dye")))).getFirst());
		assertEquals(245_000_000, dropped.rare().dropped(), 1e-6);
		assertFalse(dye.vanguardOnly());
	}

	@Test
	void percentLikeTheMenu() {
		assertEquals("51.3%", RngMeter.percent(1_282_450 / 2.5e6));
		assertEquals("99.9%", RngMeter.percent(2_499_900 / 2.5e6));
		assertEquals("100.0%", RngMeter.percent(1));
	}

	@Test
	void anAttributeTurnedOffGivesNoBoost() {
		List<String> off = PITY.stream().filter(line -> !line.contains("Enabled")).toList();
		assertEquals(0, LOCKET.read(PATTERNS, "§6Pity X", off).boost());
	}

	@Test
	void coinsByHand() {
		PriceRules rules = rules(LOCKET, MoneySettings.DEFAULTS);
		assertEquals(642_400, rules.meterCoins("Umber"), 1e-6);
		assertEquals(642_400, rules.meterCoins("Tungsten"), 1e-6);
		assertEquals(128_480, rules.meterCoins("Lapis"), 1e-6);
		assertEquals(0, rules(picked("No Such Item", 60_000), MoneySettings.DEFAULTS).meterCoins("Umber"));
	}

	private static double hourly(Worth worth, double coins) {
		return coins * 3_600_000 / worth.moneyMillis();
	}

	@Test
	void itsLineIsTheRatePlusTheMeter() {
		JournalEntry entry = shaft(corpse("Lapis", "Suspicious Scrap"), corpse("Umber", "Suspicious Scrap"));
		Worth with = worth(entry, LOCKET, MoneySettings.DEFAULTS);
		Worth without = worth(entry, RngMeter.NONE, MoneySettings.DEFAULTS);
		assertEquals(without.coins(), with.coins(), 1e-6);
		assertEquals(without.perHour(), with.perHour(), 1e-6);
		assertNull(without.withMeterPerHour());
		assertEquals(hourly(with, 642_400 + 128_480), with.withMeterPerHour() - with.perHour(), 1e-3);
		assertEquals(without.averageCoins() + 642_400 + 128_480, with.averageCoins(), 1e-6);
	}

	@Test
	void anotherRareDropStaysInIt() {
		RngMeter key = picked("Skeleton Key", 1_250_000);
		JournalEntry entry = shaft(corpse("Umber", "Skeleton Key"));
		Worth locket = worth(entry, LOCKET, MoneySettings.DEFAULTS);
		assertEquals(hourly(locket, 40_000_000 + 642_400), locket.withMeterPerHour(), 1e-3);
		Worth picked = worth(entry, key, MoneySettings.DEFAULTS);
		assertEquals(hourly(picked, 40_000_000), picked.perHour(), 1e-3);
		assertEquals(hourly(picked, 88_000), picked.withMeterPerHour(), 1e-3, "its share only");
		Worth leftOut = worth(entry, key, MoneySettings.DEFAULTS.withRareLoot(false));
		assertEquals(hourly(leftOut, 88_000), leftOut.withMeterPerHour(), 1e-3);
	}

	@Test
	void savedPricesKeepTheMeter() {
		JournalEntry entry = shaft(corpse("Umber", "Suspicious Scrap")).withPrices(Map.of("SUSPICIOUS_SCRAP", new ItemPrice(70_000.0, 75_000.0, null)));
		assertEquals(642_400, worth(entry, LOCKET, MoneySettings.DEFAULTS).rare().meter(), 1e-6);
	}

	@Test
	void aFilledMeterDoesntCountTwice() {
		RngMeter key = picked("Skeleton Key", 1_250_000);
		Worth dropped = worth(shaft(corpse("Umber", "Skeleton Key")), key, MoneySettings.DEFAULTS);
		assertEquals(40_000_000, dropped.coins(), 1e-6);
		assertEquals(dropped.rare().avg() + 88_000, dropped.averageCoins(), 1e-6);

		// common in the Umber table, so without the meter it counts as it drops
		RngMeter egg = picked("Blue Goblin Egg", 60_000);
		double each = 1_800_000 * (1 - 1.125 / 100);
		Worth with = worth(shaft(corpse("Umber", "Blue Goblin Egg")), egg, MoneySettings.DEFAULTS);
		Worth without = worth(shaft(corpse("Umber", "Blue Goblin Egg")), RngMeter.NONE, MoneySettings.DEFAULTS);
		assertEquals(each, with.coins(), 1e-6);
		assertEquals(0, without.rare().dropped());
		assertEquals(without.rare().luck(), with.rare().luck(), 1e-6, "a common pick is no rare drop");
		assertEquals(without.averageCoins() - each + 5.5 * 80 / 6_640 * each + 2_750 / 60_000.0 * each, with.averageCoins(), 1e-6);
	}

	@Test
	void keyLootHasIt() {
		PriceRules with = rules(LOCKET, MoneySettings.DEFAULTS);
		PriceRules without = rules(RngMeter.NONE, MoneySettings.DEFAULTS);
		for (boolean common : List.of(true, false)) {
			assertEquals(GuideRun.wiki(without, 0, common) + 642_400, GuideRun.wiki(with, 0, common), 1e-6);
		}
		assertEquals(642_400, GuideRun.meterInKeyLoot(Source.CALCULATED, with, KeyLoot.WIKI), 1e-6);
		assertEquals(642_400, GuideRun.meterInKeyLoot(Source.TRACKED, with, KeyLoot.OWN), 1e-6);
		assertEquals(0, GuideRun.meterInKeyLoot(Source.CALCULATED, with, KeyLoot.PRISTINE_ONLY));
		assertEquals(0, GuideRun.meterInKeyLoot(Source.SET, with, KeyLoot.WIKI));
	}

	@Test
	void theFileKeepsEverything() {
		assertEquals(LOCKET, RngMeter.fromJson(LOCKET.toJson()));
		assertEquals("{\"item\":\"Shattered Locket\",\"need\":2500000.0,\"xp\":{\"Lapis\":500.0,\"Tungsten\":2500.0,\"Umber\":2500.0,\"Vanguard\":25000.0},\"boost\":10.0,\"stored\":1282450.0,\"selected\":true}",
				LOCKET.toJson());
		assertEquals(RngMeter.NONE, RngMeter.fromJson(RngMeter.NONE.toJson()));
		String before = "{\"item\":\"Shattered Locket\",\"need\":2500000.0,\"xp\":{\"Lapis\":500.0},\"boost\":10.0}";
		assertEquals(before, RngMeter.fromJson(before).toJson(), "a file from before the stored XP");
		assertEquals(RngMeter.NONE, RngMeter.fromJson(""));
	}
}
