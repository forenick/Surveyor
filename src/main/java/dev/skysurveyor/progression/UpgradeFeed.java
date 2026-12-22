package dev.skysurveyor.progression;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.RemoteText;
import dev.skysurveyor.util.SafeWrite;

// the jar's copy is the floor: the cache or the file on main only counts when its built stamp is newer
public final class UpgradeFeed {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final URI SOURCE = URI.create("https://raw.githubusercontent.com/forenick/Surveyor/main/data/upgrades-" + Upgrades.FORMAT + ".json");
	static final String CACHE = "upgrades.json";
	static final int MAX_CHARS = 1024 * 1024;
	static final long EVERY_MILLIS = 24 * 3_600_000L;

	interface Source {
		String fetch() throws IOException, InterruptedException;
	}

	private UpgradeFeed() {
	}

	public static void start(Path folder, String version, Runnable changed) {
		Thread thread = new Thread(() -> {
			try {
				if (load(folder.resolve(CACHE), () -> RemoteText.get(SOURCE, version, MAX_CHARS), System.currentTimeMillis())) changed.run();
			} catch (RuntimeException e) {
				LOGGER.warn("Upgrade data not loaded: {}", e.toString());
			}
		}, "Surveyor upgrades");
		thread.setDaemon(true);
		thread.start();
	}

	static boolean load(Path cache, Source source, long now) {
		boolean newer = false;
		String cached = null;
		long checked = 0;
		try {
			if (Files.exists(cache)) {
				checked = Files.getLastModifiedTime(cache).toMillis();
				cached = Files.readString(cache, StandardCharsets.UTF_8);
				newer = Upgrades.use(Upgrades.parseLoose(cached));
			}
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Ignoring broken {}: {}", cache, e.toString());
			cached = null;
		}
		if (cached != null && now >= checked && now - checked < EVERY_MILLIS) return newer;
		String fetched;
		boolean used;
		try {
			fetched = source.fetch();
			if (fetched.length() > MAX_CHARS) throw new IOException("too big");
			used = Upgrades.use(Upgrades.parseLoose(fetched));
			if (used) newer = true;
		} catch (IOException | RuntimeException e) {
			LOGGER.info("Upgrade data not fetched ({}), using {}", e.toString(), newer ? "the cache" : "the built-in one");
			return newer;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return newer;
		}
		try {
			// an older answer never replaces the cache, but its age starts over: main was asked just now
			if (used || cached == null) SafeWrite.write(cache, fetched);
			else Files.setLastModifiedTime(cache, FileTime.fromMillis(now));
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", cache, e.toString());
		}
		return newer;
	}

}
