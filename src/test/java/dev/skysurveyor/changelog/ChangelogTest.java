package dev.skysurveyor.changelog;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.changelog.Release.Kind;
import dev.skysurveyor.changelog.Release.Line;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChangelogTest {
	private static final String GITHUB = """
			# Changelog

			[SemVer](https://semver.org). Betas are `X.Y.Z-beta.N` (GitHub pre-releases).

			## Unreleased

			## 0.31.0-beta.1 (2027-01-05)

			### Features

			#### Journal
			- New screen.

			## 0.30.0 (2027-01-01)

			### Fixes
			- Fixed `{cold}` with **§csome** ([#1](https://github.com/forenick/Surveyor/issues/1), reported by @Raaf404).

			## 0.21.1 (2026-11-13)
			- Old one.

			## 0.21.0 (2026-11-13)
			- Never on GitHub.
			""";
	private static final String JAR = """
			## Unreleased

			### 0.31.0-alpha.4
			- Being tested.

			## 0.30.0-beta.6 (2026-12-24)
			- A beta.
			""";

	private static ChangelogText text(String text) {
		return ChangelogText.parse(text.lines().toList());
	}

	private static Changelog on(String version) {
		return Changelog.of(text(GITHUB), text(JAR), version, true);
	}

	private static List<String> versions(Changelog log) {
		return log.releases().stream().map(r -> r.version().toString()).toList();
	}

	@Test
	void readsVersionsDatesAndLines() {
		List<Release> releases = text(GITHUB).releases();
		assertEquals(3, releases.size());
		assertEquals(LocalDate.of(2027, 1, 5), releases.getFirst().date());
		assertEquals(List.of(new Line(Kind.HEADING, "Features"), new Line(Kind.AREA, "Journal"), new Line(Kind.ITEM, "New screen.")),
				releases.getFirst().lines());
		assertEquals("Fixed {cold} with csome (#1, reported by @Raaf404).", releases.get(1).lines().getLast().text());
		assertEquals(URI.create("https://github.com/forenick/Surveyor/releases/tag/v0.31.0-beta.1"), releases.getFirst().page());
	}

	@Test
	void versionsGoInOrder() {
		List<String> order = List.of("0.29.1", "0.30.0-beta.2", "0.30.0-beta.10", "0.30.0-alpha.9", "0.30.0-alpha.187", "0.30.0", "0.30.1", "0.31.0-beta.1");
		for (int i = 1; i < order.size(); i++) {
			assertTrue(Version.parse(order.get(i - 1)).compareTo(Version.parse(order.get(i))) < 0, order.get(i));
		}
		assertEquals(Version.parse("0.30.0-beta.6"), Version.parse("0.30.0-beta.6+26.3"));
		assertNull(Version.parse("0.23.0-metals.1"));
		assertNull(Version.parse("dev"));
	}

	@Test
	void outOfDate() {
		assertEquals("0.30.0", on("0.29.1").newer(false).version().toString());
		assertEquals("0.31.0-beta.1", on("0.29.1").newer(true).version().toString());
		assertNull(on("0.30.0").newer(false));
		assertNull(on("0.31.0-beta.1").newer(true));
		assertEquals("0.31.0-beta.1", on("0.30.0-beta.6+26.3").newer(true).version().toString());
		assertNull(on("0.31.0-alpha.4").newer(true));
		assertNull(on("dev").newer(true));
		assertFalse(on("0.30.0").testVersion());
		assertTrue(on("0.30.0-beta.6").testVersion());
	}

	@Test
	void yourVersionIsAlwaysInTheList() {
		Changelog beta = on("0.30.0-beta.6+26.3");
		assertEquals(List.of("0.31.0-beta.1", "0.30.0", "0.30.0-beta.6", "0.21.1"), versions(beta));
		assertTrue(beta.isYours(beta.releases().get(2)));
		assertEquals("A beta.", beta.releases().get(2).lines().getFirst().text());
		Release alpha = on("0.31.0-alpha.4").releases().getFirst();
		assertEquals("0.31.0-alpha.4", alpha.version().toString());
		assertEquals("Being tested.", alpha.lines().getLast().text());
		assertNull(alpha.page());
		assertEquals(3, on("dev").releases().size());
	}

	@Test
	void theListInTheJar() {
		ChangelogFeed feed = new ChangelogFeed("dev", () -> {
			throw new IOException("offline");
		});
		feed.load();
		Changelog log = feed.current();
		assertFalse(log.reached());
		assertTrue(log.releases().size() > 10);
		assertEquals("0.21.1", versions(log).getLast());
		for (Release release : log.releases()) assertFalse(release.lines().isEmpty(), release.version().toString());
	}

	@Test
	void keepsTheLastListForWhenGitHubIsDown(@TempDir Path folder) throws Exception {
		Path cache = folder.resolve(ChangelogFeed.CACHE);
		load(folder, GITHUB);
		assertEquals(GITHUB, Files.readString(cache));
		Changelog down = load(folder, null);
		assertEquals("0.31.0-beta.1", down.newer(true).version().toString());
		assertFalse(down.reached());
		assertFalse(load(folder, "<html>busy</html>").reached());
		assertEquals(GITHUB, Files.readString(cache), "an error page never replaces it");
	}

	@Test
	void aSavedListFromAnOlderJarDoesNotHideNewerVersions(@TempDir Path folder) throws Exception {
		Files.writeString(folder.resolve(ChangelogFeed.CACHE), "## 0.21.1 (2026-11-13)\n- Old one.\n");
		assertTrue(load(folder, null).releases().size() > 10);
	}

	private static Changelog load(Path folder, String answer) throws InterruptedException {
		ChangelogFeed feed = new ChangelogFeed("0.30.0-beta.6", () -> {
			if (answer == null) throw new IOException("offline");
			return answer;
		});
		feed.start(folder);
		for (int i = 0; i < 500 && feed.current().reached() == null; i++) Thread.sleep(10);
		return feed.current();
	}
}
