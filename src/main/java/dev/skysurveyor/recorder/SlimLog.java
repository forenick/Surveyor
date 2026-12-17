package dev.skysurveyor.recorder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.skysurveyor.detection.TextPatterns;

// what the Game log keeps of a Developer log line (trust-design s1). game text only if one of our patterns reads it
public final class SlimLog {
	// the mod made these. a new line type goes here too or only the Developer log has it
	private static final Set<String> OURS = Set.of("start", "stop", "settings", "patterns", "world_change", "mark", "error", "live", "live_entry",
			"ability_widget", "gear_seen", "enter_click", "entry_failed");
	// player chat, badges + the name mask: names, not game text
	private static final List<String> NAMES = List.of("chat.private", "badge.", "recorder.");
	// menu, item + stand names, not in this log. they fit any line w/ "V", "30s" or "[Lvl 1]" in it
	private static final Set<String> TOO_LOOSE = Set.of("effect.screen_name", "gear.pet_name", "deployable.stand");
	// display choice, tab lines w/ a countdown keep coming
	private static final int MAX_SEEN = 4_000;

	private final TextPatterns patterns;
	// most tab lines stay the same for minutes
	private final Map<String, Boolean> seen = new HashMap<>();
	private final Map<String, List<String>> last = new HashMap<>();

	public SlimLog(TextPatterns patterns) {
		this.patterns = patterns;
	}

	// new file or other patterns
	public void reset() {
		seen.clear();
		last.clear();
	}

	// changes the line it gets. null = not in the game log
	public JsonObject keep(JsonObject line) {
		String type = line.get("type").getAsString();
		if (OURS.contains(type)) {
			// same as the recorders own snapshots
			if (type.equals("world_change")) last.clear();
			if (type.equals("patterns")) seen.clear();
			return line;
		}
		return switch (type) {
			case "chat", "actionbar", "title", "subtitle" -> reads(line.get("legacy").getAsString()) ? line : null;
			case "block_hit", "block_break" -> {
				for (String axis : List.of("x", "y", "z")) line.remove(axis);
				yield line;
			}
			case "scoreboard", "tablist" -> {
				List<String> lines = new ArrayList<>();
				line.getAsJsonArray("lines").forEach(l -> lines.add(l.getAsString()));
				List<String> kept = kept(lines);
				if (kept.equals(last.getOrDefault(type, List.of()))) yield null;
				last.put(type, kept);
				JsonArray array = new JsonArray();
				kept.forEach(array::add);
				line.add("lines", array);
				yield line;
			}
			case "tab_header_footer" -> {
				String header = keptText(line, "header");
				String footer = keptText(line, "footer");
				List<String> both = List.of(header, footer);
				if (both.equals(last.getOrDefault(type, List.of("", "")))) yield null;
				last.put(type, both);
				line.addProperty("header", header);
				line.addProperty("footer", footer);
				yield line;
			}
			default -> null;
		};
	}

	private String keptText(JsonObject line, String key) {
		return String.join("\n", kept(Arrays.asList(line.get(key).getAsString().split("\n"))));
	}

	private List<String> kept(List<String> lines) {
		if (seen.size() > MAX_SEEN) seen.clear();
		return lines.stream().filter(l -> seen.computeIfAbsent(l, this::reads)).toList();
	}

	// legacy. some readers strip the leading spaces 1st, some need them
	boolean reads(String legacy) {
		String text = TextPatterns.clean(legacy);
		if (text.isBlank() || patterns.matches("chat.private", text)) return false;
		return patterns.matchesAny(text, SlimLog::counts) || text.startsWith(" ") && patterns.matchesAny(text.strip(), SlimLog::counts);
	}

	private static boolean counts(String key) {
		return !TOO_LOOSE.contains(key) && NAMES.stream().noneMatch(key::startsWith);
	}
}
