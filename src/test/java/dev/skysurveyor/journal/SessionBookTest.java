package dev.skysurveyor.journal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.journal.SessionBook.Group;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionBookTest {
	@Test
	void nameNoteAndEnd() {
		SessionBook book = SessionBook.NONE.withName(10, "Jade run").withNote(10, "two lines\nof text").withEnded(20, 500);
		assertEquals("Jade run", book.name(10));
		assertEquals("two lines\nof text", book.note(10));
		assertFalse(book.ended(10));
		assertTrue(book.ended(20));
		assertEquals(500L, book.endedAt(20));
		assertNull(book.name(20));
		assertNull(book.name(30));
		assertNull(book.endedAt(30));
		assertTrue(SessionBook.NONE.isEmpty());
		assertFalse(book.isEmpty());
	}

	@Test
	void clearedSessionLeavesTheFile() {
		SessionBook book = SessionBook.NONE.withName(10, "Jade run").withNote(10, "note");
		assertEquals("{\"sessions\":{},\"groups\":[]}", book.withName(10, " ").withNote(10, null).toJson());
		assertEquals("{\"sessions\":{\"10\":{\"note\":\"note\"}},\"groups\":[]}", book.withName(10, "").toJson());
	}

	@Test
	void limits() {
		String name = SessionBook.NONE.withName(1, "x".repeat(40)).name(1);
		assertEquals(SessionBook.MAX_NAME, name.length());
		String note = SessionBook.NONE.withNote(1, "y".repeat(600)).note(1);
		assertEquals(SessionBook.MAX_NOTE, note.length());
		assertEquals("💎".repeat(16), SessionBook.NONE.withName(1, "💎".repeat(40)).name(1), "what the name box holds");
		assertEquals("x".repeat(31), SessionBook.NONE.withName(1, "x".repeat(31) + "💎").name(1), "no half character");
		assertEquals("y".repeat(500), SessionBook.fromJson("{\"sessions\":{\"1\":{\"note\":\"" + "y".repeat(600) + "\"}}}").note(1));
	}

	@Test
	void halfACharacterNeverReachesTheFile(@TempDir Path dir) throws IOException {
		String cutByTheEditor = ("y".repeat(499) + "💎").substring(0, 500);
		SessionBook book = SessionBook.NONE.withNote(1, cutByTheEditor).withName(1, "a\uDC00b\uD83D").withGroup(List.of(1L), "\uD83Dgroup", "a");
		assertEquals("y".repeat(499), book.note(1));
		assertEquals("ab", book.name(1));
		assertEquals("group", book.group(1).name());
		Path file = dir.resolve(SessionBook.FILE);
		SmallFile.write(file, book.withEnded(2, 500).toJson());
		assertTrue(SmallFile.read(file, SessionBook::fromJson, SessionBook.NONE, "session names").ended(2), "the save went through");
		assertEquals("ok", SessionBook.fromJson("{\"sessions\":{\"1\":{\"name\":\"o\\ud83dk\"}}}").name(1));
	}

	@Test
	void plainText() {
		assertEquals("red name", SessionBook.name("  §cred\tname\n"));
		assertEquals("a\nb", SessionBook.note("a\r\n§lb"));
		assertNull(SessionBook.name("§a§l"));
	}

	@Test
	void groupOfPickedSessions() {
		SessionBook book = SessionBook.NONE.withGroup(List.of(1L, 2L, 2L), "Week 1", "A");
		Group group = book.group(1);
		assertEquals(new Group("Week 1", null, "a", List.of(1L, 2L), new JsonObject()), group);
		assertSame(group, book.group(2));
		assertNull(book.group(3));
		assertSame(book, book.withGroup(List.of(), "Empty", "a"));
		assertEquals("b", SessionBook.NONE.withGroup(List.of(5L), null, "b").group(5).color(), "one session, only a colour");
	}

	@Test
	void sessionIsInOneGroup() {
		SessionBook book = SessionBook.NONE.withGroup(List.of(1L, 2L, 3L), "First", "a").withGroup(List.of(2L, 4L), "Second", "b");
		assertEquals(List.of(1L, 3L), book.group(1).sessions());
		assertEquals("Second", book.group(2).name());
		assertEquals(List.of(2L, 4L), book.group(4).sessions());
		assertEquals(2, book.groups().size());

		SessionBook moved = book.withGroup(List.of(1L, 3L), "Third", "c");
		assertEquals(List.of("Second", "Third"), moved.groups().stream().map(Group::name).toList(), "an emptied group is gone");
	}

	@Test
	void editAndUngroup() {
		SessionBook book = SessionBook.NONE.withGroup(List.of(1L, 2L), "First", "a").withGroup(List.of(3L), "Other", "b");
		SessionBook edited = book.withGroupEdit(2, "Renamed", "why", "e");
		assertEquals(new Group("Renamed", "why", "e", List.of(1L, 2L), new JsonObject()), edited.group(1));
		assertEquals("Other", edited.group(3).name());
		assertSame(book, book.withGroupEdit(9, "Nothing", null, "a"));

		SessionBook ungrouped = edited.withoutGroup(1);
		assertNull(ungrouped.group(1));
		assertNull(ungrouped.group(2));
		assertEquals("Other", ungrouped.group(3).name());
		assertSame(ungrouped, ungrouped.withoutGroup(1));
	}

	@Test
	void oddColourTurnsWhite() {
		assertEquals("f", SessionBook.color("z"));
		assertEquals("f", SessionBook.color(null));
		assertEquals("f", SessionBook.color("ab"));
		assertEquals("c", SessionBook.color("C"));
	}

	@Test
	void fileRoundTrip(@TempDir Path dir) {
		Path file = dir.resolve(SessionBook.FILE);
		assertSame(SessionBook.NONE, read(file));
		assertFalse(Files.exists(file), "reading makes no file");
		SessionBook book = SessionBook.NONE.withName(10, "Jade & Amber <3").withNote(10, "line 1\nline 2").withEnded(10, 99).withEnded(20, 100)
				.withGroup(List.of(10L, 30L), "Week", "6");
		SmallFile.write(file, book.toJson());
		SessionBook back = read(file);
		assertEquals(book.toJson(), back.toJson());
		assertEquals("Jade & Amber <3", back.name(10));
		assertEquals(99L, back.endedAt(10));
		assertEquals(List.of(10L, 30L), back.group(30).sessions(), "a session that isnt in the journal stays");
		assertEquals("{\"sessions\":{\"10\":{\"name\":\"Jade & Amber <3\",\"note\":\"line 1\\nline 2\",\"ended\":99},\"20\":{\"ended\":100}},"
				+ "\"groups\":[{\"name\":\"Week\",\"color\":\"6\",\"sessions\":[10,30]}]}", book.toJson());
	}

	@Test
	void unknownKeysAreKept() {
		String newer = "{\"sessions\":{\"10\":{\"name\":\"A\",\"pinned\":true}},\"groups\":[{\"name\":\"G\",\"color\":\"a\",\"sessions\":[10],"
				+ "\"icon\":\"star\"}],\"v\":2}";
		SessionBook book = SessionBook.fromJson(newer);
		assertEquals(newer, book.toJson());
		String edited = book.withName(10, "B").withGroupEdit(10, "H", null, "b").withEnded(10, 5).toJson();
		JsonObject json = JsonParser.parseString(edited).getAsJsonObject();
		assertEquals(2, json.get("v").getAsInt());
		assertTrue(json.getAsJsonObject("sessions").getAsJsonObject("10").get("pinned").getAsBoolean());
		assertEquals("star", json.getAsJsonArray("groups").get(0).getAsJsonObject().get("icon").getAsString());
		assertEquals("{\"sessions\":{\"10\":{\"pinned\":true}},\"groups\":[],\"v\":2}", book.withName(10, null).withoutGroup(10).toJson());
	}

	@Test
	void oddItemsAreSkipped() {
		SessionBook book = SessionBook.fromJson("{\"sessions\":{\"abc\":{\"name\":\"no id\"},\"10\":\"text\",\"20\":{\"name\":7,\"ended\":\"soon\"},"
				+ "\"30\":{\"name\":\"ok\"}},\"groups\":[\"text\",{\"name\":\"no sessions\",\"color\":\"a\"},{\"color\":\"zz\",\"sessions\":[30,\"x\",40]},"
				+ "{\"name\":\"twice\",\"color\":\"b\",\"sessions\":[30]}]}");
		assertEquals("{\"sessions\":{\"30\":{\"name\":\"ok\"}},\"groups\":[{\"color\":\"f\",\"sessions\":[30,40]}]}", book.toJson());
		assertSame(SessionBook.NONE, SessionBook.fromJson(""));
		assertTrue(SessionBook.fromJson("{}").isEmpty());
	}

	@Test
	void brokenFileIsMovedAside(@TempDir Path dir) throws IOException {
		for (String broken : List.of("{\"sessions\":", "[1,2]", "{\"sessions\":[1]}", "{\"groups\":{}}")) {
			Path folder = Files.createTempDirectory(dir, "broken");
			Path file = folder.resolve(SessionBook.FILE);
			Files.writeString(file, broken);
			assertSame(SessionBook.NONE, read(file), broken);
			try (var files = Files.list(folder)) {
				List<String> names = files.map(f -> f.getFileName().toString()).toList();
				assertEquals(1, names.size(), broken);
				assertTrue(names.getFirst().startsWith("sessions.json.") && names.getFirst().endsWith(".bad"), names.getFirst());
				assertEquals(broken, Files.readString(folder.resolve(names.getFirst())));
			}
		}
	}

	@Test
	void fileThatIsntReadFullyIsKeptBeforeTheRewrite(@TempDir Path dir) throws IOException {
		Path file = dir.resolve(SessionBook.FILE);
		String odd = "{\"sessions\":{\"1797580800000\":{\"name\":\"Jade & Amber <3\",\"ended\":\"soon\"},\"1797753600000\":{\"ended\":1797760800000}},"
				+ "\"groups\":[{\"name\":\"Jade week\",\"color\":\"a\",\"sessions\":\"1797580800000\"}]}";
		Files.writeString(file, odd);
		SessionBook book = read(file);
		assertEquals("Jade & Amber <3", book.name(1797580800000L));
		assertFalse(book.ended(1797580800000L));
		assertTrue(book.ended(1797753600000L));
		List<String> names = names(dir);
		assertEquals(2, names.size(), names.toString());
		assertTrue(names.getLast().startsWith("sessions.json.") && names.getLast().endsWith(".old"), names.getLast());
		assertEquals(odd, Files.readString(dir.resolve(names.getLast())), "the end and the group are still there");
		assertEquals(book.toJson(), Files.readString(file));

		assertEquals(book.toJson(), read(file).toJson());
		assertEquals(names, names(dir), "one copy, not one per start");
	}

	@Test
	void fileThatReadsFullyGetsNoCopy(@TempDir Path dir) throws IOException {
		Path file = dir.resolve(SessionBook.FILE);
		String whole = SessionBook.NONE.withName(10, "Jade & Amber <3").withEnded(10, 99).withGroup(List.of(10L, 30L), "Week", "6").toJson();
		Files.writeString(file, whole);
		assertEquals(whole, read(file).toJson());
		assertEquals(List.of(SessionBook.FILE), names(dir));
		assertEquals(whole, Files.readString(file));
		Files.writeString(file, whole + "\n");
		assertEquals(whole, read(file).toJson());
		assertEquals(List.of(SessionBook.FILE), names(dir), "a line end isnt a loss");
	}

	private static List<String> names(Path dir) throws IOException {
		try (var files = Files.list(dir)) {
			return files.map(f -> f.getFileName().toString()).sorted().toList();
		}
	}

	private static SessionBook read(Path file) {
		return SmallFile.read(file, SessionBook::fromJson, SessionBook::toJson, SessionBook.NONE, "session names");
	}
}
