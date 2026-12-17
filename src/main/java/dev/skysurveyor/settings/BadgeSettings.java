package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

public record BadgeSettings(Placement placement) {
	public static final BadgeSettings DEFAULTS = new BadgeSettings(Placement.FRONT);

	public enum Placement {
		@SerializedName("front")
		FRONT,
		@SerializedName("before_name")
		BEFORE_NAME,
		@SerializedName("after")
		AFTER
	}

	public BadgeSettings repaired() {
		return new BadgeSettings(placement == null ? DEFAULTS.placement : placement);
	}

	public BadgeSettings withPlacement(Placement value) {
		return new BadgeSettings(value);
	}
}
