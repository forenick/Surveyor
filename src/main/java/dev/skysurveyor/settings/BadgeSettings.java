package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

// field names are saved
public record BadgeSettings(Placement placement, String ownRank, String ownRankUuid) {
	public static final BadgeSettings DEFAULTS = new BadgeSettings(Placement.FRONT, null, null);

	public enum Placement {
		@SerializedName("front")
		FRONT,
		@SerializedName("before_name")
		BEFORE_NAME,
		@SerializedName("after")
		AFTER
	}

	public BadgeSettings repaired() {
		return new BadgeSettings(placement == null ? DEFAULTS.placement : placement, ownRank, ownRankUuid);
	}

	public BadgeSettings withPlacement(Placement value) {
		return new BadgeSettings(value, ownRank, ownRankUuid);
	}

	public BadgeSettings withOwnRank(String rank, String uuid) {
		return new BadgeSettings(placement, rank, uuid);
	}

	public String ownRank(String uuid) {
		return uuid != null && uuid.equals(ownRankUuid) ? ownRank : null;
	}
}
