package dev.skysurveyor.mining;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MiningTextTest {
	// nicks jasper shaft of 2026-11-22 13:01 as 0.26.0-alpha.28 saved it
	private static final MiningStats JASPER = new MiningStats(710_457, 50_722, 1255, 210, "magenta_stained_glass", 10.0, 4.0, 155_778, 0, 10.0);

	@Test
	void theRowAndItsHover() {
		MiningText.Lines lines = MiningText.of(JASPER);
		assertEquals("66%", lines.value());
		assertEquals("63%", lines.withSetup());
		assertEquals(List.of(
				"§fEfficiency 66%",
				"§7Blocks you broke §f1,255",
				"§7Nonstop mining would break §f1,888",
				"§8Over 11m 50s, from your first gem block",
				"§8At 10 ticks a block, 4 in boost",
				"§8Boost 2m 35s (22%)",
				"",
				"§7Not counted",
				"§8Setup 50s, 63% with it",
				"§8Gemstone Spread 210 blocks, 17% on top"), lines.tooltip());
	}

	@Test
	void setupCountsAtTheBreakTimeOutsideBoost() {
		// 1,888 nonstop + 50.722 s x 20 / 10
		assertEquals(1255 / (Efficiency.nonstop(JASPER) + 101.444), Efficiency.withSetup(JASPER), 1e-6);
	}

	@Test
	void aSkippedShaftHasNoWithSetup() {
		assertNull(Efficiency.withSetup(new MiningStats(60_000, 30_000, 20, 0, "x", 10.0, null, 0, 0)));
		assertNull(Efficiency.withSetup(null));
	}
}
