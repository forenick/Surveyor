package dev.skysurveyor.calc;

import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyLootWikiTest {
	// wisp + skeleton key at report 3DVS prices (12-15)
	private static final Map<String, ItemPrice> PRICES = Map.of("SUSPICIOUS_SCRAP", new ItemPrice(146_312.1, 158_628.6, null),
			"CAGED_WISP", new ItemPrice(null, null, 60_000_000.0), "SKELETON_KEY", new ItemPrice(42_747_834.4, 44_201_836.6, null));
	private static final PriceRules RULES = new PriceRules(PRICES::get, MoneySettings.DEFAULTS, ItemIds.bundled(Map.of()), TextPatterns.defaults());

	@Test
	void rareRowsLeftOut() {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of("Umber");
		double scrapOnly = CorpseLootTable.value(table, row -> row.id().equals("SUSPICIOUS_SCRAP") ? RULES.sell(row.id()) : 0.0, 0).worth();
		assertTrue(scrapOnly > 0);
		assertEquals(scrapOnly, LiveGuide.wiki(RULES, 0), 1);
	}
}
