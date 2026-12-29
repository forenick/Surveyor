package dev.skysurveyor.screen;

import java.util.List;

enum NavPage {
	SESSIONS("Sessions"), STATS("Stats"), CALCULATOR("Calculator"), UPGRADES("Upgrades"), HOTM("HOTM"), LOCKER("Locker"), CHANGELOG("Changelog"), EDIT_HUD("Edit HUD"),
	SETTINGS("Settings");

	record Group(String title, List<NavPage> pages) {
	}

	static final List<Group> GROUPS = List.of(new Group("Track", List.of(SESSIONS, STATS)), new Group("Plan", List.of(CALCULATOR, UPGRADES, HOTM)), new Group("Cosmetics", List.of(LOCKER)),
			new Group("Set up", List.of(CHANGELOG, EDIT_HUD, SETTINGS)));

	final String label;

	NavPage(String label) {
		this.label = label;
	}
}
