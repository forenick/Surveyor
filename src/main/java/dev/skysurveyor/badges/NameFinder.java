package dev.skysurveyor.badges;

import java.util.List;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

// where a players name ends in a chat or tab line. works on the text pieces of a component,
// each piece may still hold § codes (hypixel sends both)
public final class NameFinder {
	// piece = which text piece, at = char in it, carry = § codes to put before the rest
	public record Spot(String name, int piece, int at, String carry) {
	}

	private final TextPatterns patterns;
	// badge.chat or badge.tab
	private final String key;

	public NameFinder(TextPatterns patterns, String key) {
		this.patterns = patterns;
		this.key = key;
	}

	public static NameFinder chat(TextPatterns patterns) {
		return new NameFinder(patterns, "badge.chat");
	}

	public static NameFinder tab(TextPatterns patterns) {
		return new NameFinder(patterns, "badge.tab");
	}

	// null = no player name here
	public Spot find(List<String> pieces) {
		int size = 0;
		for (String text : pieces) size += text.length();
		StringBuilder plain = new StringBuilder(size);
		// plain char -> its piece + char in it. codes end at a piece, like in game
		int[] pieceOf = new int[size];
		int[] charOf = new int[size];
		for (int piece = 0; piece < pieces.size(); piece++) {
			String text = pieces.get(piece);
			for (int i = 0; i < text.length(); i++) {
				int skip = codeLength(text, i);
				if (skip > 0) {
					i += skip - 1;
					continue;
				}
				pieceOf[plain.length()] = piece;
				charOf[plain.length()] = i;
				plain.append(text.charAt(i));
			}
		}
		Matcher matcher = patterns.match(key, plain.toString());
		if (matcher == null) return null;
		int last = matcher.end("name") - 1;
		int piece = pieceOf[last];
		int at = charOf[last] + 1;
		return new Spot(matcher.group("name"), piece, at, carry(pieces.get(piece).substring(0, at)));
	}

	// 0 = no § code here. raw text, so vanillas rule: § eats the next char, no §# hex
	static int codeLength(String text, int i) {
		return text.charAt(i) == '§' && i + 1 < text.length() ? 2 : 0;
	}

	// codes still on at the end of text, a colour resets the formats
	static String carry(String text) {
		StringBuilder carry = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			int length = codeLength(text, i);
			if (length == 0) continue;
			String code = text.substring(i, i + length);
			char c = Character.toLowerCase(code.charAt(1));
			if ("0123456789abcdef".indexOf(c) >= 0) {
				carry.setLength(0);
				carry.append(code);
			} else if (c == 'r') carry.setLength(0);
			else if ("klmno".indexOf(c) >= 0) carry.append(code);
			i += length - 1;
		}
		return carry.toString();
	}
}
