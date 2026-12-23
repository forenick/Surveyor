package dev.skysurveyor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public final class OldSaves {
	public static final Path ROOT = Path.of("src/test/resources/old-saves");
	public static final Path SAMPLE_JOURNAL = Path.of("src/test/resources/samples/journal-2026-11-11.jsonl");

	private OldSaves() {
	}

	public static List<Path> withFile(String name) {
		try (Stream<Path> dirs = Files.list(ROOT)) {
			List<Path> found = dirs.filter(dir -> Files.isRegularFile(dir.resolve(name))).sorted(BY_VERSION).toList();
			assertTrue(!found.isEmpty(), "no old " + name + " in " + ROOT);
			return found;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public static Path newest(String name) {
		List<Path> all = withFile(name);
		return all.get(all.size() - 1);
	}

	public static String read(Path file) {
		try {
			return Files.readString(file, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public static <T> List<T> lines(Path file, Class<T> type, Predicate<T> complete) {
		JsonLinesFile<T> lines = new JsonLinesFile<>(file, type, complete, Runnable::run);
		List<T> entries = lines.load().join();
		assertFalse(lines.failed(), "can't read all of " + file);
		return entries;
	}

	public static List<JournalEntry> journal(Path dir) {
		return new JournalFile(dir.resolve("journal.jsonl"), Runnable::run).load().join();
	}

	public static List<MiningEntry> mining(Path dir) {
		return lines(dir.resolve("mining.jsonl"), MiningEntry.class, e -> e.items() != null);
	}

	public static List<BreakEntry> breaks(Path dir) {
		return lines(dir.resolve("breaks.jsonl"), BreakEntry.class, e -> e.to() > e.from());
	}

	public static List<JournalEntry> sampleJournal() {
		return new JournalFile(SAMPLE_JOURNAL, Runnable::run).load().join();
	}

	public static void assertExpected(Path dir, String name, String actual) {
		Path file = dir.resolve(name);
		try {
			if (!Files.exists(file)) {
				Files.writeString(dir.resolve(name + ".new"), actual, StandardCharsets.UTF_8);
				fail("no " + file + " yet, wrote " + name + ".new: check it, then rename it");
			}
			String expected = Files.readString(file, StandardCharsets.UTF_8);
			if (!expected.equals(actual)) Files.writeString(dir.resolve(name + ".new"), actual, StandardCharsets.UTF_8);
			else Files.deleteIfExists(dir.resolve(name + ".new"));
			assertEquals(expected, actual, "old data shows different numbers now: " + file);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public static void assertKept(JsonElement old, JsonElement now, String where, Map<String, Set<String>> convertedKeys) {
		if (old.isJsonObject()) {
			assertTrue(now != null && now.isJsonObject(), where + " is gone or not an object anymore");
			JsonObject nowObject = now.getAsJsonObject();
			Set<String> converted = convertedKeys.getOrDefault(where.replaceAll("\\[\\d+]", "[]"), Set.of());
			for (Map.Entry<String, JsonElement> e : old.getAsJsonObject().entrySet()) {
				if (converted.contains(e.getKey()) || e.getValue().isJsonNull()) continue;
				assertKept(e.getValue(), nowObject.get(e.getKey()), where + "." + e.getKey(), convertedKeys);
			}
		} else if (old.isJsonArray()) {
			assertTrue(now != null && now.isJsonArray(), where + " is gone or not a list anymore");
			JsonArray oldArray = old.getAsJsonArray();
			JsonArray nowArray = now.getAsJsonArray();
			assertEquals(oldArray.size(), nowArray.size(), where + " lost or gained items");
			for (int i = 0; i < oldArray.size(); i++) assertKept(oldArray.get(i), nowArray.get(i), where + "[" + i + "]", convertedKeys);
		} else {
			assertEquals(old, now, where + " changed");
		}
	}

	static final Comparator<Path> BY_VERSION = Comparator.comparing(dir -> dir.getFileName().toString(), OldSaves::compareVersions);

	static int compareVersions(String a, String b) {
		String[] x = a.split("-", 2);
		String[] y = b.split("-", 2);
		int c = compareCore(x[0].split("\\."), y[0].split("\\."));
		if (c != 0) return c;
		if (x.length != y.length) return x.length == 1 ? 1 : -1;
		return x.length == 1 ? 0 : comparePre(x[1].split("\\."), y[1].split("\\."));
	}

	private static int compareCore(String[] x, String[] y) {
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int c = Integer.compare(part(x, i), part(y, i));
			if (c != 0) return c;
		}
		return 0;
	}

	private static int comparePre(String[] x, String[] y) {
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			if (i >= x.length) return -1;
			if (i >= y.length) return 1;
			boolean xNumber = x[i].matches("\\d+");
			boolean yNumber = y[i].matches("\\d+");
			int c = xNumber && yNumber ? Integer.compare(Integer.parseInt(x[i]), Integer.parseInt(y[i]))
					: xNumber != yNumber ? (xNumber ? -1 : 1) : x[i].compareTo(y[i]);
			if (c != 0) return c;
		}
		return 0;
	}

	private static int part(String[] parts, int i) {
		if (i >= parts.length) return -1;
		try {
			return Integer.parseInt(parts[i]);
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}
