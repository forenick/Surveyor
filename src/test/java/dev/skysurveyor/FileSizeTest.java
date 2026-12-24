package dev.skysurveyor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FileSizeTest {
	private static final Path SOURCES = Path.of("src/main/java/dev/skysurveyor");
	private static final int LIMIT = 800;
	private static final Map<String, Integer> OVER_THE_LIMIT = Map.of(
			"calc/Learner.java", 1064,
			"calc/MathSheet.java", 1189,
			"hud/EditHudScreen.java", 1987,
			"progression/Gear.java", 815,
			"progression/ProgressionList.java", 1299,
			"screen/JournalScreen.java", 3032,
			"screen/ProgressionPanel.java", 1562,
			"screen/SettingsScreen.java", 1631);

	@Test
	void noFileGrowsPastItsMaximum() throws IOException {
		List<Path> files;
		try (Stream<Path> found = Files.walk(SOURCES)) {
			files = found.filter(p -> p.toString().endsWith(".java")).sorted().toList();
		}
		assertFalse(files.isEmpty());
		List<String> tooBig = new ArrayList<>();
		for (Path file : files) {
			String name = SOURCES.relativize(file).toString().replace('\\', '/');
			long lines = Files.readAllLines(file).stream().filter(line -> !line.strip().startsWith("//")).count();
			int max = OVER_THE_LIMIT.getOrDefault(name, LIMIT);
			if (lines > max) tooBig.add(name + " has " + lines + " lines, maximum " + max);
		}
		assertEquals("", String.join("\n", tooBig));
	}
}
