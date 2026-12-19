package dev.skysurveyor.card;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class CardFiles {
	private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm.ss", Locale.ROOT);
	private static final int TRIES = 1000;

	private CardFiles() {
	}

	public static Path reserve(Path folder, ZonedDateTime time) throws IOException {
		Files.createDirectories(folder);
		String base = NAME.format(time);
		for (int n = 1; n <= TRIES; n++) {
			try {
				return Files.createFile(folder.resolve(base + (n == 1 ? "" : "_" + n) + ".png"));
			} catch (FileAlreadyExistsException e) {
				continue;
			}
		}
		throw new IOException("no free card name in " + folder);
	}
}
