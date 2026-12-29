package dev.skysurveyor.screen;

import java.util.function.Function;

import net.minecraft.client.gui.screens.Screen;

import dev.skysurveyor.settings.Settings;

// what the controls of a setting need from the screen they're on
interface SettingsHost {
	Settings settings();

	// false when nothing changed
	boolean apply(Function<Settings, Settings> change);

	// saves without filling the screen again: what is typed gets saved while the screen is being filled
	void keep(Function<Settings, Settings> change);

	int ticks();

	Dropdown.Open dropdown();

	Screen screen();

	int margin();
}
