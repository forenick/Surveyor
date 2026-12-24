package dev.skysurveyor.changelog;

import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record Version(int major, int minor, int patch, Stage stage, int number) implements Comparable<Version> {
	// alphas keep counting past the betas of their version (alpha.187 is newer than beta.5), so they come after them
	public enum Stage {
		BETA, ALPHA, FULL
	}

	// the +26.3 of a jar for another Minecraft version is the same Surveyor
	private static final Pattern FORMAT = Pattern.compile("(\\d{1,5})\\.(\\d{1,5})\\.(\\d{1,5})(?:-(alpha|beta)\\.(\\d{1,5}))?(?:\\+.*)?");
	private static final Comparator<Version> ORDER = Comparator.comparingInt(Version::major).thenComparingInt(Version::minor)
			.thenComparingInt(Version::patch).thenComparing(Version::stage).thenComparingInt(Version::number);

	public static Version parse(String text) {
		Matcher m = FORMAT.matcher(text);
		if (!m.matches()) return null;
		Stage stage = m.group(4) == null ? Stage.FULL : Stage.valueOf(m.group(4).toUpperCase(Locale.ROOT));
		return new Version(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), stage,
				m.group(5) == null ? 0 : Integer.parseInt(m.group(5)));
	}

	public boolean full() {
		return stage == Stage.FULL;
	}

	@Override
	public int compareTo(Version other) {
		return ORDER.compare(this, other);
	}

	@Override
	public String toString() {
		String base = major + "." + minor + "." + patch;
		return full() ? base : base + "-" + stage.name().toLowerCase(Locale.ROOT) + "." + number;
	}
}
