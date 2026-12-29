package dev.skysurveyor.screen;

import java.util.function.Supplier;

import dev.skysurveyor.settings.LooksSettings;

// what a player chose for the look of Surveyor's own screens
public final class ScreenLook {
	private static Supplier<LooksSettings> settings = () -> LooksSettings.DEFAULTS;

	private ScreenLook() {
	}

	public static void of(Supplier<LooksSettings> looks) {
		settings = looks;
	}

	static int panel() {
		return settings.get().panelColour();
	}

	// the colour code of what is open or picked
	public static String on() {
		return "§" + settings.get().highlight().code;
	}

	public static int onRgb() {
		return settings.get().highlight().rgb;
	}
}
