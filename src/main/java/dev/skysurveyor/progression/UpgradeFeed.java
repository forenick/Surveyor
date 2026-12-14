package dev.skysurveyor.progression;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.SafeWrite;

// newer upgrade data w/o a mod update (rework design s4). only ever reads a public file, sends nothing about u
// the jars copy is the floor: the cache or mains only gets in when its built stamp is newer
public final class UpgradeFeed {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	// repo data/upgrades-1.json, the jar has the same file built in
	static final URI SOURCE = URI.create("https://raw.githubusercontent.com/forenick/Surveyor/main/data/upgrades-" + Upgrades.FORMAT + ".json");
	static final String CACHE = "upgrades.json";
	// the file is 160k (12-14), display choice
	static final int MAX_CHARS = 1024 * 1024;
	// display choice: the data moves w/ game updates, not by the hour
	static final long EVERY_MILLIS = 24 * 3_600_000L;

	// how the file is got, so the test needs no network
	interface Source {
		String fetch() throws IOException, InterruptedException;
	}

	private UpgradeFeed() {
	}

	// own thread, a slow github never holds up prices or saves. changed runs there too when newer data got in
	public static void start(Path folder, String version, Runnable changed) {
		Thread thread = new Thread(() -> {
			try {
				if (load(folder.resolve(CACHE), () -> fetch(version), System.currentTimeMillis())) changed.run();
			} catch (RuntimeException e) {
				LOGGER.warn("Upgrade data not loaded: {}", e.toString());
			}
		}, "Surveyor upgrades");
		thread.setDaemon(true);
		thread.start();
	}

	// true = newer data is in use now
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
		// a clock set back counts as old
		if (cached != null && now >= checked && now - checked < EVERY_MILLIS) return newer;
		String fetched;
		try {
			fetched = source.fetch();
			if (fetched.length() > MAX_CHARS) throw new IOException("too big");
			// older than the jars (an alpha b4 its release) just isnt used
			if (Upgrades.use(Upgrades.parseLoose(fetched))) newer = true;
		} catch (IOException | RuntimeException e) {
			// not on main until a release, quiet
			LOGGER.info("Upgrade data not fetched ({}), using {}", e.toString(), newer ? "the cache" : "the built-in one");
			return newer;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return newer;
		}
		try {
			// written every time: its age is when main was last asked
			SafeWrite.write(cache, fetched);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", cache, e.toString());
		}
		return newer;
	}

	private static String fetch(String version) throws IOException, InterruptedException {
		try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build()) {
			HttpRequest request = HttpRequest.newBuilder(SOURCE).timeout(Duration.ofSeconds(20)).header("User-Agent", "Surveyor/" + version).GET().build();
			HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
			return response.body();
		}
	}
}
