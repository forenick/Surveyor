package dev.skysurveyor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WiringRulesTest {
	private static final Path SOURCES = Path.of("src/main/java/dev/skysurveyor");
	private static final Pattern ROOT_CLASS = Pattern.compile("\\bdev\\.skysurveyor\\.[A-Z]");
	private static final Pattern OWN_FIELD = Pattern.compile("\\bSurveyor\\.[A-Za-z_]");

	@Test
	void onlyScreensAndMixinsReachForSurveyor() throws IOException {
		Set<String> found = new TreeSet<>();
		try (Stream<Path> files = Files.walk(SOURCES)) {
			for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
				Path inside = SOURCES.relativize(file);
				if (mayReach(inside) || Files.readAllLines(file).stream().noneMatch(line -> ROOT_CLASS.matcher(line).find())) continue;
				found.add(inside.toString().replace('\\', '/'));
			}
		}
		assertEquals(Set.of("debug/LiveDebug.java"), found);
	}

	private static boolean mayReach(Path inside) {
		if (inside.getNameCount() == 1) return true;
		String folder = inside.getName(0).toString();
		String file = inside.getFileName().toString();
		return List.of("screen", "mixin").contains(folder)
				|| folder.equals("hud") && (file.endsWith("Screen.java") || file.endsWith("Overlay.java"));
	}

	@Test
	void surveyorNeverNamesItselfForAField() throws IOException {
		List<String> found = Files.readAllLines(SOURCES.resolve("Surveyor.java")).stream().filter(line -> OWN_FIELD.matcher(line).find()).toList();
		assertEquals(List.of(), found);
	}
}
