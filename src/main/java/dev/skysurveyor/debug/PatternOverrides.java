package dev.skysurveyor.debug;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import dev.skysurveyor.detection.TextPatterns;

// skysurveyor/patterns.txt on top of the built-in one. io thread
public final class PatternOverrides {
	public static final String FILE = "patterns.txt";

	private PatternOverrides() {
	}

	// chat line to show, null = no file + none before
	public static String load(Path folder) {
		Path file = folder.resolve(FILE);
		boolean had = !TextPatterns.overrides().isEmpty();
		if (!Files.isRegularFile(file)) {
			if (!had) return null;
			TextPatterns.useOverrides(List.of());
			return "§7[Surveyor] No skysurveyor/" + FILE + " anymore, using the built-in patterns.";
		}
		try {
			List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
			int count = TextPatterns.useOverrides(lines);
			return "§e[Surveyor] Using " + count + " pattern override" + (count == 1 ? "" : "s") + " from skysurveyor/" + FILE + ".";
		} catch (IOException | RuntimeException e) {
			// bad regex or line: nothing changed
			return "§c[Surveyor] Could not use skysurveyor/" + FILE + ", " + (had ? "kept the last overrides" : "using the built-in patterns")
					+ ": " + e.getMessage();
		}
	}
}
