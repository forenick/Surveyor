package dev.skysurveyor.settings;

import dev.skysurveyor.settings.Setting.Action;
import dev.skysurveyor.settings.Setting.Choice;
import dev.skysurveyor.settings.Setting.Option;
import dev.skysurveyor.settings.Setting.Toggle;

// what a setting is set to, in a few letters for its line in the list
public final class SettingText {
	private SettingText() {
	}

	public static String value(Setting setting, Settings settings) {
		return switch (setting) {
			case Choice<?> choice -> picked(choice, settings);
			case Setting.Number number -> amount(number, settings);
			case Toggle toggle when SettingsList.SWAP_DRILL.equals(toggle.name()) -> amount(toggle.beside(), settings) + " Cold";
			case Toggle toggle when toggle.beside() != null -> amount(toggle.beside(), settings);
			case Toggle toggle when toggle.pick() != null -> picked(toggle.pick(), settings);
			case Toggle toggle -> "";
			case Action action when SettingsList.PER_ITEM.equals(action.id()) -> perItem(settings.money().rules().rules().size());
			case Action action -> "";
		};
	}

	// "s" is glued to its number elsewhere, next to a word it reads as part of it
	private static String unit(Setting.Number number) {
		return "s".equals(number.unit()) ? " s" : number.unit();
	}

	private static String amount(Setting.Number number, Settings settings) {
		return number.show(number.get().applyAsDouble(settings)) + unit(number);
	}

	public static <T> String picked(Choice<T> choice, Settings settings) {
		T value = choice.get().apply(settings);
		return choice.options().stream().filter(o -> o.value().equals(value)).map(Option::label).findFirst().orElse(String.valueOf(value));
	}

	private static String perItem(int rules) {
		return rules == 0 ? "" : rules + (rules == 1 ? " item" : " items");
	}
}
