package dev.skysurveyor.settings;

import java.util.Locale;

// "waypoints" in config.json, names never rename. color = "#RRGGBB"
public record WaypointSettings(Boolean fossil, String color) {
	// on, nick 2026-11-21. essence purple, display choice
	public static final WaypointSettings DEFAULTS = new WaypointSettings(true, "#FF55FF");

	// hand edited file, anything missing or weird = default
	public WaypointSettings repaired() {
		return new WaypointSettings(fossil == null ? DEFAULTS.fossil : fossil, rgb(color) == null ? DEFAULTS.color : color);
	}

	public boolean isFossil() {
		return fossil;
	}

	public int colorRgb() {
		Integer rgb = rgb(color);
		return rgb == null ? rgb(DEFAULTS.color) : rgb;
	}

	public WaypointSettings withFossil(boolean value) {
		return new WaypointSettings(value, color);
	}

	public WaypointSettings withColor(int rgb) {
		return new WaypointSettings(fossil, hex(rgb));
	}

	public static String hex(int rgb) {
		return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
	}

	// null = not #RRGGBB
	static Integer rgb(String text) {
		if (text == null || !text.matches("#[0-9A-Fa-f]{6}")) return null;
		return Integer.parseInt(text.substring(1), 16);
	}
}
