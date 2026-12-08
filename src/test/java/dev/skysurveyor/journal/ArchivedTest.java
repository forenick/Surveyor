package dev.skysurveyor.journal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// made up session ids
class ArchivedTest {
	@Test
	void withAndWithout() {
		Archived two = Archived.NONE.with(List.of(10L, 20L));
		assertTrue(two.has(10) && two.has(20) && !two.has(30));
		Archived back = two.without(List.of(10L, 20L));
		assertTrue(back.isEmpty());
		assertTrue(Archived.NONE.isEmpty());
	}

	@Test
	void fileRoundTripsAndKeepsUnknownKeys(@TempDir Path dir) throws IOException {
		Path file = dir.resolve(Archived.FILE);
		assertSame(Archived.NONE, ArchivedFile.read(file));
		ArchivedFile.write(file, Archived.NONE.with(List.of(1L, 2L)));
		assertEquals(Set.of(1L, 2L), ArchivedFile.read(file).sessions());

		Files.writeString(file, "{\"sessions\":[5,\"x\",null,{\"a\":1}],\"note\":{\"by\":\"later\"},\"version\":2}");
		Archived newer = ArchivedFile.read(file);
		assertEquals(Set.of(5L), newer.sessions());
		ArchivedFile.write(file, newer.with(List.of(7L)));
		JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		assertEquals("later", saved.getAsJsonObject("note").get("by").getAsString());
		assertEquals(2, saved.get("version").getAsInt());
		assertEquals(2, saved.getAsJsonArray("sessions").size());
	}

	@Test
	void brokenFileIsMovedAsideNeverSavedOver(@TempDir Path dir) throws IOException {
		Path file = dir.resolve(Archived.FILE);
		Files.writeString(file, "[1, 2");
		assertSame(Archived.NONE, ArchivedFile.read(file));
		assertFalse(Files.exists(file));
		try (var listed = Files.list(dir)) {
			assertTrue(listed.anyMatch(p -> p.getFileName().toString().endsWith(".bad")));
		}
	}
}
