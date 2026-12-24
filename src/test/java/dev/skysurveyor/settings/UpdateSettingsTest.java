package dev.skysurveyor.settings;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.settings.UpdateSettings.Notice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateSettingsTest {
	@Test
	void betasCount() {
		UpdateSettings updates = UpdateSettings.DEFAULTS;
		assertTrue(updates.betas(true));
		assertFalse(updates.betas(false));
		assertFalse(updates.withNotice(Notice.FULL).betas(true));
		assertTrue(updates.withNotice(Notice.BETA).betas(false));
	}

	@Test
	void unknownChoiceInTheFile(@TempDir Path tmp) throws Exception {
		Files.writeString(tmp.resolve("config.json"), "{\n  \"updates\": {\n    \"notice\": \"nightly\"\n  }\n}");
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		assertEquals(UpdateSettings.DEFAULTS, config.get().updates());
	}
}
