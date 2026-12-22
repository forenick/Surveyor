package dev.skysurveyor.mining;

import java.util.List;

import org.junit.jupiter.api.Test;

import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MiningTextTest {
	private static final MiningStats JASPER = stats().millis(710_457).setup(50_722).blocks(1255).spread(210).ticks(10.0).boost(4.0, 155_778)
			.blockTicks(10.0).build();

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
	void pausedLineAndMixedTicks() {
		MiningText.Lines lines = MiningText.of(stats().millis(600_000).setup(500).blocks(900).spread(0).ticks(12.4).noBoost().paused(14_000)
				.blockTicks(null).build());
		assertNull(lines.withSetup());
		assertEquals(List.of("§fEfficiency 93%", "§7Blocks you broke §f900", "§7Nonstop mining would break §f968",
				"§8Over 10m 0s, from your first gem block", "§8At 12.4 ticks a block", "§8Paused 14s"), lines.tooltip());
	}

	@Test
	void allBoostShowsSetupWithoutANumber() {
		MiningText.Lines lines = MiningText.of(stats().millis(20_000).setup(30_000).blocks(100).spread(0).ticks(null).boost(4.0, 20_000).blockTicks(null).build());
		assertNull(lines.withSetup());
		assertEquals(List.of("§fEfficiency 100%", "§7Blocks you broke §f100", "§7Nonstop mining would break §f100",
				"§8Over 20s, from your first gem block", "§8At 4 ticks a block in boost", "§8Boost 20s (100%)", "", "§7Not counted",
				"§8Setup 30s"), lines.tooltip());
	}

	@Test
	void hoverTicksMatchTheNonstopCount() {
		MiningText.Lines lines = MiningText.of(stats().millis(600_000).setup(0).blocks(900).spread(0).ticks(9.0).noBoost().blockTicks(10.0).build());
		assertEquals("§7Nonstop mining would break §f1,333", lines.tooltip().get(2));
		assertEquals("§8At 9 ticks a block", lines.tooltip().get(4));
	}
}
