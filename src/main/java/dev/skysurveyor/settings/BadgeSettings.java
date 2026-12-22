package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

// field names are saved
public record BadgeSettings(Placement placement, String ownRank, String ownRankUuid) {
	public static final BadgeSettings DEFAULTS = new BadgeSettings(null, null, null);

	public BadgeSettings {
		placement = or(placement, Placement.FRONT);
	}

	public enum Placement {
		@SerializedName("front")
		FRONT,
		@SerializedName("before_name")
		BEFORE_NAME,
		@SerializedName("after")
		AFTER
	}

	public BadgeSettings withPlacement(Placement value) {
		return with(this, "placement", value);
	}

	public BadgeSettings withOwnRank(String rank, String uuid) {
		return new BadgeSettings(placement, rank, uuid);
	}

	public String ownRank(String uuid) {
		return uuid != null && uuid.equals(ownRankUuid) ? ownRank : null;
	}
}
