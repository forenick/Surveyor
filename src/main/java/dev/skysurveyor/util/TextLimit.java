package dev.skysurveyor.util;

public final class TextLimit {
	private TextLimit() {
	}

	public static String cut(String text, int max) {
		if (max <= 0) return "";
		if (text.length() <= max) return text;
		return text.substring(0, Character.isHighSurrogate(text.charAt(max - 1)) ? max - 1 : max);
	}
}
