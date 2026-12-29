package dev.skysurveyor.performance;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

// who is in your party, from what chat and the tab list say about it
// someone too many costs nothing, someone too few wouldn't be drawn, so only a clear text takes one out
final class Party {
	private final TextPatterns patterns;
	private final Set<String> members = new HashSet<>();

	Party(TextPatterns patterns) {
		this.patterns = patterns;
	}

	void onChat(String legacy) {
		for (String line : TextPatterns.clean(legacy).split("\n")) line(line.strip());
	}

	private void line(String line) {
		if (patterns.match("party.over", line) != null) {
			members.clear();
			return;
		}
		Matcher left = patterns.match("party.left", line);
		if (left != null) members.remove(key(left.group("name")));
		Matcher in = patterns.match("party.member", line);
		if (in != null) members.add(key(in.group("name")));
		Matcher list = patterns.match("party.list", line);
		if (list == null) return;
		for (String part : list.group("names").split("[●,]")) {
			String name = part.replaceAll("\\[[^\\]]*\\]", "").strip();
			if (!name.isEmpty()) members.add(key(name));
		}
	}

	void onTab(List<String> lines) {
		for (String line : lines) {
			if (patterns.match("party.none", TextPatterns.clean(line)) != null) members.clear();
		}
	}

	boolean has(String name) {
		return members.contains(key(name));
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}
}
