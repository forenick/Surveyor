package dev.skysurveyor.settings;

import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.settings.PortalSettings.HideAfter;
import dev.skysurveyor.settings.PortalSettings.LineStyle;
import dev.skysurveyor.settings.PortalSettings.Preset;
import dev.skysurveyor.settings.PortalSettings.Whose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortalSettingsTest {
	@Test
	void defaultsAreClearAndOn() {
		assertTrue(PortalSettings.DEFAULTS.isShow());
		assertEquals(Preset.CLEAR, PortalSettings.DEFAULTS.preset());
		assertEquals(PortalSettings.TEXT, PortalSettings.DEFAULTS.labelText());
		assertEquals(Whose.YOURS, PortalSettings.DEFAULTS.whose());
		assertEquals(HideAfter.ENTERING, PortalSettings.DEFAULTS.hideAfter());
	}

	@Test
	void anyChangeIsOwnAndAPresetSetsTheLookOnly() {
		PortalSettings own = PortalSettings.DEFAULTS.edit(e -> e.lineWidth = 3);
		assertNull(own.preset());
		PortalSettings typed = own.edit(e -> {
			e.labelText = "{owner}";
			e.whose = Whose.ANY;
			e.show = false;
		});
		PortalSettings loud = Preset.LOUD.look(typed);
		assertEquals(Preset.LOUD, loud.preset());
		assertEquals(LineStyle.DASHED, loud.lineStyle());
		assertTrue(loud.beam());
		assertEquals("{owner}", loud.labelText(), "text stays");
		assertEquals(Whose.ANY, loud.whose());
		assertFalse(loud.isShow(), "switch stays");
		// back to the same values = the preset again
		assertEquals(Preset.CLEAR, own.edit(e -> e.lineWidth = 2).preset());
	}

	@Test
	void subtleHasNoFill() {
		PortalSettings subtle = Preset.SUBTLE.look(PortalSettings.DEFAULTS);
		assertEquals(0, subtle.fillArgb() >>> 24);
		assertEquals(LineStyle.DOTTED, subtle.lineStyle());
	}

	@Test
	void repairedClampsAndFillsIn() {
		PortalSettings broken = new PortalSettings(null, false, "red", 9, null, null, null, "#55ffff", "#3355ffff", 0, null, null, 500,
				null, null, null, null, null, null);
		PortalSettings fixed = broken.repaired();
		assertTrue(fixed.isShow());
		assertFalse(fixed.line());
		assertEquals(PortalSettings.DEFAULTS.lineColor(), fixed.lineColor());
		assertEquals(PortalSettings.MAX_WIDTH, fixed.lineWidth());
		assertEquals(PortalSettings.MIN_WIDTH, fixed.boxWidth());
		assertEquals(PortalSettings.MAX_BEAM, fixed.beamHeight());
		assertEquals("#55FFFF", fixed.boxColor(), "hand edits match their preset");
		assertEquals(PortalSettings.TEXT, fixed.labelText());
	}

	@Test
	void savedOnlyWhatChangedAndComesBack(@TempDir Path tmp) throws Exception {
		Path file = tmp.resolve("config.json");
		Files.writeString(file, "{\"journal\": {\"byDay\": true}}");
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		assertEquals(PortalSettings.DEFAULTS, config.get().portal(), "old file = defaults");
		PortalSettings changed = Preset.LOUD.look(PortalSettings.DEFAULTS).edit(e -> e.hideAfter = HideAfter.S30);
		config.save(ConfigSection.PORTAL, PortalSettings.DEFAULTS, changed);
		JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		JsonObject portal = json.getAsJsonObject("portal");
		assertEquals("30s", portal.get("hideAfter").getAsString());
		assertEquals("dashed", portal.get("lineStyle").getAsString());
		assertFalse(portal.has("labelText"), "only changes get written");
		assertFalse(portal.has("show"));
		assertTrue(json.getAsJsonObject("journal").get("byDay").getAsBoolean());
		ConfigFile reloaded = new ConfigFile(tmp);
		reloaded.reloadIfChanged();
		assertEquals(changed, reloaded.get().portal());
	}

	@Test
	void resetAllPutsTheLookBack() {
		Settings changed = Settings.DEFAULTS.withPortal(Preset.LOUD.look(PortalSettings.DEFAULTS));
		assertFalse(SettingsList.allDefault(changed));
		assertEquals(PortalSettings.DEFAULTS, SettingsList.resetAll(changed).portal());
	}
}
