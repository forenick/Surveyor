package dev.skysurveyor.recorder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkKeyTest {
	@Test
	void nameNeverChanges() {
		assertEquals("key.skysurveyor.mark", MarkKey.NAME, "options.txt saves bindings by name");
	}

	@Test
	void boundKeyStaysInControls() {
		assertFalse(MarkKey.bound(List.of("version:4790", "key_key.shaftjournal.journal:key.keyboard.grave.accent",
				"key_key.skysurveyor.mark:key.keyboard.unknown")), "nicks own, unbound");
		assertTrue(MarkKey.bound(List.of("key_key.skysurveyor.mark:key.keyboard.f8")));
		assertTrue(MarkKey.bound(List.of("key_key.skysurveyor.mark:key.mouse.4")));
		assertFalse(MarkKey.bound(List.of("key_key.shaftjournal.journal:key.keyboard.f8")), "another key");
		assertFalse(MarkKey.bound(List.of()), "never saved");
	}

	@Test
	void recordersGetTheKey() {
		assertTrue(MarkKey.records("{\"dev\": {\"autoRecord\": \"mining_areas\", \"debugOverlay\": false}}"));
		assertFalse(MarkKey.records("{\"dev\": {\"autoRecord\": \"off\"}}"));
		assertTrue(MarkKey.records("{\"dev\": {\"debugOverlay\": true}}"), "missing = on");
		assertTrue(MarkKey.records("{\"money\": {}}"));
		assertTrue(MarkKey.records("{\"dev\": 5}"));
		assertTrue(MarkKey.records("[]"));
		assertThrows(RuntimeException.class, () -> MarkKey.records("{\"dev\": {\"autoRecord\": "));
	}

	@Test
	void newInstallHasTheMarkKey(@TempDir Path game) throws Exception {
		Path data = game.resolve("skysurveyor");
		assertTrue(MarkKey.inControls(game, data), "no files yet");
		Files.writeString(game.resolve("options.txt"), "version:4790\nkey_key.skysurveyor.mark:key.keyboard.unknown\n");
		Files.createDirectories(data);
		Files.writeString(data.resolve("config.json"), "{\"dev\": {\"autoRecord\": \"off\"}}");
		assertFalse(MarkKey.inControls(game, data));
	}

	@Test
	void anyOneOfTheTwoShowsIt(@TempDir Path game) throws Exception {
		Path data = Files.createDirectories(game.resolve("skysurveyor"));
		Files.writeString(data.resolve("config.json"), "{\"dev\": {\"autoRecord\": \"mining_areas\"}}");
		assertTrue(MarkKey.inControls(game, data), "records, no options.txt");
		Files.writeString(data.resolve("config.json"), "{\"dev\": {\"autoRecord\": \"off\"}}");
		Files.writeString(game.resolve("options.txt"), "key_key.skysurveyor.mark:key.keyboard.m\n");
		assertTrue(MarkKey.inControls(game, data), "bound, doesnt record: the binding must not get lost");
	}

	@Test
	void brokenConfigShowsIt(@TempDir Path game) throws Exception {
		Path data = Files.createDirectories(game.resolve("skysurveyor"));
		Files.writeString(data.resolve("config.json"), "{\"dev\": {\"autoRecord\": ");
		assertTrue(MarkKey.inControls(game, data));
	}
}
