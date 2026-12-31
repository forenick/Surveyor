package dev.skysurveyor.money;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RareDropsTest {
	private static final ItemIds IDS = ItemIds.bundled(Map.of());
	private static final Map<String, ItemPrice> PRICES = Map.of("SKELETON_KEY", new ItemPrice(null, null, 40_000_000.0), "TUNGSTEN_KEY",
			new ItemPrice(3_000_000.0, 3_300_000.0, null), "SUSPICIOUS_SCRAP", new ItemPrice(80_000.0, 90_000.0, null), "DEAD_MANS_CHESTPLATE",
			new ItemPrice(null, null, 50_000.0));
	private static final MoneySettings COUNTED = MoneySettings.DEFAULTS;
	private static final MoneySettings LEFT_OUT = MoneySettings.DEFAULTS.withRareLoot(false);
	private static final long START = 1_800_000_000_000L;
	private static final long TEN_MIN = 600_000;
	private static final double TAX = 1 - 1.125 / 100;
	private static final double TUNGSTEN_AVG = 5.5 * (4 * 40_000_000.0 + 10 * 3_000_000.0 * TAX) / 6_640;

	private static JournalEntry shaft(CorpseLoot... loots) {
		return EntryBuilder.entry().sessionId(START).shaftId("TUNG_1").enteredAt(START).durationMillis(TEN_MIN).loots(List.of(loots)).build();
	}

	private static CorpseLoot tungsten(boolean bonus, ItemCount... items) {
		return new CorpseLoot("Tungsten", bonus, List.of(items), 9_000);
	}

	private static ShaftValue value(JournalEntry entry, MoneySettings settings) {
		return new Valuation(PRICES::get, settings, IDS).value(entry);
	}

	@Test
	void avgByHand() {
		JournalEntry entry = shaft(tungsten(false, new ItemCount("Suspicious Scrap", 2)));
		ShaftValue value = value(entry, COUNTED);
		assertEquals(0, value.rare().dropped());
		assertEquals(TUNGSTEN_AVG, value.rare().avg(), 1e-6);
		assertEquals(157_099.96, value.rare().avg(), 0.01);
		assertEquals(TUNGSTEN_AVG / 5.5 * 5, value.rare().rolled(), 1e-6);
		assertEquals(TUNGSTEN_AVG / 5.5 * 6.5, value(shaft(tungsten(true)), COUNTED).rare().avg(), 1e-6);
	}

	private static Worth worth(JournalEntry entry, MoneySettings settings) {
		return new SessionMoney(new Valuation(PRICES::get, settings, IDS), Excluded.NONE).of(JournalStats.sessions(List.of(entry)).getFirst());
	}

	@Test
	void theRateCountsWhatDropped() {
		Worth worth = worth(shaft(tungsten(false, new ItemCount("Skeleton Key", 1), new ItemCount("Suspicious Scrap", 2))), COUNTED);
		assertEquals(40_000_000.0, worth.rare().dropped(), 1e-6);
		assertEquals(TUNGSTEN_AVG, worth.rare().avg(), 1e-6);
		assertEquals(worth.coins() * 3_600_000 / worth.moneyMillis(), worth.perHour(), 1e-3);
		assertEquals(worth.coins() - 40_000_000 + TUNGSTEN_AVG, worth.averageCoins(), 1e-6);
	}

	@Test
	void leftOutOfTheTotalAndTheRate() {
		JournalEntry lucky = shaft(tungsten(false, new ItemCount("Skeleton Key", 1), new ItemCount("Suspicious Scrap", 2)));
		Worth plain = worth(shaft(tungsten(false, new ItemCount("Suspicious Scrap", 2))), COUNTED);
		Worth out = worth(lucky, LEFT_OUT);
		assertEquals(plain.coins(), out.coins(), 1e-6);
		assertEquals(plain.perHour(), out.perHour(), 1e-3);
		assertEquals(out.coins(), out.averageCoins(), 1e-6, "nor as an average");
		assertEquals(value(lucky, COUNTED).corpses().getFirst().rolledLoot(), value(lucky, LEFT_OUT).corpses().getFirst().rolledLoot(), 1e-6, "the calculator");
	}

	@Test
	void oneItemCanBeCommonAndRare() {
		CorpseLoot one = new CorpseLoot("Lapis", false, List.of(new ItemCount("Bejeweled Handle", 1)), 500);
		CorpseLoot two = new CorpseLoot("Lapis", false, List.of(new ItemCount("Bejeweled Handle", 2)), 500);
		Map<String, ItemPrice> prices = Map.of("BEJEWELED_HANDLE", new ItemPrice(null, null, 50_000.0));
		assertEquals(50_000, new Valuation(prices::get, LEFT_OUT, IDS).value(shaft(two, one)).net(), 1e-6);
		SessionMoney money = new SessionMoney(new Valuation(prices::get, LEFT_OUT, IDS), Excluded.NONE);
		MoneyStats.ItemCoins handles = money.breakdown(JournalStats.sessions(List.of(shaft(two, one))).getFirst()).items().get(ShaftValue.Part.CORPSES)
				.get("Bejeweled Handle");
		assertEquals(new MoneyStats.ItemCoins(1, 2, 50_000.0), handles);
		assertEquals(150_000, new Valuation(prices::get, COUNTED, IDS).value(shaft(two, one)).net(), 1e-6);
	}

	@Test
	void theDyeIsRareToo() {
		Map<String, ItemPrice> prices = Map.of("DYE_FROSTBITTEN", new ItemPrice(null, null, 245_000_000.0));
		JournalEntry entry = shaft(new CorpseLoot("Umber", false, List.of(new ItemCount("Frostbitten Dye", 1)), 9_000));
		assertEquals(245_000_000, new Valuation(prices::get, COUNTED, IDS).value(entry).net(), 1e-6);
		assertEquals(0, new Valuation(prices::get, LEFT_OUT, IDS).value(entry).net(), 1e-6);
	}

	@Test
	void luckUsesWhatCorpsesReallyRoll() {
		assertEquals(40_000_000 - TUNGSTEN_AVG / 5.5 * 5, value(shaft(tungsten(false, new ItemCount("Skeleton Key", 1))), COUNTED).rare().luck(), 1e-6);
		assertEquals(-TUNGSTEN_AVG / 5.5 * 5, value(shaft(tungsten(false)), COUNTED).rare().luck(), 1e-6);
		assertEquals(0, value(shaft(tungsten(false, new ItemCount("Skeleton Key", 1))), LEFT_OUT).rare().luck(), 1e-6);
	}

	@Test
	void vanguardChestplateHasNoWeight() {
		JournalEntry entry = shaft(new CorpseLoot("Vanguard", false, List.of(new ItemCount("Dead Man's Chestplate", 1)), 25_000));
		ShaftValue value = value(entry, COUNTED);
		assertEquals(50_000.0, value.rare().dropped(), 1e-6);
		assertEquals(6.5 * 10 * 40_000_000.0 / 3_515, value.rare().avg(), 1e-6);
	}

	@Test
	void liveShaftAddsItsRare() {
		JournalEntry entry = shaft(tungsten(false, new ItemCount("Skeleton Key", 1)));
		ShaftValue inside = value(entry, COUNTED);
		SessionMoney money = new SessionMoney(new Valuation(PRICES::get, COUNTED, IDS), Excluded.NONE);
		Worth live = money.live(START, List.of(), List.of(), List.of(), 120_000, START + TEN_MIN, inside.net(), inside.rare());
		assertEquals(inside.net(), live.coins(), 1e-6);
		assertEquals(inside.net() - 40_000_000 + TUNGSTEN_AVG, live.averageCoins(), 1e-6);
	}

	@Test
	void aLuckyCorpseTeachesItsAverage() {
		ShaftValue lucky = value(shaft(tungsten(false, new ItemCount("Skeleton Key", 1), new ItemCount("Suspicious Scrap", 2))), COUNTED);
		ShaftValue plain = value(shaft(tungsten(false, new ItemCount("Suspicious Scrap", 2))), COUNTED);
		assertEquals(plain.corpses().getFirst().averageLoot(), lucky.corpses().getFirst().averageLoot(), 1e-6);
		assertEquals(40_000_000 + plain.corpses().getFirst().loot(), lucky.corpses().getFirst().loot(), 1e-6);
	}
}
