package dev.skysurveyor.calc;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
	void theGearLineFollowsTheSetting() {
		String five = GuideHelp.blocks(5).toString();
		assertEquals(true, five.contains("newest 5 mined shafts") && five.contains("after about 3 mined shafts"));
		assertEquals(true, GuideHelp.blocks(10).toString().contains("after about 6 mined shafts"));
		assertEquals(true, GuideHelp.blocks(0).toString().contains("outnumber the older ones in the range"));
	}
}
