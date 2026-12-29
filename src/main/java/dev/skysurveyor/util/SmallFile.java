package dev.skysurveyor.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SmallFile {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private SmallFile() {
	}

	// null = broken and could not be moved aside, then the caller must not save over it
	public static <T> T read(Path file, Function<String, T> parse, T none, String what) {
		if (!Files.isRegularFile(file)) return none;
		try {
			return parse.apply(Files.readString(file, StandardCharsets.UTF_8));
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Could not read {}, starting w/o {}: {}", file, what, e.toString());
			try {
				Files.move(file, file.resolveSibling(file.getFileName() + "." + System.currentTimeMillis() + ".bad"));
			} catch (IOException moveFailed) {
				LOGGER.warn("Could not move {} aside, not saving {}: {}", file, what, moveFailed.toString());
				return null;
			}
			return none;
		}
	}

	public static <T> T read(Path file, Function<String, T> parse, Function<T, String> write, T none, String what) {
		String[] raw = new String[1];
		T read = read(file, text -> {
			T parsed = parse.apply(text);
			raw[0] = text;
			return parsed;
		}, none, what);
		if (read == null || raw[0] == null || raw[0].isBlank()) return read;
		String again = write.apply(read);
		if (again.equals(raw[0].strip())) return read;
		Path backup = file.resolveSibling(file.getFileName() + "." + System.currentTimeMillis() + ".old");
		try {
			Files.copy(file, backup);
		} catch (IOException e) {
			LOGGER.warn("Could not read all of {} or copy it, not saving {}: {}", file, what, e.toString());
			return null;
		}
		LOGGER.warn("Could not read all of {}, the original is kept as {}", file, backup);
		// saved right away, or every start makes another copy
		write(file, again);
		return read;
	}

	// false = not saved
	public static boolean write(Path file, String text) {
		try {
			SafeWrite.write(file, text);
			return true;
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", file, e.toString());
			return false;
		}
	}
}
