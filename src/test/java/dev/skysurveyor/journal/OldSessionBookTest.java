package dev.skysurveyor.journal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OldSessionBookTest {
	@TestFactory
	Stream<DynamicTest> everyOldFileLoadsWithNothingLost() {
		return OldSaves.withFile(SessionBook.FILE).stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			String old = OldSaves.read(dir.resolve(SessionBook.FILE));
			OldSaves.assertKept(JsonParser.parseString(old), JsonParser.parseString(SessionBook.fromJson(old).toJson()), "sessions.json", Map.of());
		}));
	}

	@Test
	void newestFileIsWrittenBackUnchanged() {
		String old = OldSaves.read(OldSaves.newest(SessionBook.FILE).resolve(SessionBook.FILE));
		assertEquals(old, SessionBook.fromJson(old).toJson());
	}

	@Test
	void firstFileShowsWhatWasSaved() {
		SessionBook book = SessionBook.fromJson(OldSaves.read(OldSaves.ROOT.resolve("0.30.0-alpha.134").resolve(SessionBook.FILE)));
		assertEquals("Jade & Amber <3", book.name(1797580800000L));
		assertEquals("Flask on, new drill\nlost 10 min to a restart", book.note(1797580800000L));
		assertEquals(1797588000000L, book.endedAt(1797580800000L));
		assertFalse(book.ended(1797667200000L));
		assertTrue(book.ended(1797753600000L));
		assertEquals("Jade week", book.group(1797667200000L).name());
		assertEquals("Before the pickaxe upgrade", book.group(1797667200000L).note());
		assertEquals("a", book.group(1797580800000L).color());
		assertEquals(List.of(1797753600000L), book.group(1797753600000L).sessions());
		assertEquals("6", book.group(1797753600000L).color());
	}

	@TestFactory
	Stream<DynamicTest> foldersWithoutTheFileStartEmpty() {
		return OldSaves.withFile("journal.jsonl").stream().filter(dir -> !Files.exists(dir.resolve(SessionBook.FILE)))
				.map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
					List<String> before = names(dir);
					assertSame(SessionBook.NONE, SmallFile.read(dir.resolve(SessionBook.FILE), SessionBook::fromJson, SessionBook.NONE, "session names"));
					assertEquals(before, names(dir));
					List<JournalEntry> entries = new JournalFile(dir.resolve("journal.jsonl"), Runnable::run).read();
					JournalRun run = new Feed(TextPatterns.defaults()).run();
					run.loadedShafts(entries);
					run.loadedSessionBook(SessionBook.NONE);
					JournalEntry last = entries.getLast();
					assertEquals(last.sessionId(), run.activeSession(last.endedAt() + 60_000).id(), "newest session still resumes");
				}));
	}

	private static List<String> names(Path dir) throws IOException {
		try (Stream<Path> files = Files.list(dir)) {
			return files.map(file -> file.getFileName().toString()).sorted().toList();
		}
	}
}
