package dev.skysurveyor.settings;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.money.ItemRules;

import static dev.skysurveyor.settings.SettingsListTest.named;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SettingTextTest {
	private static String value(String name) {
		return SettingText.value(named(name), Settings.DEFAULTS);
	}

	@Test
	void choicesShowTheirPick() {
		assertEquals("Insta-sell or NPC", value("Sell price"));
		assertEquals("Title", value(SettingsList.ENTRY_TITLE));
		assertEquals("5s", value(SettingsList.COUNTDOWN_ALERT));
	}

	@Test
	void numbersShowTheirUnit() {
		assertEquals("30 s", value(SettingsList.COOLDOWN_ALERT));
		assertEquals("50 Cold", value(SettingsList.SWAP_DRILL));
		assertEquals("80%", value("Menu background"));
		assertEquals("3 min", value("Vanguard sales"));
	}

	@Test
	void switchHasNothingToAdd() {
		assertEquals("", value("Ironman"));
	}

	@Test
	void perItemCountsWhatIsSet() {
		ItemRules rules = ItemRules.NONE.withSell("FLAWLESS_JADE_GEM", ItemRules.Sell.SELL_OFFER);
		assertEquals("", value("Per item"));
		assertEquals("1 item", SettingText.value(named("Per item"), Settings.DEFAULTS.withMoney(Settings.DEFAULTS.money().withItemRules(rules))));
	}
}
