package dev.skysurveyor.report;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.recorder.NameMask;
import dev.skysurveyor.recorder.UuidMask;

public final class Scrub {
	private static final Pattern HOME = Pattern.compile(
			"(?i)(/home/|/Users/|/run/media/|/media/|[A-Z]:(?:\\\\\\\\|\\\\|/)Users(?:\\\\\\\\|\\\\|/))[^/\\\\\"\\r\\n]+");
	private static final Pattern ENTITY_NAME = Pattern.compile("\\['([A-Za-z0-9_]{3,16})'/");
	private static final Pattern OWN_SOUND = Pattern.compile("(?i)\\bfile:(?:[^/\\\\:\"\\p{Cntrl}]|\\\\u[0-9a-f]{4}){1,100}?\\.ogg");
	private static final Gson GSON = ReportParts.GSON;

	private final NameMask names;

	public Scrub(NameMask names) {
		this.names = names;
	}

	public void learn(List<String> lines) {
		lines.forEach(names::learn);
	}

	public void learnPlayers(String text) {
		List<String> found = new ArrayList<>();
		Matcher matcher = ENTITY_NAME.matcher(text);
		while (matcher.find()) found.add(matcher.group(1));
		names.update(null, found);
	}

	public String line(String text) {
		if (text == null) return null;
		return plain(names.apply(text));
	}

	private static String plain(String text) {
		String out = UuidMask.UUID.matcher(text).replaceAll("[uuid]");
		out = HOME.matcher(out).replaceAll("$1<name>");
		return OWN_SOUND.matcher(out).replaceAll("file:(custom)");
	}

	public String json(String json) {
		JsonElement element;
		try {
			element = JsonParser.parseString(json);
		} catch (RuntimeException e) {
			return line(json);
		}
		if (element.isJsonObject()) {
			JsonObject object = element.getAsJsonObject();
			// masks values only, a player called like a json key would break the json
			names.apply(object);
			ownSoundFiles(object);
			return plain(GSON.toJson(object));
		}
		return line(json);
	}

	// numbers instead of [uuid], so two drills stay two
	public String numbered(String json) {
		Map<String, String> ids = new LinkedHashMap<>();
		String out = UuidMask.UUID.matcher(json).replaceAll(m -> ids.computeIfAbsent(m.group().toLowerCase(Locale.ROOT), id -> "item-" + (ids.size() + 1)));
		return json(out);
	}

	private static void ownSoundFiles(JsonObject object) {
		if (!(object.get("sounds") instanceof JsonObject sounds)) return;
		for (String key : List.copyOf(sounds.keySet())) {
			JsonElement value = sounds.get(key);
			if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() && value.getAsString().startsWith("file:")) {
				sounds.addProperty(key, "file:(custom)");
			}
		}
	}

	public String jsonLines(String lines) {
		StringBuilder out = new StringBuilder();
		for (String line : lines.split("\n")) {
			if (line.isBlank()) continue;
			out.append(json(line)).append('\n');
		}
		return out.toString();
	}
}
