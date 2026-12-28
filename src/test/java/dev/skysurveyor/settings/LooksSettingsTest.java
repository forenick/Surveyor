package dev.skysurveyor.settings;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.settings.LooksSettings.Highlight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LooksSettingsTest {
	@Test
	void defaultsLookLikeBeforeTheSettings() {
		assertEquals(0xCC141414, LooksSettings.DEFAULTS.panelColour());
		assertEquals(0x80000000, LooksSettings.DEFAULTS.boxColour());
		assertEquals(Highlight.YELLOW, LooksSettings.DEFAULTS.highlight());
	}

	@Test
	void backgroundsStayInRange() {
		LooksSettings clear = LooksSettings.DEFAULTS.withPanels(0).withBoxes(0);
		assertEquals(LooksSettings.MIN_PANELS, clear.panels());
		assertEquals(LooksSettings.MIN_BOXES, clear.boxes());
		LooksSettings solid = LooksSettings.DEFAULTS.withPanels(300).withBoxes(300);
		assertEquals(0xFF141414, solid.panelColour());
		assertEquals(0xFF000000, solid.boxColour());
	}

	@Test
	void oldFileKeepsItsLookAndTakesTheNewOnes(@TempDir Path tmp) throws Exception {
		Files.copy(OldSaves.ROOT.resolve("0.30.0-beta.3/config.json"), tmp.resolve("config.json"));
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		LooksSettings old = config.get().looks();
		assertEquals(LooksSettings.Look.OFF, old.look());
		assertEquals(40, old.opacity());
		assertEquals(80, old.panels());
		assertFalse(old.isHideSnowrider());

		LooksSettings changed = old.withPanels(60).withBoxes(20).withHighlight(Highlight.AQUA).withHideSnowrider(true);
		config.save(ConfigSection.LOOKS, old, changed);
		ConfigFile again = new ConfigFile(tmp);
		again.reloadIfChanged();
		assertEquals(changed, again.get().looks());
	}
}
