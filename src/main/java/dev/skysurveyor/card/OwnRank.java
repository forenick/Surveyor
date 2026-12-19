package dev.skysurveyor.card;

import java.util.regex.Matcher;

import dev.skysurveyor.badges.NameFinder;
import dev.skysurveyor.detection.TextPatterns;

public final class OwnRank {
	private OwnRank() {
	}

	public static String find(String legacy, String name) {
		if (legacy == null || name == null || name.isEmpty() || !legacy.contains(name)) return null;
		Matcher matcher = TextPatterns.defaults().match("badge.own_rank", legacy);
		if (matcher == null) return null;
		String found = null;
		do {
			int end = matcher.end();
			if (!legacy.startsWith(name, end)) continue;
			int after = end + name.length();
			if (after < legacy.length() && NameFinder.wordChar(legacy.charAt(after))) continue;
			found = legacy.substring(matcher.start(), end - 1);
		} while (matcher.find());
		return found;
	}

	public static char color(String rank) {
		return rank != null && rank.length() > 1 && rank.charAt(0) == '§' ? rank.charAt(1) : '7';
	}
}
