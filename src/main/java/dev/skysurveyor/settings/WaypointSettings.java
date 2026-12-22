package dev.skysurveyor.settings;

import dev.skysurveyor.util.Format;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

public record WaypointSettings(Boolean fossil, String color, Boolean corpse, String corpseColor, Boolean leap, String leapColor,
		Boolean leapArc) {
	public static final WaypointSettings DEFAULTS = new WaypointSettings(null, null, null, null, null, null, null);

	public WaypointSettings {
		fossil = or(fossil, true);
		color = Format.rgb(color) == null ? "#FF55FF" : color;
		corpse = or(corpse, true);
		corpseColor = Format.rgb(corpseColor) == null ? "#55FFFF" : corpseColor;
		leap = or(leap, false);
		leapColor = Format.rgb(leapColor) == null ? "#FFFF55" : leapColor;
		leapArc = or(leapArc, true);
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
		return with(this, "fossil", value);
	}

	public WaypointSettings withColor(int rgb) {
		return with(this, "color", Format.hex(rgb));
	}

	public WaypointSettings withCorpse(boolean value) {
		return with(this, "corpse", value);
	}

	public WaypointSettings withCorpseColor(int rgb) {
		return with(this, "corpseColor", Format.hex(rgb));
	}

	public boolean isLeap() {
		return leap;
	}

	public WaypointSettings withLeap(boolean value) {
		return with(this, "leap", value);
	}

	public int leapRgb() {
		Integer rgb = Format.rgb(leapColor);
		return rgb == null ? Format.rgb(DEFAULTS.leapColor) : rgb;
	}

	public WaypointSettings withLeapColor(int rgb) {
		return with(this, "leapColor", Format.hex(rgb));
	}

	public boolean isLeapArc() {
		return leapArc;
	}

	public WaypointSettings withLeapArc(boolean value) {
		return with(this, "leapArc", value);
	}
}
