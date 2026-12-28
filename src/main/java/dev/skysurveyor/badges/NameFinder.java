package dev.skysurveyor.badges;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.PlayerChat;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.settings.BadgeSettings.Placement;

public final class NameFinder {
	public record Spot(String name, int piece, int at, String carry, boolean lead) {
	}

	private final TextPatterns patterns;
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

	public static NameFinder lore(TextPatterns patterns) {
		return new NameFinder(patterns, "badge.lore");
	}

	public static NameFinder friends(TextPatterns patterns) {
		return new NameFinder(patterns, "badge.friend");
	}

	public static NameFinder anywhere(TextPatterns patterns) {
		return new NameFinder(patterns, "badge.anywhere");
	}

	public static NameFinder island(TextPatterns patterns) {
		return new NameFinder(patterns, "badge.island");
	}

	public static NameFinder member(TextPatterns patterns) {
		return new NameFinder(patterns, "badge.member");
	}

	public boolean matches(List<String> pieces) {
		return patterns.matches(key, plain(pieces).text());
	}

	public Spot find(List<String> pieces) {
		return find(pieces, Placement.AFTER);
	}

	public Spot find(List<String> pieces, Placement placement) {
		Plain plain = plain(pieces);
		Matcher matcher = patterns.match(key, plain.text());
		return matcher == null ? null : spot(plain, pieces, matcher, 0, placement);
	}

	public record Tag(Spot from, Spot to) {
		boolean holds(Spot spot) {
			return compare(from, spot) <= 0 && compare(spot, to) <= 0;
		}

		boolean after(Spot spot) {
			return compare(spot, from) < 0;
		}

		private static int compare(Spot a, Spot b) {
			return a.piece() == b.piece() ? Integer.compare(a.at(), b.at()) : Integer.compare(a.piece(), b.piece());
		}
	}

	// level, rank and name with what Hypixel puts in between, null where no plate goes
	public Tag tag(List<String> pieces) {
		Plain plain = plain(pieces);
		Matcher matcher = patterns.match(key, plain.text());
		if (matcher == null || !matcher.namedGroups().containsKey("plate")) return null;
		String name = matcher.group("name");
		return new Tag(plain.before(pieces, name, matcher.start("plate")), plain.after(pieces, name, matcher.end("plate")));
	}

	public List<Spot> findLines(List<String> pieces, Placement placement, String header) {
		Plain plain = plain(pieces);
		String text = plain.text();
		if (!patterns.matches(header, text)) return List.of();
		List<Spot> spots = new ArrayList<>();
		for (int start = 0; start < text.length();) {
			int end = text.indexOf('\n', start);
			if (end < 0) end = text.length();
			Matcher matcher = patterns.match(key, text.substring(start, end));
			if (matcher != null) spots.add(spot(plain, pieces, matcher, start, placement));
			start = end + 1;
		}
		return spots;
	}

	// every word that can be a name, with the rank in front of it
	public List<Spot> findAll(List<String> pieces, Placement placement, Predicate<String> wanted) {
		Plain plain = plain(pieces);
		String text = plain.text();
		// what a player typed is left alone, a badge there would look like it's theirs
		int typed = PlayerChat.anyone(patterns, text) ? text.indexOf(": ") : -1;
		List<Spot> spots = new ArrayList<>();
		for (Matcher matcher = patterns.match(key, text); matcher != null;) {
			if (typed >= 0 && matcher.start("name") > typed) break;
			if (wanted.test(matcher.group("name"))) spots.add(spot(plain, pieces, matcher, 0, placement));
			if (!matcher.find()) break;
		}
		return spots;
	}

	private static Spot spot(Plain plain, List<String> pieces, Matcher matcher, int offset, Placement placement) {
		String name = matcher.group("name");
		return switch (placement) {
			case FRONT -> plain.before(pieces, name, offset + (matcher.namedGroups().containsKey("front") ? matcher.end("front") : 0));
			case BEFORE_NAME -> plain.before(pieces, name, offset + matcher.start("name"));
			case AFTER -> plain.after(pieces, name, offset + (matcher.namedGroups().containsKey("at") ? matcher.end("at") : matcher.end("name")));
		};
	}

	public static Spot beforeWord(List<String> pieces, String name) {
		if (name == null || name.isEmpty()) return null;
		Plain plain = plain(pieces);
		String text = plain.text();
		for (int at = 0; (at = indexOfIgnoreCase(text, name, at)) >= 0; at++) {
			int end = at + name.length();
			if (at > 0 && wordChar(text.charAt(at - 1))) continue;
			if (end < text.length() && wordChar(text.charAt(end))) continue;
			return plain.before(pieces, text.substring(at, end), at);
		}
		return null;
	}

	private static int indexOfIgnoreCase(String text, String part, int from) {
		for (int i = from; i + part.length() <= text.length(); i++) {
			if (text.regionMatches(true, i, part, 0, part.length())) return i;
		}
		return -1;
	}

	public static boolean wordChar(char c) {
		return c == '_' || c < 128 && Character.isLetterOrDigit(c);
	}

	private record Plain(String text, int[] pieceOf, int[] charOf) {
		Spot after(List<String> pieces, String name, int end) {
			int piece = pieceOf[end - 1];
			int at = charOf[end - 1] + 1;
			return new Spot(name, piece, at, carry(pieces.get(piece).substring(0, at)), false);
		}

		Spot before(List<String> pieces, String name, int start) {
			if (start >= text.length()) return after(pieces, name, start);
			int piece = pieceOf[start];
			String raw = pieces.get(piece);
			int at = charOf[start];
			while (at >= 2 && raw.charAt(at - 2) == '§') at -= 2;
			return new Spot(name, piece, at, carry(raw.substring(0, at)), true);
		}
	}

	private static Plain plain(List<String> pieces) {
		int size = 0;
		for (String text : pieces) size += text.length();
		StringBuilder plain = new StringBuilder(size);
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
		return new Plain(plain.toString(), pieceOf, charOf);
	}

	static int codeLength(String text, int i) {
		return text.charAt(i) == '§' && i + 1 < text.length() ? 2 : 0;
	}

	public static String carry(String text) {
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
