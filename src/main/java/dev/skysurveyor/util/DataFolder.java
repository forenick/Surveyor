package dev.skysurveyor.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DataFolder {
	public static final String NAME = "skysurveyor";
	// newest first, the first one found is moved and a leftover older one stays
	static final List<String> OLD_NAMES = List.of("shaftjournal", "shafttools");
	public static final String LOGS = "logs";
	static final String OLD_LOGS = "recordings";
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private DataFolder() {
	}

	public static void moveOld(Path gameDir) {
		try {
			String moved = migrate(gameDir);
			if (moved != null) LOGGER.info("Moved the old {} folder to {}", moved, in(gameDir));
		} catch (IOException e) {
			LOGGER.error("Could not move the old data folder, still using {}", in(gameDir), e);
		}
		Path folder = in(gameDir);
		try {
			if (migrateLogs(folder)) LOGGER.info("Moved recordings to {}", logs(folder));
		} catch (IOException e) {
			LOGGER.error("Could not move the recordings folder, still using {}", logs(folder), e);
		}
	}

	// the old folder while the move has not worked, so logs never end up in two places
	public static Path logs(Path dataFolder) {
		Path logs = dataFolder.resolve(LOGS);
		Path old = dataFolder.resolve(OLD_LOGS);
		return !Files.exists(logs) && Files.isDirectory(old) ? old : logs;
	}

	public static boolean migrateLogs(Path dataFolder) throws IOException {
		Path logs = dataFolder.resolve(LOGS);
		Path old = dataFolder.resolve(OLD_LOGS);
		if (!Files.isDirectory(old)) return false;
		if (!Files.exists(logs)) {
			Files.move(old, logs);
			return true;
		}
		if (!Files.isDirectory(logs)) return false;
		boolean moved = false;
		try (Stream<Path> files = Files.list(old)) {
			for (Path file : files.toList()) {
				Path to = logs.resolve(file.getFileName());
				if (Files.exists(to)) continue;
				Files.move(file, to);
				moved = true;
			}
		}
		try (Stream<Path> left = Files.list(old)) {
			if (left.findAny().isEmpty()) Files.delete(old);
		}
		return moved;
	}

	public static Path in(Path gameDir) {
		Path current = gameDir.resolve(NAME);
		if (Files.exists(current)) return current;
		Path old = old(gameDir);
		return old == null ? current : old;
	}

	public static String migrate(Path gameDir) throws IOException {
		Path current = gameDir.resolve(NAME);
		Path old = old(gameDir);
		if (old == null || Files.exists(current)) return null;
		Files.move(old, current);
		return old.getFileName().toString();
	}

	private static Path old(Path gameDir) {
		for (String name : OLD_NAMES) {
			Path old = gameDir.resolve(name);
			if (Files.isDirectory(old)) return old;
		}
		return null;
	}

	public static Path newest(Path folder, BiPredicate<Path, Long> keep) throws IOException {
		if (!Files.isDirectory(folder)) return null;
		Path newest = null;
		long newestAt = Long.MIN_VALUE;
		try (Stream<Path> files = Files.list(folder)) {
			for (Path file : (Iterable<Path>) files::iterator) {
				long at = modified(file);
				if (Files.isRegularFile(file) && keep.test(file, at) && at > newestAt) {
					newest = file;
					newestAt = at;
				}
			}
		}
		return newest;
	}

	public static long modified(Path file) {
		try {
			return Files.getLastModifiedTime(file).toMillis();
		} catch (IOException e) {
			return 0;
		}
	}
}
