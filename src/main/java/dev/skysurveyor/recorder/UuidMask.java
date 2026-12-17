package dev.skysurveyor.recorder;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

// uuids -> uuid1, uuid2.. same one all file long: profile id chat, items in custom_data + gear_seen
public final class UuidMask {
	// w/ or w/o dashes, skin hashes are longer
	public static final Pattern UUID = Pattern.compile(
			"(?i)(?:(?<![0-9a-f])|(?<=§[0-9a-f])|(?<=§#[0-9a-f]{6}))(?:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}|[0-9a-f]{32})(?![0-9a-f])");

	private final Map<String, String> masks = new HashMap<>();

	public void reset() {
		masks.clear();
	}

	public String apply(String text) {
		// shortest uuid, most strings skip the regex
		if (text.length() < 32) return text;
		return UUID.matcher(text).replaceAll(m -> masks.computeIfAbsent(m.group().replace("-", "").toLowerCase(Locale.ROOT),
				id -> "uuid" + (masks.size() + 1)));
	}

	// values only, keys stay
	public void apply(JsonObject json) {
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
