package dev.skysurveyor.debug;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.debug.EventLog.Kind;
import dev.skysurveyor.debug.EventLog.Line;
import dev.skysurveyor.journal.JsonLinesFile;

public final class EventFile {
	public static final String FILE = "events.jsonl";
	public static final String OLD = "events.old.jsonl";
	static final int MAX_LINES = 2000;

	private final Path folder;
	private int written = -1;

	public EventFile(Path folder) {
		this.folder = folder;
	}

	public List<Line> load(int max) {
		List<Line> lines = new ArrayList<>();
		read(folder.resolve(OLD), lines);
		int before = lines.size();
		read(folder.resolve(FILE), lines);
		written = lines.size() - before;
		return lines.size() <= max ? lines : List.copyOf(lines.subList(lines.size() - max, lines.size()));
	}

	public void append(Line line) {
		try {
			Path file = folder.resolve(FILE);
			String start = "";
			if (written < 0) {
				Files.createDirectories(folder);
				written = count(file);
				if (JsonLinesFile.endsMidLine(file)) start = "\n";
			}
			if (written >= MAX_LINES) {
				Files.move(file, folder.resolve(OLD), StandardCopyOption.REPLACE_EXISTING);
				written = 0;
			}
			JsonObject json = new JsonObject();
			json.addProperty("at", line.at());
			json.addProperty("kind", line.kind().key());
			json.addProperty("text", line.text());
			Files.writeString(file, start + json + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			written++;
		} catch (IOException | RuntimeException e) {
			// not through Guard, its listener writes to this file and would land here again
			written = -1;
		}
	}

	private static int count(Path file) throws IOException {
		if (!Files.isRegularFile(file)) return 0;
		try (var lines = Files.lines(file, StandardCharsets.UTF_8)) {
			return (int) lines.filter(l -> !l.isBlank()).count();
		}
	}

	private static void read(Path file, List<Line> into) {
		if (!Files.isRegularFile(file)) return;
		try {
			for (String text : Files.readAllLines(file, StandardCharsets.UTF_8)) {
				Line line = parse(text);
				if (line != null) into.add(line);
			}
		} catch (IOException | RuntimeException e) {
		}
	}

	static Line parse(String text) {
		if (text.isBlank()) return null;
		try {
			JsonObject json = JsonParser.parseString(text).getAsJsonObject();
			Kind kind = Kind.of(json.get("kind").getAsString());
			return kind == null ? null : new Line(json.get("at").getAsLong(), kind, json.get("text").getAsString());
		} catch (RuntimeException e) {
			return null;
		}
	}
}
