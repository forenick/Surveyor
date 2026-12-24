package dev.skysurveyor.calc;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideHelpTest {
	@Test
	void everySourceIsExplained() {
		String text = GuideHelp.blocks(false).stream().filter(block -> block.title().equals("Your numbers")).findFirst().orElseThrow().lines().toString();
		for (String word : List.of("tracked", "typed by you", "starting value", "calculated")) assertTrue(text.contains(word), word);
	}

	@Test
	void plainText() {
		for (boolean red : new boolean[] {false, true}) {
			for (GuideHelp.Block block : GuideHelp.blocks(red)) {
				assertFalse(block.title().isBlank());
				assertFalse(block.lines().isEmpty(), block.title());
				for (String line : block.lines()) {
					assertFalse(line.isBlank(), block.title());
					assertFalse(line.contains("·") || line.contains("—"), line);
				}
			}
		}
	}

	@Test
	void namesTheColourOfASkip() {
		assertTrue(GuideHelp.blocks(false).toString().contains("§fGrey§7 skip it"));
		assertTrue(GuideHelp.blocks(true).toString().contains("§cRed§7 skip it"));
		assertTrue(GuideHelp.blocks(false).toString().contains("Spawns after " + Learner.MIN_SPAWNS + ","));
	}
}
