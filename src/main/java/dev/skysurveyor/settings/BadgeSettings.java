package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

// field names are saved
public record BadgeSettings(Placement placement, String ownRank) {
	public static final BadgeSettings DEFAULTS = new BadgeSettings(Placement.FRONT, null);

	public enum Placement {
		@SerializedName("front")
		FRONT,
		@SerializedName("before_name")
		BEFORE_NAME,
		@SerializedName("after")
		AFTER
	}

	public BadgeSettings repaired() {
		return new BadgeSettings(placement == null ? DEFAULTS.placement : placement, ownRank);
	}

	public BadgeSettings withPlacement(Placement value) {
		return new BadgeSettings(value, ownRank);
	}

	public BadgeSettings withOwnRank(String value) {
		return new BadgeSettings(placement, value);
	}
}
