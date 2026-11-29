package dev.skysurveyor.hud;

// pity widget missing from tab. client thread
final class PityNote {
	// same wait as the effects note. display choice
	static final long NOTE_AFTER_MILLIS = 5_000;

	private Long missingSince;
	private boolean on;

	// widget only exists in the mines, not in shafts
	void onTab(long now, boolean inMiningArea, boolean hasPity) {
		boolean missing = inMiningArea && !hasPity;
		missingSince = !missing ? null : missingSince == null ? now : missingSince;
		on = missingSince != null && now - missingSince >= NOTE_AFTER_MILLIS;
	}

	void reset() {
		missingSince = null;
		on = false;
	}

	boolean on() {
		return on;
	}
}
