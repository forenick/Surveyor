package dev.skysurveyor.settings;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.settings.SettingsList.Section;

import static dev.skysurveyor.settings.SettingsListTest.named;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsViewTest {
	private static final Settings NO_TITLE = Settings.DEFAULTS.withEntryTitle(Settings.DEFAULTS.entryTitle().withShow(false));
	private final SettingsView view = new SettingsView();

	@Test
	void opensOnACategory() {
		view.open(SettingsList.LOOKS, Settings.DEFAULTS);
		assertEquals("Looks", view.category().name());
		assertNull(view.picked(Settings.DEFAULTS));
	}

	@Test
	void opensOnEverySettingByName() {
		for (SettingsList.Category c : SettingsList.CATEGORIES) {
			for (Setting setting : c.settings()) {
				if (setting.folded(Settings.DEFAULTS)) continue;
				view.open(setting.name(), Settings.DEFAULTS);
				assertEquals(c, view.category());
				assertEquals(setting, view.picked(Settings.DEFAULTS));
			}
		}
	}

	@Test
	void foldedSettingOpensOnItsParent() {
		view.open("Title time", NO_TITLE);
		assertEquals(named(SettingsList.ENTRY_TITLE), view.picked(NO_TITLE));
	}

	@Test
	void unknownNameKeepsThePage() {
		view.open(SettingsList.LOOKS, Settings.DEFAULTS);
		view.open("No such setting", Settings.DEFAULTS);
		assertEquals("Looks", view.category().name());
	}

	@Test
	void categoryHidesFoldedSettingsAndSearchShowsThem() {
		Setting time = named("Title time");
		view.open(SettingsList.SHAFT, NO_TITLE);
		assertFalse(view.shown(NO_TITLE).contains(time));
		assertTrue(view.shown(Settings.DEFAULTS).contains(time));
		view.search("title time");
		assertEquals(List.of(time), view.shown(NO_TITLE));
	}

	@Test
	void searchNamesItsSectionsAfterTheCategories() {
		view.search("toast");
		assertEquals(List.of("In a shaft"), view.sections(Settings.DEFAULTS).stream().map(Section::name).toList());
		assertEquals(4, view.hits(SettingsList.CATEGORIES.get(1)));
		view.search("zzz");
		assertTrue(view.sections(Settings.DEFAULTS).isEmpty());
	}

	@Test
	void pickedSettingThatFoldsAwayIsNotPicked() {
		view.open("Title time", Settings.DEFAULTS);
		assertNull(view.picked(NO_TITLE));
	}
}
