package dev.skysurveyor.settings;

import dev.skysurveyor.util.Format;

public record WaypointSettings(Boolean fossil, String color, Boolean corpse, String corpseColor, Boolean leap, String leapColor,
		Boolean leapArc) {
	public static final WaypointSettings DEFAULTS = new WaypointSettings(true, "#FF55FF", true, "#55FFFF", false, "#FFFF55", true);

	public WaypointSettings repaired() {
		return new WaypointSettings(fossil == null ? DEFAULTS.fossil : fossil, Format.rgb(color) == null ? DEFAULTS.color : color,
				corpse == null ? DEFAULTS.corpse : corpse, Format.rgb(corpseColor) == null ? DEFAULTS.corpseColor : corpseColor,
				leap == null ? DEFAULTS.leap : leap, Format.rgb(leapColor) == null ? DEFAULTS.leapColor : leapColor,
				leapArc == null ? DEFAULTS.leapArc : leapArc);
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
		return new WaypointSettings(value, color, corpse, corpseColor, leap, leapColor, leapArc);
	}

	public WaypointSettings withColor(int rgb) {
		return new WaypointSettings(fossil, Format.hex(rgb), corpse, corpseColor, leap, leapColor, leapArc);
	}

	public WaypointSettings withCorpse(boolean value) {
		return new WaypointSettings(fossil, color, value, corpseColor, leap, leapColor, leapArc);
	}

	public WaypointSettings withCorpseColor(int rgb) {
		return new WaypointSettings(fossil, color, corpse, Format.hex(rgb), leap, leapColor, leapArc);
	}

	public boolean isLeap() {
		return leap;
	}

	public WaypointSettings withLeap(boolean value) {
		return new WaypointSettings(fossil, color, corpse, corpseColor, value, leapColor, leapArc);
	}

	public int leapRgb() {
		Integer rgb = Format.rgb(leapColor);
		return rgb == null ? Format.rgb(DEFAULTS.leapColor) : rgb;
	}

	public WaypointSettings withLeapColor(int rgb) {
		return new WaypointSettings(fossil, color, corpse, corpseColor, leap, Format.hex(rgb), leapArc);
	}

	public boolean isLeapArc() {
		return leapArc;
	}

	public WaypointSettings withLeapArc(boolean value) {
		return new WaypointSettings(fossil, color, corpse, corpseColor, leap, leapColor, value);
	}
}
