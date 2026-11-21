package dev.skysurveyor.recorder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import dev.skysurveyor.util.Resources;

// anonymize recordings: player names -> Player1, Player2.., ur own -> You. same mask all file long
public final class NameMask {
	// valid mc names. hypixels fake tab entries (!A-a) + npcs w/ odd names fall out here
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{3,16}");
	private static final Pattern WORD = Pattern.compile("[A-Za-z0-9_]{3,16}");
	// a name right after a § code still counts, "§bName"
	private static final String BEFORE = "(?:(?<=§[0-9a-fk-orA-FK-OR])|(?<=§#[0-9A-Fa-f]{6})|(?<![A-Za-z0-9_]))";
	private static final String AFTER = "(?![A-Za-z0-9_])";
	private static final List<String> VOCABULARY_FILES = List.of("/skysurveyor/patterns.txt", "/skysurveyor/skyblock_items.txt",
			"/skysurveyor/shaft_types.txt", "/skysurveyor/item_names.txt", "/skysurveyor/dev_watch.txt");

	private final Set<String> vocabulary;
	private final Map<String, String> masks = new HashMap<>();
	private Pattern pattern;
	private int next = 1;

	NameMask(Set<String> vocabulary) {
		this.vocabulary = vocabulary.stream().map(w -> w.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
	}

	// a player named like a game word (Jasper, Umber) keeps the word, else "Jasper Gemstone" would break
	public static NameMask defaults() {
		Set<String> words = new HashSet<>();
		for (String file : VOCABULARY_FILES) {
			List<String> lines = Resources.lines(file);
			if (lines == null) continue;
			for (String line : lines) {
				if (line.strip().startsWith("#")) continue;
				Matcher matcher = WORD.matcher(line);
				while (matcher.find()) words.add(matcher.group());
			}
		}
		return new NameMask(words);
	}

	public void reset() {
		masks.clear();
		pattern = null;
		next = 1;
	}

	// own = null when unknown
	public void update(String own, Collection<String> names) {
		boolean changed = false;
		if (own != null && usable(own) && !masks.containsKey(own)) {
			masks.put(own, "You");
			changed = true;
		}
		for (String name : names) {
			if (name == null || !usable(name) || masks.containsKey(name)) continue;
			masks.put(name, "Player" + next++);
			changed = true;
		}
		if (!changed) return;
		List<String> sorted = new ArrayList<>(masks.keySet());
		// longest 1st, so Ab_cd isnt cut by Ab
		sorted.sort(Comparator.comparingInt(String::length).reversed());
		pattern = Pattern.compile(BEFORE + "(?:" + sorted.stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")" + AFTER);
	}

	private boolean usable(String name) {
		return VALID.matcher(name).matches() && !vocabulary.contains(name.toLowerCase(Locale.ROOT));
	}

	public String apply(String text) {
		if (pattern == null || text == null) return text;
		return pattern.matcher(text).replaceAll(m -> Matcher.quoteReplacement(masks.get(m.group())));
	}

	// every string in it, keys stay
	public void apply(JsonObject json) {
		if (pattern == null) return;
		for (Map.Entry<String, JsonElement> entry : json.entrySet()) entry.setValue(applyTo(entry.getValue()));
	}

	private JsonElement applyTo(JsonElement element) {
		if (element.isJsonObject()) {
			apply(element.getAsJsonObject());
		} else if (element.isJsonArray()) {
			JsonArray array = element.getAsJsonArray();
			for (int i = 0; i < array.size(); i++) array.set(i, applyTo(array.get(i)));
		} else if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
			String text = element.getAsString();
			String masked = apply(text);
			if (!masked.equals(text)) return new JsonPrimitive(masked);
		}
		return element;
	}
}
