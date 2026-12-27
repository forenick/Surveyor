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
import dev.skysurveyor.settings.MoneySettings.RareDrops;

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
		ShaftValue.Prices prices = PRICES::get;
		return prices.withMeter(meter);
	}

	private static PriceRules rules(RngMeter meter, MoneySettings settings) {
		return new PriceRules(prices(meter), settings, IDS, PATTERNS);
	}

	private static RngMeter picked(String item, double need) {
		return new RngMeter(item, need, LOCKET.xp(), LOCKET.boost());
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
		assertEquals(new RngMeter("Shattered Locket", 2_500_000, Map.of("Lapis", 500.0, "Umber", 2_500.0, "Tungsten", 2_500.0, "Vanguard", 25_000.0), 10), LOCKET);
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
		assertEquals(0, rules(none, MoneySettings.DEFAULTS).meterInRate("Umber"));
	}

	@Test
	void aResetKeepsTheLastPick() {
		RngMeter reset = LOCKET.read(PATTERNS, NAME, LORE.subList(0, 14));
		assertEquals(LOCKET, reset);
		assertEquals(642_400, rules(reset, MoneySettings.DEFAULTS).meterCoins("Umber"), 1e-6);
		assertEquals(LOCKET, LOCKET.read(PATTERNS, NAME, LORE.subList(0, 16)), "a drop without the XP it needs");
	}

	@Test
	void anotherPickReplacesTheLast() {
		List<String> key = LORE.stream().map(line -> line.replace("Shattered Locket", "Skeleton Key").replace("2.5M", "1.25M")).toList();
		assertEquals(picked("Skeleton Key", 1_250_000), LOCKET.read(PATTERNS, NAME, LORE.subList(0, 14)).read(PATTERNS, NAME, key));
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

	@Test
	void theRateGetsItTheTotalDoesnt() {
		JournalEntry entry = shaft(corpse("Lapis", "Suspicious Scrap"), corpse("Umber", "Suspicious Scrap"));
		Worth with = worth(entry, LOCKET, MoneySettings.DEFAULTS);
		Worth without = worth(entry, RngMeter.NONE, MoneySettings.DEFAULTS);
		assertEquals(without.coins(), with.coins(), 1e-6);
		assertEquals(without.rateCoins() + 642_400 + 128_480, with.rateCoins(), 1e-6);
		assertEquals(770_880, with.rare().meter(), 1e-6);

		MoneySettings asDropped = MoneySettings.DEFAULTS.withRareDrops(RareDrops.AS_DROPPED);
		assertEquals(worth(entry, RngMeter.NONE, asDropped).rateCoins(), worth(entry, LOCKET, asDropped).rateCoins(), 1e-6);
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
		assertEquals(dropped.rare().avg() + 88_000, dropped.rateCoins(), 1e-6);

		// common in the Umber table, so without the meter it counts as it drops
		RngMeter egg = picked("Blue Goblin Egg", 60_000);
		double each = 1_800_000 * (1 - 1.125 / 100);
		Worth with = worth(shaft(corpse("Umber", "Blue Goblin Egg")), egg, MoneySettings.DEFAULTS);
		Worth without = worth(shaft(corpse("Umber", "Blue Goblin Egg")), RngMeter.NONE, MoneySettings.DEFAULTS);
		assertEquals(each, with.coins(), 1e-6);
		assertEquals(0, without.rare().dropped());
		assertEquals(without.rateCoins() - each + 5.5 * 80 / 6_640 * each + 2_750 / 60_000.0 * each, with.rateCoins(), 1e-6);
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
		assertEquals("{\"item\":\"Shattered Locket\",\"need\":2500000.0,\"xp\":{\"Lapis\":500.0,\"Tungsten\":2500.0,\"Umber\":2500.0,\"Vanguard\":25000.0},\"boost\":10.0}",
				LOCKET.toJson());
		assertEquals(RngMeter.NONE, RngMeter.fromJson(RngMeter.NONE.toJson()));
		assertEquals(RngMeter.NONE, RngMeter.fromJson(""));
	}
}
