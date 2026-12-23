package dev.skysurveyor.screen;

import java.util.List;

enum NavPage {
	SESSIONS("Sessions"), STATS("Stats"), CALCULATOR("Calculator"), UPGRADES("Upgrades"), HOTM("HOTM"), EDIT_HUD("Edit HUD"), SETTINGS("Settings");

	record Group(String title, List<NavPage> pages) {
	}

	static final List<Group> GROUPS = List.of(new Group("Track", List.of(SESSIONS, STATS)), new Group("Plan", List.of(CALCULATOR, UPGRADES, HOTM)),
			new Group("Set up", List.of(EDIT_HUD, SETTINGS)));

	final String label;

	NavPage(String label) {
		this.label = label;
	}
}
