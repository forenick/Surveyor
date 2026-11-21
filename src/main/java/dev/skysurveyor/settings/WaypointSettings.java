package dev.skysurveyor.settings;

// "waypoints" in config.json, names never rename
public record WaypointSettings(Boolean fossil) {
	// off, nicks plan 2026-11-21
	public static final WaypointSettings DEFAULTS = new WaypointSettings(false);

	// hand edited file, anything missing = default
	public WaypointSettings repaired() {
		return new WaypointSettings(fossil == null ? DEFAULTS.fossil : fossil);
	}

	public boolean isFossil() {
		return fossil;
	}

	public WaypointSettings withFossil(boolean value) {
		return new WaypointSettings(value);
	}
}
