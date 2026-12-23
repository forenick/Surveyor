package dev.skysurveyor.detection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.util.Resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PatternExamplesTest {
	private record Line(String key, String text) {}

	private static List<Line> read(String resource, String separator) {
		List<Line> lines = new ArrayList<>();
		for (String line : Resources.lines(resource)) {
			if (line.isBlank() || line.startsWith("#")) continue;
			String[] parts = line.split(separator, 2);
			assertEquals(2, parts.length, line);
			lines.add(new Line(parts[0], parts[1]));
		}
		assertFalse(lines.isEmpty());
		return lines;
	}

	@Test
	void everyPatternReadsAnExample() {
		Map<String, List<String>> examples = new HashMap<>();
		for (Line example : read("/pattern-examples.txt", "\\|")) {
			examples.computeIfAbsent(example.key(), k -> new ArrayList<>()).add(example.text().replace("\\n", "\n"));
		}
		List<String> without = new ArrayList<>();
		for (Line line : read("/skysurveyor/patterns.txt", "\\s+")) {
			Pattern pattern = Pattern.compile(line.text().strip());
			if (examples.getOrDefault(line.key(), List.of()).stream().noneMatch(text -> pattern.matcher(text).find())) without.add(line.key() + " " + line.text());
		}
		assertEquals("", String.join("\n", without), "add a line from the game to pattern-examples.txt");
	}

	@Test
	void everyExampleIsRead() {
		List<String> unread = new ArrayList<>();
		for (Line example : read("/pattern-examples.txt", "\\|")) {
			if (!TextPatterns.defaults().matches(example.key(), example.text().replace("\\n", "\n"))) unread.add(example.key() + "|" + example.text());
		}
		assertEquals("", String.join("\n", unread));
	}
}
