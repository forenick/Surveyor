package dev.skysurveyor.settings;

import java.time.LocalDate;
import java.time.Month;

import com.google.gson.annotations.SerializedName;

import static dev.skysurveyor.settings.Records.clamp;
import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

public record LooksSettings(Look look, Style style, Accent accent, Snow snow, Boolean moves, Integer opacity, Boolean hud, Boolean board) {
	public static final LooksSettings DEFAULTS = new LooksSettings(null, null, null, null, null, null, null, null);
	public static final int MIN_OPACITY = 40;
	public static final int MAX_OPACITY = 100;

	public LooksSettings {
		look = or(look, Look.AUTO);
		style = or(style, Style.SNOWFALL);
		accent = or(accent, Accent.RED);
		snow = or(snow, Snow.LIGHT);
		moves = or(moves, true);
		opacity = clamp(opacity, 85, MIN_OPACITY, MAX_OPACITY);
		hud = or(hud, true);
		board = or(board, true);
	}

	public enum Look {
		@SerializedName("auto")
		AUTO,
		@SerializedName("on")
		ON,
		@SerializedName("off")
		OFF
	}

	public enum Style {
		@SerializedName("snowfall")
		SNOWFALL,
		@SerializedName("garland")
		GARLAND
	}

	public enum Accent {
		@SerializedName("red")
		RED(0xFF5555),
		@SerializedName("gold")
		GOLD(0xFFAA00),
		@SerializedName("aqua")
		AQUA(0x55FFFF),
		@SerializedName("green")
		GREEN(0x55FF55),
		@SerializedName("pink")
		PINK(0xFF55FF),
		@SerializedName("white")
		WHITE(0xFFFFFF);

		public final int rgb;

		Accent(int rgb) {
			this.rgb = rgb;
		}
	}

	public enum Snow {
		@SerializedName("light")
		LIGHT,
		@SerializedName("heavy")
		HEAVY,
		@SerializedName("off")
		OFF
	}

	public boolean on(LocalDate today) {
		return switch (look) {
			case ON -> true;
			case OFF -> false;
			case AUTO -> today.getMonth() == Month.DECEMBER;
		};
	}

	public boolean isMoves() {
		return moves;
	}

	public boolean isHud() {
		return hud;
	}

	public boolean isBoard() {
		return board;
	}

	public LooksSettings withLook(Look value) {
		return with(this, "look", value);
	}

	public LooksSettings withStyle(Style value) {
		return with(this, "style", value);
	}

	public LooksSettings withAccent(Accent value) {
		return with(this, "accent", value);
	}

	public LooksSettings withSnow(Snow value) {
		return with(this, "snow", value);
	}

	public LooksSettings withMoves(boolean value) {
		return with(this, "moves", value);
	}

	public LooksSettings withOpacity(int value) {
		return with(this, "opacity", value);
	}

	public LooksSettings withHud(boolean value) {
		return with(this, "hud", value);
	}

	public LooksSettings withBoard(boolean value) {
		return with(this, "board", value);
	}
}
