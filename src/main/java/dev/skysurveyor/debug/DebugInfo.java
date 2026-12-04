package dev.skysurveyor.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;


// bits the report uses
public final class DebugInfo {
	private DebugInfo() {
	}

	// class only, a message can hold the game text it choked on
	public static String errorClass(String error) {
		int colon = error.indexOf(':');
		return colon < 0 ? error : error.substring(0, colon);
	}

	// event log error "what: java.lang.X: msg at frame" -> class + frame only, older lines had the message
	public static String errorLine(String text) {
		int colon = text.indexOf(": ");
		if (colon < 0) return text;
		String rest = text.substring(colon + 2);
		int at = rest.lastIndexOf(" at ");
		String error = at < 0 ? rest : rest.substring(0, at);
		return text.substring(0, colon) + ": " + errorClass(error) + (at < 0 ? "" : rest.substring(at));
	}

	// "money.gemTier: fine", config.jsons own shape
	public static List<String> changedSettings(JsonObject now, JsonObject defaults) {
		List<String> changed = new ArrayList<>();
		for (Map.Entry<String, JsonElement> section : now.entrySet()) {
			JsonElement old = defaults.get(section.getKey());
			if (section.getValue().isJsonObject() && old != null && old.isJsonObject()) {
				for (Map.Entry<String, JsonElement> value : section.getValue().getAsJsonObject().entrySet()) {
					if (!Objects.equals(old.getAsJsonObject().get(value.getKey()), value.getValue())) {
						changed.add(section.getKey() + "." + value.getKey() + ": " + value.getValue());
					}
				}
			} else if (!Objects.equals(old, section.getValue())) {
				// f.e. pb list, the whole thing
				changed.add(section.getKey() + ": changed");
			}
		}
		return changed;
	}

	// "money.gemTier: "fine" -> "flawless"", for the event log. whole sections just say changed
	public static List<String> changes(JsonObject before, JsonObject after) {
		List<String> changed = new ArrayList<>();
		java.util.Set<String> sections = new java.util.LinkedHashSet<>(before.keySet());
		sections.addAll(after.keySet());
		for (String section : sections) {
			JsonElement old = before.get(section);
			JsonElement now = after.get(section);
			if (Objects.equals(old, now)) continue;
			if (old != null && now != null && old.isJsonObject() && now.isJsonObject()) {
				java.util.Set<String> keys = new java.util.LinkedHashSet<>(old.getAsJsonObject().keySet());
				keys.addAll(now.getAsJsonObject().keySet());
				for (String key : keys) {
					JsonElement a = old.getAsJsonObject().get(key);
					JsonElement b = now.getAsJsonObject().get(key);
					if (!Objects.equals(a, b)) changed.add(section + "." + key + ": " + a + " -> " + b);
				}
			} else {
				changed.add(section + ": changed");
			}
		}
		return changed;
	}

	// "journal.jsonl: 120 KB, 431 lines"
	public static String file(String name, long bytes, long lines) {
		return name + ": " + size(bytes) + (lines < 0 ? "" : ", " + lines + " lines");
	}

	public static String size(long bytes) {
		if (bytes < 1024) return bytes + " B";
		if (bytes < 1024 * 1024) return bytes / 1024 + " KB";
		return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024));
	}
}
