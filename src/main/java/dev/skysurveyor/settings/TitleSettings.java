package dev.skysurveyor.settings;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EntryTitle;

public record TitleSettings(Map<String, String> texts) {
	public static final TitleSettings DEFAULTS = new TitleSettings(Map.of());
	public static final int MAX_LENGTH = 80;

	// sorted keeps file order
	public TitleSettings repaired() {
		Map<String, String> clean = new TreeMap<>();
		if (texts != null) texts.forEach((k, v) -> {
			if (k != null && v != null) clean.put(k, v);
		});
		return new TitleSettings(Collections.unmodifiableMap(clean));
	}

	public String title(AlertText text) {
		return texts.getOrDefault(text.id() + ".title", text.defaultTitle());
	}

	public String line(AlertText text) {
		return texts.getOrDefault(text.id() + ".line", text.defaultLine());
	}

	public boolean isDefault(AlertText text) {
		return !texts.containsKey(text.id() + ".title") && !texts.containsKey(text.id() + ".line");
	}

	public EntryTitle.Text text(AlertText text, String name) {
		return text.text(title(text), line(text), name);
	}

	public TitleSettings with(AlertText text, boolean line, String value) {
		Map<String, String> next = new TreeMap<>(texts);
		String key = text.id() + (line ? ".line" : ".title");
		String fallback = line ? text.defaultLine() : text.defaultTitle();
		String cut = value.length() > MAX_LENGTH ? value.substring(0, MAX_LENGTH) : value;
		if (cut.equals(fallback) || !line && cut.isBlank()) next.remove(key);
		else next.put(key, cut);
		return new TitleSettings(Collections.unmodifiableMap(next));
	}

	public TitleSettings reset(AlertText text) {
		Map<String, String> next = new TreeMap<>(texts);
		next.remove(text.id() + ".title");
		next.remove(text.id() + ".line");
		return new TitleSettings(Collections.unmodifiableMap(next));
	}
}
