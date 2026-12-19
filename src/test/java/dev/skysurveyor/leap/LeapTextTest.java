package dev.skysurveyor.leap;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeapTextTest {
	private final LeapText text = new LeapText(TextPatterns.defaults());

	@Test
	void theCooldownLineIsRead() {
		assertTrue(text.onCooldown("§cThis ability is on cooldown for 1s."));
	}

	@Test
	void otherCooldownLinesAreNot() {
		assertFalse(text.onCooldown("§cYour Pickaxe ability is on cooldown for 1s."));
		assertFalse(text.onCooldown("§cThis action is currently on cooldown!"));
	}
}
