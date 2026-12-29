package dev.skysurveyor.settings;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

// how the player left Surveyor's screen: the sidebar folded, Details open in a session
public record ScreenSettings(Boolean folded, Boolean details) {
	public static final ScreenSettings DEFAULTS = new ScreenSettings(null, null);

	public ScreenSettings {
		folded = or(folded, false);
		details = or(details, false);
	}

	public ScreenSettings withFolded(boolean value) {
		return with(this, "folded", value);
	}

	public ScreenSettings withDetails(boolean value) {
		return with(this, "details", value);
	}
}
