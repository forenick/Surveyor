package dev.skysurveyor.settings;

import java.time.LocalDate;
import java.time.Month;

import com.google.gson.annotations.SerializedName;

import static dev.skysurveyor.settings.Records.clamp;
import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

public record LooksSettings(Look look, Style style, Accent accent, Snow snow, Boolean moves, Integer opacity, Boolean hud, Boolean board,
		Integer panels, Integer boxes, Highlight highlight, Boolean hideSnowrider) {
	public static final LooksSettings DEFAULTS = new LooksSettings(null, null, null, null, null, null, null, null, null, null, null, null);
	public static final int MIN_OPACITY = 40;
	public static final int MAX_OPACITY = 100;
	public static final int MIN_PANELS = 40;
	public static final int MIN_BOXES = 10;
	private static final int PANEL = 0x141414;

	public LooksSettings {
		look = or(look, Look.AUTO);
		style = or(style, Style.SNOWFALL);
		accent = or(accent, Accent.RED);
		snow = or(snow, Snow.LIGHT);
		moves = or(moves, true);
		opacity = clamp(opacity, 85, MIN_OPACITY, MAX_OPACITY);
		hud = or(hud, true);
		board = or(board, true);
		panels = clamp(panels, 80, MIN_PANELS, 100);
		boxes = clamp(boxes, 50, MIN_BOXES, 100);
		highlight = or(highlight, Highlight.YELLOW);
		hideSnowrider = or(hideSnowrider, false);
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

	// no gold, green or red, those mean coins, gains and losses, and no white, that is a button not picked
	public enum Highlight {
		@SerializedName("yellow")
		YELLOW('e', 0xFFFF55),
		@SerializedName("aqua")
		AQUA('b', 0x55FFFF),
		@SerializedName("pink")
		PINK('d', 0xFF55FF);

		public final char code;
		public final int rgb;

		Highlight(char code, int rgb) {
			this.code = code;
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

	public boolean isHideSnowrider() {
		return hideSnowrider;
	}

	public int panelColour() {
		return alpha(panels) | PANEL;
	}

	public int boxColour() {
		return alpha(boxes);
	}

	private static int alpha(int percent) {
		return Math.round(percent * 2.55f) << 24;
	}

	public LooksSettings withPanels(int value) {
		return with(this, "panels", value);
	}

	public LooksSettings withBoxes(int value) {
		return with(this, "boxes", value);
	}

	public LooksSettings withHighlight(Highlight value) {
		return with(this, "highlight", value);
	}

	public LooksSettings withHideSnowrider(boolean value) {
		return with(this, "hideSnowrider", value);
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
