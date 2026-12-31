package dev.skysurveyor.recorder;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.Resources;

public final class NameMask {
	private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
	private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_]+");
	private static final Pattern OWN_MASK = Pattern.compile("You|Player\\d+");
	// our own fields, a player called mark would break the replay if these were masked
	private static final Set<String> STRUCTURE = Set.of("type", "auto", "category", "version", "event", "sound", "source", "color", "item",
			"block", "particle");
	private static final List<String> VOCABULARY_FILES = List.of("/skysurveyor/patterns.txt", "/skysurveyor/skyblock_items.txt",
			"/skysurveyor/shaft_types.txt", "/skysurveyor/item_names.txt", "/skysurveyor/dev_watch.txt");

	// a name that is also a game word is only hidden where the line says it is a player, never in Jasper Gemstone
	private record Spot(String key, String group) {
	}

	private static final List<Spot> SPOTS = List.of(new Spot("recorder.ranked", "name"), new Spot("badge.tab", "name"), new Spot("portal.stand", "owner"),
			new Spot("trade.done", "name"), new Spot("trade.menu", "name"));
	private static final List<Spot> CHAT_SPOTS = Stream.concat(SPOTS.stream(),
			Stream.of(new Spot("recorder.unranked", "name"), new Spot("badge.chat", "name"))).toList();

	private final Set<String> vocabulary;
	private final TextPatterns patterns;
	private final Map<String, String> masks = new HashMap<>();
	private final Map<String, String> gameWordMasks = new HashMap<>();
	private final Set<String> rejected = new HashSet<>();
	private int next = 1;

	NameMask(Set<String> vocabulary) {
		this(vocabulary, TextPatterns.defaults());
	}

	NameMask(Set<String> vocabulary, TextPatterns patterns) {
		this.vocabulary = vocabulary.stream().map(w -> w.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
		this.patterns = patterns;
	}

	public static NameMask defaults() {
		Set<String> words = new HashSet<>();
		for (String file : VOCABULARY_FILES) {
			List<String> lines = Resources.lines(file);
			if (lines == null) continue;
			for (String line : lines) {
				if (line.strip().startsWith("#")) continue;
				Matcher matcher = NAME.matcher(line);
				while (matcher.find()) words.add(matcher.group());
			}
		}
		return new NameMask(words);
	}

	public void reset() {
		masks.clear();
		gameWordMasks.clear();
		rejected.clear();
		next = 1;
	}

	public void update(String own, Collection<String> names) {
		if (own != null && !masks.containsKey(own) && usable(own)) masks.put(own, "You");
		if (own != null && gameWord(own)) gameWordMasks.put(own, "You");
		for (String name : names) add(name);
	}

	private void add(String name) {
		if (name == null || masks.containsKey(name) || rejected.contains(name)) return;
		if (usable(name)) masks.put(name, "Player" + next++);
		else rejected.add(name);
	}

	private boolean usable(String name) {
		return NAME.matcher(name).matches() && !vocabulary.contains(name.toLowerCase(Locale.ROOT)) && !OWN_MASK.matcher(name).matches();
	}

	private boolean gameWord(String name) {
		return NAME.matcher(name).matches() && vocabulary.contains(name.toLowerCase(Locale.ROOT)) && !OWN_MASK.matcher(name).matches();
	}

	public String apply(String text) {
		return apply(text, SPOTS);
	}

	private String apply(String text, List<Spot> spots) {
		if (text == null) return null;
		if (text.indexOf('\n') < 0) return applyLine(text, spots);
		return Arrays.stream(text.split("\n", -1)).map(line -> applyLine(line, spots)).collect(Collectors.joining("\n"));
	}

	// colour codes move the letters, so a spot is kept as how often the word came before it
	private Map<String, Set<Integer>> gameWordNames(String line, List<Spot> spots) {
		Map<String, Set<Integer>> found = new HashMap<>();
		String plain = TextPatterns.strip(line);
		for (Spot spot : spots) {
			Matcher matcher = patterns.match(spot.key(), plain);
			if (matcher == null) continue;
			do {
				String name = matcher.group(spot.group());
				if (gameWord(name)) found.computeIfAbsent(name, n -> new HashSet<>()).add(timesBefore(plain, name, matcher.start(spot.group())));
			} while (matcher.find());
		}
		return found;
	}

	private static int timesBefore(String plain, String name, int end) {
		int times = 0;
		Matcher token = TOKEN.matcher(plain);
		while (token.find() && token.start() < end) if (token.group().equals(name)) times++;
		return times;
	}

	private String applyLine(String text, List<Spot> spots) {
		Map<String, Set<Integer>> gameWords = gameWordNames(text, spots);
		if (masks.isEmpty() && gameWords.isEmpty()) return text;
		Map<String, Integer> times = new HashMap<>();
		Matcher matcher = TOKEN.matcher(text);
		StringBuilder out = null;
		int last = 0;
		while (matcher.find()) {
			int start = matcher.start();
			String mask = masks.get(matcher.group());
			int code = codeLength(text, start);
			if (mask == null && code < matcher.end() - start) {
				String word = text.substring(start + code, matcher.end());
				mask = masks.get(word);
				if (mask == null && gameWords.containsKey(word) && gameWords.get(word).contains(times.merge(word, 1, Integer::sum) - 1)) {
					mask = gameWordMasks.computeIfAbsent(word, w -> "Player" + next++);
				}
				if (mask != null) start += code;
			}
			if (mask == null) continue;
			if (out == null) out = new StringBuilder(text.length());
			out.append(text, last, start).append(mask);
			last = matcher.end();
		}
		return out == null ? text : out.append(text, last, text.length()).toString();
	}

	private static int codeLength(String text, int i) {
		if (i >= 1 && text.charAt(i - 1) == '§' && "0123456789abcdefklmnorABCDEFKLMNOR".indexOf(text.charAt(i)) >= 0) return 1;
		if (i >= 2 && text.charAt(i - 1) == '#' && text.charAt(i - 2) == '§' && text.length() >= i + 6
				&& text.substring(i, i + 6).matches("[0-9A-Fa-f]{6}")) {
			return 6;
		}
		return 0;
	}

	public void apply(JsonObject json) {
		learn(json);
		// only in chat: a menu says "To Auctions: ..." too
		boolean chat = json.get("type") instanceof JsonPrimitive type && type.getAsString().equals("chat");
		if (chat && json.get("text") instanceof JsonPrimitive text) learn("recorder.unranked", text.getAsString());
		mask(json, chat ? CHAT_SPOTS : SPOTS);
	}

	public void learn(String text) {
		if (text != null) learn(new JsonPrimitive(text));
	}

	private void learn(JsonElement element) {
		if (element.isJsonObject()) {
			for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) learn(entry.getValue());
		} else if (element.isJsonArray()) {
			for (JsonElement child : element.getAsJsonArray()) learn(child);
		} else if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
			String text = element.getAsString();
			if (text.indexOf(']') >= 0) learn("recorder.ranked", text);
		}
	}

	private void learn(String key, String text) {
		for (String line : TextPatterns.strip(text).split("\n")) {
			Matcher matcher = patterns.match(key, line);
			if (matcher == null) continue;
			do {
				add(matcher.group("name"));
			} while (matcher.find());
		}
	}

	private void mask(JsonObject json, List<Spot> spots) {
		for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
			if (STRUCTURE.contains(entry.getKey()) && entry.getValue().isJsonPrimitive()) continue;
			entry.setValue(applyTo(entry.getValue(), spots));
		}
	}

	private JsonElement applyTo(JsonElement element, List<Spot> spots) {
		if (element.isJsonObject()) {
			mask(element.getAsJsonObject(), spots);
		} else if (element.isJsonArray()) {
			JsonArray array = element.getAsJsonArray();
			for (int i = 0; i < array.size(); i++) array.set(i, applyTo(array.get(i), spots));
		} else if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
			String text = element.getAsString();
			String masked = apply(text, spots);
			if (!masked.equals(text)) return new JsonPrimitive(masked);
		}
		return element;
	}
}
