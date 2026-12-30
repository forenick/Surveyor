package dev.skysurveyor.performance;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

// who is in your party, from what chat and the tab list say about it
// someone too many costs nothing, someone too few wouldn't be drawn, so it's unknown until a text settles it
final class Party {
	private final TextPatterns patterns;
	private final Set<String> members = new HashSet<>();
	private boolean known;
	// the tab list can still say No party for a while after you got one, only chat says when it ended
	private boolean joined;
	private boolean listing;

	Party(TextPatterns patterns) {
		this.patterns = patterns;
	}

	void onChat(String legacy) {
		for (String line : TextPatterns.clean(legacy).split("\n")) line(line.strip());
	}

	private void line(String line) {
		if (patterns.match("party.over", line) != null) {
			members.clear();
			known = true;
			joined = false;
			listing = false;
			return;
		}
		// /p list comes as a message per rank, so it only counts once it's all there
		if (patterns.match("party.list_start", line) != null) {
			listing = true;
			known = false;
		}
		if (listing && patterns.match("party.list_end", line) != null) {
			listing = false;
			known = true;
		}
		// the others in a party you join aren't named
		if (patterns.match("party.unsure", line) != null) {
			known = false;
			joined = true;
		}
		Matcher left = patterns.match("party.left", line);
		if (left != null) members.remove(key(left.group("name")));
		Matcher in = patterns.match("party.member", line);
		if (in != null) add(in.group("name"));
		Matcher list = patterns.match("party.list", line);
		if (list == null) return;
		known = !listing;
		for (String part : list.group("names").split("[●,]")) {
			String name = part.replaceAll("\\[[^\\]]*\\]", "").strip();
			if (!name.isEmpty()) add(name);
		}
	}

	private void add(String name) {
		members.add(key(name));
		joined = true;
	}

	void onTab(List<String> lines) {
		for (String line : lines) {
			String text = TextPatterns.clean(line);
			if (patterns.match("party.none", text) != null) known |= !joined;
			// a party nobody was named in
			else if (patterns.match("party.tab", text) != null && members.isEmpty()) known = false;
		}
	}

	// parties go on while you're offline, so what happened there wasn't seen
	void onOffline() {
		listing = false;
		known = false;
		joined = false;
	}

	boolean isKnown() {
		return known;
	}

	boolean has(String name) {
		return members.contains(key(name));
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}
}
