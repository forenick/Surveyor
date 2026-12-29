package dev.skysurveyor.settings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSettingsTest {
	@Test
	void colorRoundTripsAndBadTextIsDefault() {
		WaypointSettings green = WaypointSettings.DEFAULTS.withColor(0x55FF55);
		assertEquals("#55FF55", green.color());
		assertEquals(0x55FF55, green.colorRgb());
		assertEquals(WaypointSettings.DEFAULTS, read("{\"color\": \"purple\", \"corpseColor\": \"teal\", \"leapColor\": \"gold\"}"));
		assertEquals("#abcdef", read("{\"fossil\": false, \"color\": \"#abcdef\"}").color());
		assertTrue(WaypointSettings.DEFAULTS.isFossil());
	}

	@Test
	void toggleWithASwatchResetsBoth() {
		Setting.Toggle fossil = (Setting.Toggle) SettingsList.CATEGORIES.stream().flatMap(c -> c.settings().stream())
				.filter(s -> s.name().equals("Fossil waypoints")).findFirst().orElseThrow();
		Settings changed = Settings.DEFAULTS.withWaypoints(WaypointSettings.DEFAULTS.withColor(0x00FF00));
		assertFalse(fossil.isDefault(changed), "colour alone counts");
		assertEquals(Settings.DEFAULTS, fossil.reset(changed));
		assertEquals("On, #FF55FF", fossil.defaultText());
	}

	@Test
	void corpseIsOwnToggleAndColour() {
		assertTrue(WaypointSettings.DEFAULTS.isCorpse());
		WaypointSettings changed = WaypointSettings.DEFAULTS.withCorpse(false).withCorpseColor(0x123456);
		assertFalse(changed.isCorpse());
		assertEquals(0x123456, changed.corpseRgb());
		assertEquals(WaypointSettings.DEFAULTS.colorRgb(), changed.colorRgb(), "fossil colour stays");
		WaypointSettings old = read("{\"fossil\": true, \"color\": \"#FF55FF\"}");
		assertEquals(WaypointSettings.DEFAULTS, old);
		Setting.Toggle corpse = (Setting.Toggle) SettingsList.CATEGORIES.stream().flatMap(c -> c.settings().stream())
				.filter(s -> s.name().equals("Corpse waypoints")).findFirst().orElseThrow();
		assertEquals(Settings.DEFAULTS, corpse.reset(Settings.DEFAULTS.withWaypoints(changed)));
		assertEquals("On, #55FFFF", corpse.defaultText());
	}

	@Test
	void leapIsOffUntilTurnedOn() {
		assertFalse(WaypointSettings.DEFAULTS.isLeap());
		WaypointSettings old = read("{\"fossil\": true, \"color\": \"#FF55FF\", \"corpse\": true, \"corpseColor\": \"#55FFFF\"}");
		assertFalse(old.isLeap());
		assertTrue(old.isLeapArc());
		assertEquals(0xFFFF55, old.leapRgb());
		assertEquals(0x55FF55, old.withLeapColor(0x55FF55).leapRgb());
		assertFalse(old.withLeapArc(false).isLeapArc());
		WaypointSettings on = WaypointSettings.DEFAULTS.withLeap(true);
		assertTrue(on.isLeap());
		assertEquals(WaypointSettings.DEFAULTS, on.withLeap(false));
		assertTrue(on.withFossil(false).withColor(1).withCorpse(false).withCorpseColor(2).isLeap());
	}

	private static WaypointSettings read(String json) {
		return ConfigFile.GSON.fromJson(json, WaypointSettings.class);
	}
}
