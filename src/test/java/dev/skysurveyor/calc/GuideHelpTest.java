package dev.skysurveyor.calc;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideHelpTest {
	@Test
	void everySourceIsExplained() {
		String text = GuideHelp.blocks(5).stream().filter(block -> block.title().equals("Your numbers")).findFirst().orElseThrow().lines().toString();
		for (String word : List.of("tracked", "typed by you", "starting value", "calculated")) assertTrue(text.contains(word), word);
	}

	@Test
	void plainText() {
		for (int mined : new int[] {0, 5, 10}) {
			for (GuideHelp.Block block : GuideHelp.blocks(mined)) {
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
	void theBriefOneNamesTheColourOfASkip() {
		assertTrue(GuideHelp.brief(false).toString().contains("§fGrey§7 skip it"));
		assertTrue(GuideHelp.brief(true).toString().contains("§cRed§7 skip it"));
		assertTrue(GuideHelp.brief(false).toString().contains("Spawns after " + Learner.MIN_SPAWNS + ","));
	}

	@Test
	void theGearLineFollowsTheSetting() {
		assertTrue(GuideHelp.blocks(5).toString().contains("after about 3 mined shafts"));
		assertTrue(GuideHelp.blocks(10).toString().contains("after about 6 mined shafts"));
		assertTrue(GuideHelp.blocks(0).toString().contains("outnumber the older ones in the range"));
	}
}
