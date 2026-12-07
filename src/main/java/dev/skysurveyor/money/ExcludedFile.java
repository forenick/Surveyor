package dev.skysurveyor.money;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.SafeWrite;

// io thread only
public final class ExcludedFile {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private ExcludedFile() {
	}

	// missing = none, unreadable = moved aside + none, null = couldnt move it, never save over it
	public static Excluded read(Path file) {
		if (!Files.isRegularFile(file)) return Excluded.NONE;
		try {
			return Excluded.fromJson(Files.readString(file, StandardCharsets.UTF_8));
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Could not read {}, all shafts count in the money: {}", file, e.toString());
			try {
				Files.move(file, file.resolveSibling(file.getFileName() + "." + System.currentTimeMillis() + ".bad"));
			} catch (IOException moveFailed) {
				LOGGER.warn("Could not move {} aside, not saving excluded shafts: {}", file, moveFailed.toString());
				return null;
			}
			return Excluded.NONE;
		}
	}

	public static void write(Path file, Excluded excluded) {
		try {
			SafeWrite.write(file, excluded.toJson());
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", file, e.toString());
		}
	}
}
