package dev.skysurveyor.changelog;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

public record Release(Version version, LocalDate date, List<Line> lines) {
	private static final String PAGE = "https://github.com/forenick/Surveyor/releases/tag/v";

	public enum Kind {
		HEADING, AREA, ITEM
	}

	public record Line(Kind kind, String text) {
	}

	// an alpha is only a test jar, GitHub has no page for it
	public URI page() {
		return version.stage() == Version.Stage.ALPHA ? null : URI.create(PAGE + version);
	}
}
