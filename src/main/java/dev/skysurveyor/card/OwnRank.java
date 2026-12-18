package dev.skysurveyor.card;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class OwnRank {
	private static final Pattern RANK = Pattern.compile("§[0-9a-f]\\[[A-Z]{2,8}(?:§[0-9a-f]\\+{1,2})?(?:§[0-9a-f])?\\] ");

	private OwnRank() {
	}

	public static String find(String legacy, String name) {
		if (legacy == null || name == null || name.isEmpty()) return null;
		String found = null;
		Matcher matcher = RANK.matcher(legacy);
		while (matcher.find()) {
			int end = matcher.end();
			if (!legacy.startsWith(name, end)) continue;
			int after = end + name.length();
			if (after < legacy.length() && word(legacy.charAt(after))) continue;
			found = legacy.substring(matcher.start(), end - 1);
		}
		return found;
	}

	public static char color(String rank) {
		return rank != null && rank.length() > 1 && rank.charAt(0) == '§' ? rank.charAt(1) : '7';
	}

	private static boolean word(char c) {
		return c == '_' || c < 128 && Character.isLetterOrDigit(c);
	}
}
