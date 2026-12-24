package dev.skysurveyor.changelog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// newest first. yours is null when the jar's version isn't one of ours, reached is null until GitHub was asked
public record Changelog(List<Release> releases, Version yours, Boolean reached) {
	public static final Changelog EMPTY = new Changelog(List.of(), null, null);

	static Changelog of(ChangelogText github, ChangelogText jar, String version, Boolean reached) {
		Version yours = Version.parse(version);
		List<Release> all = new ArrayList<>(github == null ? jar.releases() : github.releases());
		// a full release takes its betas out of the file, and an alpha was never in it
		if (yours != null && all.stream().noneMatch(r -> r.version().equals(yours))) {
			all.add(jar.releases().stream().filter(r -> r.version().equals(yours)).findFirst().orElse(new Release(yours, null, jar.unreleased())));
		}
		all.sort(Comparator.comparing(Release::version).reversed());
		return new Changelog(List.copyOf(all), yours, reached);
	}

	public boolean testVersion() {
		return yours != null && !yours.full();
	}

	public boolean isYours(Release release) {
		return release.version().equals(yours);
	}

	// null = you have the newest one
	public Release newer(boolean betas) {
		if (yours == null) return null;
		return releases.stream().filter(r -> r.version().compareTo(yours) > 0 && (betas || r.version().full())).findFirst().orElse(null);
	}
}
