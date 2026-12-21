package dev.skysurveyor.hud;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.GemTier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GemPriceTest {
	private static final Map<String, ItemPrice> BOOK = Map.of("FINE_JADE_GEM", new ItemPrice(25_000.0, 27_000.0, null),
			"FLAWLESS_JADE_GEM", new ItemPrice(2_000_000.0, 2_100_000.0, null));
	private static final EntryShaft JADE = EntryShaft.examples().getFirst();
	private static final EntryShaft TUNGSTEN = new EntryShaft("TUNG", "1", List.of(), Map.of(), List.of(), null, null, false, null);

	private static Object price(MoneySettings settings, EntryShaft shaft) {
		PriceRules rules = new PriceRules(BOOK::get, settings, ItemIds.bundled(Map.of()), TextPatterns.defaults());
		return new HudData().gemPrices(rules).shaft(shaft, ShaftNames.defaults()).get(HudValue.GEM_PRICE, null);
	}

	@Test
	void jadeAtFlawless() {
		assertEquals(2_000_000.0 * MoneySettings.DEFAULTS.taxFactor(), price(MoneySettings.DEFAULTS, JADE));
	}

	@Test
	void jadeAtFine() {
		assertEquals(25_000.0 * MoneySettings.DEFAULTS.taxFactor(), price(MoneySettings.DEFAULTS.withGemTier(GemTier.FINE), JADE));
	}

	@Test
	void emptyWithoutAGem() {
		assertNull(price(MoneySettings.DEFAULTS, TUNGSTEN));
		assertNull(price(MoneySettings.DEFAULTS, EntryShaft.examples().get(2)), "vanguard");
		assertNull(new HudData().gemPrices(null).shaft(JADE, ShaftNames.defaults()).get(HudValue.GEM_PRICE, null), "no prices yet");
	}
}
