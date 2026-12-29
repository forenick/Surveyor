package dev.skysurveyor.changelog;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.skysurveyor.changelog.Release.Kind;
import dev.skysurveyor.changelog.Release.Line;
import dev.skysurveyor.util.TextLimit;

record ChangelogText(List<Release> releases, List<Line> unreleased) {
	// older versions were never on GitHub
	private static final Version FIRST = new Version(0, 21, 1, Version.Stage.FULL, 0);
	private static final Pattern TITLE = Pattern.compile("## (\\S+)(?: \\((\\d{4}-\\d{2}-\\d{2})\\))?");
	private static final Pattern LINK = Pattern.compile("\\[([^\\]]*)]\\([^)]*\\)");
	private static final int MAX_LINE = 400;

	Version newest() {
		return releases.stream().map(Release::version).max(Version::compareTo).orElse(FIRST);
	}

	static ChangelogText parse(List<String> lines) {
		List<Release> releases = new ArrayList<>();
		List<Line> unreleased = new ArrayList<>();
		List<Line> into = null;
		for (String raw : lines) {
			String line = raw.strip();
			if (line.startsWith("## ")) {
				Matcher title = TITLE.matcher(line);
				Version version = title.matches() ? Version.parse(title.group(1)) : null;
				if (version != null && version.compareTo(FIRST) >= 0) {
					into = new ArrayList<>();
					releases.add(new Release(version, date(title.group(2)), into));
				} else {
					into = line.equals("## Unreleased") ? unreleased : null;
				}
			} else if (into != null) {
				add(into, line);
			}
		}
		return new ChangelogText(releases, unreleased);
	}

	private static void add(List<Line> into, String line) {
		if (line.startsWith("#### ")) into.add(new Line(Kind.AREA, clean(line.substring(5))));
		else if (line.startsWith("### ")) into.add(new Line(Kind.HEADING, clean(line.substring(4))));
		else if (line.startsWith("- ")) into.add(new Line(Kind.ITEM, clean(line.substring(2))));
	}

	private static String clean(String text) {
		String plain = LINK.matcher(text).replaceAll("$1").replaceAll("[`§\\p{Cntrl}]|\\*\\*", "");
		return TextLimit.cut(plain.strip(), MAX_LINE);
	}

	private static LocalDate date(String text) {
		try {
			return text == null ? null : LocalDate.parse(text);
		} catch (DateTimeException e) {
			return null;
		}
	}
}
