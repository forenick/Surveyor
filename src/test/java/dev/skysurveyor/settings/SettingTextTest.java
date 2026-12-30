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
		assertEquals("Best", value("Gem tier"));
		assertEquals("Title", value(SettingsList.ENTRY_TITLE));
		assertEquals("5s", value(SettingsList.COUNTDOWN_ALERT));
	}

	@Test
	void numbersShowTheirUnit() {
		assertEquals("30s", value(SettingsList.COOLDOWN_ALERT));
		assertEquals("50 Cold", value(SettingsList.SWAP_DRILL));
		assertEquals("80%", value("Menu background"));
		assertEquals("3 min", value("Vanguard sales"));
	}

	@Test
	void sellToShowsEveryWayThatIsOn() {
		MoneySettings money = Settings.DEFAULTS.money();
		assertEquals("Insta-sell, NPC", value("Sell to"));
		assertEquals("Insta-sell, NPC, Sell offer", SettingText.value(named("Sell to"), Settings.DEFAULTS.withMoney(money.withSellTo(true, true))));
		assertEquals("Insta-sell", SettingText.value(named("Sell to"), Settings.DEFAULTS.withMoney(money.withSellTo(false, false))));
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
