package dev.skysurveyor.screen;

import java.util.List;

import dev.skysurveyor.progression.HotmPlans;

enum NavPage {
	SESSIONS("Sessions"), STATS("Stats"), CALCULATOR("Calculator"), UPGRADES("Upgrades"), HOTM("HOTM"), PLAYERS("Players"), LOCKER("Locker"), CHANGELOG("Changelog"), EDIT_HUD("Edit HUD"),
	SETTINGS("Settings");

	record Group(String title, List<NavPage> pages) {
	}

	static final List<Group> GROUPS = List.of(new Group("Track", List.of(SESSIONS, STATS)), new Group("Plan", plan()), new Group("You", List.of(PLAYERS, LOCKER)),
			new Group("Set up", List.of(CHANGELOG, EDIT_HUD, SETTINGS)));

	final String label;

	NavPage(String label) {
		this.label = label;
	}

	private static List<NavPage> plan() {
		return HotmPlans.ON ? List.of(CALCULATOR, UPGRADES, HOTM) : List.of(CALCULATOR, UPGRADES);
	}
}
