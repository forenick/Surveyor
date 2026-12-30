package dev.skysurveyor.screen;

import java.util.List;

import dev.skysurveyor.settings.WearSettings;

enum NavPage {
	SESSIONS("Sessions"), STATS("Stats"), CALCULATOR("Calculator"), UPGRADES("Upgrades"), HOTM("HOTM"), PLAYERS("Players"), LOCKER("Locker"), CHANGELOG("Changelog"), EDIT_HUD("Edit HUD"),
	SETTINGS("Settings");

	record Group(String title, List<NavPage> pages) {
	}

	static final List<Group> GROUPS = List.of(new Group("Track", List.of(SESSIONS, STATS)), new Group("Plan", List.of(CALCULATOR, UPGRADES, HOTM)), new Group("You", WearSettings.ON ? List.of(PLAYERS, LOCKER) : List.of(PLAYERS)),
			new Group("Set up", List.of(CHANGELOG, EDIT_HUD, SETTINGS)));

	final String label;

	NavPage(String label) {
		this.label = label;
	}
}
