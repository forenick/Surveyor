package dev.skysurveyor.journal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.SafeWrite;

// io thread only
public final class ArchivedFile {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private ArchivedFile() {
	}

	// missing = none, unreadable = moved aside + none, null = couldnt move it, never save over it
	public static Archived read(Path file) {
		if (!Files.isRegularFile(file)) return Archived.NONE;
		try {
			return Archived.fromJson(Files.readString(file, StandardCharsets.UTF_8));
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Could not read {}, no session archived: {}", file, e.toString());
			try {
				Files.move(file, file.resolveSibling(file.getFileName() + "." + System.currentTimeMillis() + ".bad"));
			} catch (IOException moveFailed) {
				LOGGER.warn("Could not move {} aside, not saving archived sessions: {}", file, moveFailed.toString());
				return null;
			}
			return Archived.NONE;
		}
	}

	public static void write(Path file, Archived excluded) {
		try {
			SafeWrite.write(file, excluded.toJson());
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", file, e.toString());
		}
	}
}
