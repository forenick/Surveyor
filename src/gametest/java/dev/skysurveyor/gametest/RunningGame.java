package dev.skysurveyor.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

// build.gradle reads this file: no compiling under a running game
public final class RunningGame implements PreLaunchEntrypoint {
	@Override
	public void onPreLaunch() {
		String file = System.getProperty("skysurveyor.gametest.pid");
		if (file == null) return;
		try {
			Path path = Path.of(file);
			// the time says since when a changed source is too new, and that's from before the start
			FileTime started = Files.getLastModifiedTime(path);
			Files.writeString(path, Long.toString(ProcessHandle.current().pid()));
			Files.setLastModifiedTime(path, started);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
