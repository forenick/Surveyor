package dev.skysurveyor.detection;

public final class PlayerChat {
	private PlayerChat() {
	}

	public static boolean anyone(TextPatterns patterns, String text) {
		return patterns.matches("chat.private", text) || patterns.matches("chat.sender", text);
	}

	public static boolean tagged(TextPatterns patterns, String text) {
		return patterns.matches("chat.private", text) || patterns.matches("chat.sender_tagged", text);
	}
}
