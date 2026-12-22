package dev.skysurveyor.detection;

public final class PlayerChat {
	private PlayerChat() {
	}

	public static boolean anyone(TextPatterns patterns, String text) {
		return patterns.matches("chat.private", text) || patterns.matches("chat.sender", text);
	}

	// needs a level or rank: a plain "Hint: mine some gems" can be the game's own line
	public static boolean tagged(TextPatterns patterns, String text) {
		return patterns.matches("chat.private", text) || patterns.matches("chat.sender_tagged", text);
	}
}
