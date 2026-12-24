package dev.skysurveyor.changelog;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.RemoteText;
import dev.skysurveyor.util.Resources;
import dev.skysurveyor.util.SafeWrite;
import dev.skysurveyor.util.Threads;

public final class ChangelogFeed {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final URI SOURCE = URI.create("https://raw.githubusercontent.com/forenick/Surveyor/main/CHANGELOG.md");
	static final String CACHE = "changelog.md";
	private static final String BUILT_IN = "/skysurveyor/changelog.md";
	private static final int MAX_BYTES = 1024 * 1024;
	private static final long AGAIN_MILLIS = 10 * 60_000L;

	interface Source {
		String fetch() throws IOException, InterruptedException;
	}

	private final String version;
	private final Source source;
	private final AtomicBoolean asking = new AtomicBoolean();
	private volatile Changelog current = Changelog.EMPTY;
	private volatile Path cache;
	private volatile long askedAt;

	public ChangelogFeed(String version) {
		this(Objects.requireNonNullElse(version, "dev"), null);
	}

	ChangelogFeed(String version, Source source) {
		this.version = version;
		this.source = source != null ? source : () -> RemoteText.get(SOURCE, version, MAX_BYTES);
	}

	public Changelog current() {
		return current;
	}

	public void start(Path folder) {
		cache = folder.resolve(CACHE);
		ask();
	}

	public void refresh() {
		if (cache != null && System.currentTimeMillis() - askedAt > AGAIN_MILLIS) ask();
	}

	private void ask() {
		if (!asking.compareAndSet(false, true)) return;
		askedAt = System.currentTimeMillis();
		Threads.daemon("Surveyor changelog").newThread(() -> {
			Guard.run("changelog", this::load);
			asking.set(false);
		}).start();
	}

	void load() {
		List<String> lines = Resources.lines(BUILT_IN);
		ChangelogText jar = ChangelogText.parse(lines == null ? List.of() : lines);
		String saved = saved();
		ChangelogText known = usable(saved);
		// saved by an older jar, this one brings a newer list
		if (known != null && known.newest().compareTo(jar.newest()) < 0) known = null;
		if (current == Changelog.EMPTY) current = Changelog.of(known, jar, version, null);
		String fetched;
		try {
			fetched = source.fetch();
		} catch (IOException e) {
			LOGGER.info("Changelog not fetched ({})", e.toString());
			current = Changelog.of(known, jar, version, false);
			return;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return;
		}
		ChangelogText github = usable(fetched);
		if (github != null && !fetched.equals(saved)) save(fetched);
		current = Changelog.of(github != null ? github : known, jar, version, github != null);
	}

	// anything without a version in it is an error page or half a file
	private static ChangelogText usable(String text) {
		if (text == null) return null;
		ChangelogText parsed = ChangelogText.parse(text.lines().toList());
		return parsed.releases().isEmpty() ? null : parsed;
	}

	private String saved() {
		try {
			return cache != null && Files.exists(cache) ? Files.readString(cache, StandardCharsets.UTF_8) : null;
		} catch (IOException e) {
			LOGGER.warn("Ignoring broken {}: {}", cache, e.toString());
			return null;
		}
	}

	private void save(String text) {
		try {
			SafeWrite.write(cache, text);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", cache, e.toString());
		}
	}
}
