package dev.skysurveyor.settings;

import dev.skysurveyor.util.Format;

public record WaypointSettings(Boolean fossil, String color, Boolean corpse, String corpseColor, Boolean leap) {
	public static final WaypointSettings DEFAULTS = new WaypointSettings(true, "#FF55FF", true, "#55FFFF", false);

	public WaypointSettings repaired() {
		return new WaypointSettings(fossil == null ? DEFAULTS.fossil : fossil, Format.rgb(color) == null ? DEFAULTS.color : color,
				corpse == null ? DEFAULTS.corpse : corpse, Format.rgb(corpseColor) == null ? DEFAULTS.corpseColor : corpseColor,
				leap == null ? DEFAULTS.leap : leap);
	}

	public boolean isFossil() {
		return fossil;
	}

	public int colorRgb() {
		Integer rgb = Format.rgb(color);
		return rgb == null ? Format.rgb(DEFAULTS.color) : rgb;
	}

	public boolean isCorpse() {
		return corpse;
	}

	public int corpseRgb() {
		Integer rgb = Format.rgb(corpseColor);
		return rgb == null ? Format.rgb(DEFAULTS.corpseColor) : rgb;
	}

	public WaypointSettings withFossil(boolean value) {
		return new WaypointSettings(value, color, corpse, corpseColor, leap);
	}

	public WaypointSettings withColor(int rgb) {
		return new WaypointSettings(fossil, Format.hex(rgb), corpse, corpseColor, leap);
	}

	public WaypointSettings withCorpse(boolean value) {
		return new WaypointSettings(fossil, color, value, corpseColor, leap);
	}

	public WaypointSettings withCorpseColor(int rgb) {
		return new WaypointSettings(fossil, color, corpse, Format.hex(rgb), leap);
	}

	public boolean isLeap() {
		return leap;
	}

	public WaypointSettings withLeap(boolean value) {
		return new WaypointSettings(fossil, color, corpse, corpseColor, value);
	}
}
