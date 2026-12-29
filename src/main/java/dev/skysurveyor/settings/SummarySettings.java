package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;
import static dev.skysurveyor.settings.Records.within;

public record SummarySettings(Show show, Style style, Position position, Double seconds) {
	public static final double MIN_SECONDS = 1;
	public static final double MAX_SECONDS = 60;
	public static final SummarySettings DEFAULTS = new SummarySettings(null, null, null, null);

	public SummarySettings {
		show = or(show, Show.TOAST);
		style = or(style, Style.VANILLA);
		position = or(position, Position.TOP_RIGHT);
		seconds = within(seconds, MIN_SECONDS, MAX_SECONDS, 5.0);
	}

	public enum Show {
		@SerializedName("toast")
		TOAST,
		@SerializedName("chat")
		CHAT,
		@SerializedName("both")
		BOTH,
		@SerializedName("off")
		OFF;

		public boolean toast() {
			return this == TOAST || this == BOTH;
		}

		public boolean chat() {
			return this == CHAT || this == BOTH;
		}
	}

	public enum Style {
		@SerializedName("vanilla")
		VANILLA,
		@SerializedName("frame")
		FRAME,
		@SerializedName("dark")
		DARK
	}

	public enum Position {
		@SerializedName("top_right")
		TOP_RIGHT,
		@SerializedName("movable")
		MOVABLE
	}

	public boolean movableToast() {
		return show.toast() && position == Position.MOVABLE;
	}

	public SummarySettings withShow(Show value) {
		return with(this, "show", value);
	}

	public SummarySettings withStyle(Style value) {
		return with(this, "style", value);
	}

	public SummarySettings withPosition(Position value) {
		return with(this, "position", value);
	}

	public SummarySettings withSeconds(double value) {
		return with(this, "seconds", value);
	}
}
