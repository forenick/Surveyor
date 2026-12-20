package dev.skysurveyor.leap;

import dev.skysurveyor.detection.TextPatterns;

public final class LeapText {
	private final TextPatterns patterns;

	public LeapText(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public boolean onCooldown(String legacy) {
		return patterns.matches("leap.on_cooldown", TextPatterns.clean(legacy));
	}
}
