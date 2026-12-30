package dev.skysurveyor.detection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.skysurveyor.util.Resources;

public final class TextPatterns {
	private static final String RESOURCE = "/skysurveyor/patterns.txt";
	private static final Pattern LINE = Pattern.compile("^(\\S+)\\s+(.+)$");

	private static TextPatterns defaults;
	private static List<String> builtIn;
	private static List<String> overrides = List.of();

	// swapped as a whole, every parser holds this same object
	private volatile Map<String, List<Pattern>> patterns;

	private TextPatterns(Map<String, List<Pattern>> patterns) {
		this.patterns = patterns;
	}

	public static synchronized TextPatterns defaults() {
		if (defaults == null) defaults = new TextPatterns(read(builtIn()));
		return defaults;
	}

	private static synchronized List<String> builtIn() {
		if (builtIn == null) {
			List<String> lines = Resources.lines(RESOURCE);
			if (lines == null) throw new IllegalStateException("Missing " + RESOURCE);
			builtIn = List.copyOf(lines);
		}
		return builtIn;
	}

	private static Map<String, List<Pattern>> read(List<String> lines) {
		Map<String, List<Pattern>> patterns = new HashMap<>();
		for (String line : lines) {
			String trimmed = line.strip();
			if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
			Matcher matcher = LINE.matcher(trimmed);
			if (!matcher.matches()) throw new IllegalArgumentException("Bad pattern line: " + line);
			patterns.computeIfAbsent(matcher.group(1), key -> new ArrayList<>()).add(Pattern.compile(matcher.group(2)));
		}
		return patterns;
	}

	private static Map<String, List<Pattern>> merged(List<String> extra) {
		Map<String, List<Pattern>> merged = read(extra);
		Map<String, List<Pattern>> builtIn = read(builtIn());
		// parsers read the built-in groups by name, an override without one would throw on every match
		merged.forEach((key, list) -> {
			List<Pattern> own = builtIn.get(key);
			if (own == null) return;
			for (Pattern pattern : list) {
				for (String group : own.getFirst().namedGroups().keySet()) {
					if (!pattern.namedGroups().containsKey(group)) {
						throw new IllegalArgumentException(key + " needs the group (?<" + group + ">...)");
					}
				}
			}
		});
		builtIn.forEach((key, list) -> merged.computeIfAbsent(key, k -> new ArrayList<>()).addAll(list));
		return merged;
	}

	public static synchronized int useOverrides(List<String> lines) {
		Map<String, List<Pattern>> merged = merged(lines);
		defaults().patterns = merged;
		overrides = List.copyOf(lines.stream().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList());
		return overrides.size();
	}

	public static synchronized List<String> overrides() {
		return overrides;
	}

	public void replaceOverrides(List<String> lines) {
		if (this == defaults) throw new IllegalStateException("replay only");
		patterns = merged(lines);
	}

	public static TextPatterns builtInWith(List<String> lines) {
		return new TextPatterns(merged(lines));
	}

	public Matcher match(String key, String text) {
		List<Pattern> candidates = patterns.get(key);
		if (candidates == null) throw new IllegalArgumentException("No pattern named " + key);
		for (Pattern pattern : candidates) {
			Matcher matcher = pattern.matcher(text);
			if (matcher.find()) return matcher;
		}
		return null;
	}

	public boolean matches(String key, String text) {
		return match(key, text) != null;
	}

	public boolean matchesAny(String text, Predicate<String> keys) {
		for (Map.Entry<String, List<Pattern>> entry : patterns.entrySet()) {
			if (!keys.test(entry.getKey())) continue;
			for (Pattern pattern : entry.getValue()) {
				if (pattern.matcher(text).find()) return true;
			}
		}
		return false;
	}

	// by hand: about ten parsers strip the whole tab list twice a second, a regex took half of that time
	public static String strip(String legacy) {
		int code = legacy.indexOf('§');
		if (code < 0) return legacy;
		StringBuilder out = new StringBuilder(legacy.length());
		int from = 0;
		while (code >= 0) {
			int end = codeEnd(legacy, code + 1);
			if (end > code + 1) {
				out.append(legacy, from, code);
				from = end;
			}
			code = legacy.indexOf('§', end);
		}
		return out.append(legacy, from, legacy.length()).toString();
	}

	// where the code that starts at i stops, i itself when there is none. A line break is never part of a code
	private static int codeEnd(String text, int i) {
		if (i >= text.length()) return i;
		if (text.charAt(i) == '#' && hexColor(text, i + 1)) return i + 7;
		int c = text.codePointAt(i);
		boolean lineBreak = c == '\n' || c == '\r' || c == 0x85 || c == 0x2028 || c == 0x2029;
		return lineBreak ? i : i + Character.charCount(c);
	}

	private static boolean hexColor(String text, int from) {
		if (from + 6 > text.length()) return false;
		for (int i = from; i < from + 6; i++) {
			if (!HexFormat.isHexDigit(text.charAt(i))) return false;
		}
		return true;
	}

	public static String clean(String legacy) {
		return strip(legacy).stripTrailing();
	}

	public static long number(String text) {
		return Long.parseLong(text.replace(",", ""));
	}
}
