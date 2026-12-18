package dev.skysurveyor.card;

import java.util.function.ToIntFunction;

public final class CardText {
	private CardText() {
	}

	public static String fit(String text, int room, ToIntFunction<String> width) {
		if (width.applyAsInt(text) <= room) return text;
		String cut = text;
		while (!cut.isEmpty()) {
			cut = cut.substring(0, cut.length() - 1);
			if (cut.endsWith("§")) continue;
			String shown = cut.stripTrailing() + "…";
			if (width.applyAsInt(shown) <= room) return shown;
		}
		return "…";
	}
}
