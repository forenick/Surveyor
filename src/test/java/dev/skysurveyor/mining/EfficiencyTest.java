package dev.skysurveyor.mining;

import org.junit.jupiter.api.Test;

import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class EfficiencyTest {
	private static final MiningStats JASPER = stats().millis(705_000).setup(36_000).blocks(1168).spread(63).ticks(13.0).boost(4.0, 188_000).blockTicks(null).build();

	@Test
	void theDesignDocsShaftIs67Percent() {
		assertEquals(1735.4, Efficiency.nonstop(JASPER), 0.1);
		assertEquals(0.673, Efficiency.of(JASPER), 0.001);
	}

	@Test
	void oneBreakTimeMissingUsesTheOther() {
		MiningStats noBoostBlocks = stats().millis(100_000).setup(0).blocks(100).spread(0).ticks(10.0).boost(null, 20_000).blockTicks(null).build();
		assertEquals(100_000 / 50.0 / 10, Efficiency.nonstop(noBoostBlocks), 1e-9);
		MiningStats onlyBoostBlocks = stats().millis(20_000).setup(0).blocks(100).spread(0).ticks(null).boost(4.0, 20_000).blockTicks(null).build();
		assertEquals(100.0, Efficiency.nonstop(onlyBoostBlocks), 1e-9);
	}

	@Test
	void nothingToSay() {
		assertNull(Efficiency.of(null));
		assertNull(Efficiency.of(stats().millis(60_000).setup(0).blocks(0).spread(0).block(null).ticks(null).noBoost().blockTicks(null).build()));
		assertNull(Efficiency.of(stats().millis(0).setup(0).blocks(5).spread(0).ticks(13.0).noBoost().blockTicks(null).build()));
	}

	@Test
	void stoneCountedSavesAreHidden() {
		MiningStats saved = stats().millis(712_790).setup(41_776).blocks(1949).spread(4475).block("stone").ticks(7.6747776033490345)
				.boost(3.937777777777778, 138_392).paused(55_449).blockTicks(4.0).build();
		assertEquals(0.886, Efficiency.of(saved), 0.001, "what alpha.16 showed");
		assertNull(Efficiency.shown(saved));
		assertNull(Efficiency.record(saved));
		assertNull(MiningText.of(saved));
		assertEquals(0.60, Efficiency.shown(stats().millis(712_790).setup(39_000).blocks(1054).spread(180).block("green_stained_glass").ticks(8.6)
				.boost(4.0, 141_000).paused(55_449).build()),
				0.1);
	}

	@Test
	void skippedShaftsShowNothing() {
		MiningStats few = stats().millis(60_000).setup(0).blocks(Efficiency.MIN_BLOCKS - 1).spread(0).ticks(8.0).noBoost().blockTicks(null).build();
		assertNotNull(Efficiency.of(few));
		assertNull(Efficiency.shown(few));
		assertNull(MiningText.of(few));
	}

	@Test
	void setupCountsAtTheBreakTimeOutsideBoost() {
		assertEquals(1168 / (Efficiency.nonstop(JASPER) + 36.0 * 20 / 13), Efficiency.withSetup(JASPER), 1e-6);
	}

	@Test
	void noWithSetupForSkippedOrAllBoostShafts() {
		assertNull(Efficiency.withSetup(stats().millis(60_000).setup(30_000).blocks(20).spread(0).ticks(10.0).noBoost().blockTicks(null).build()));
		assertNull(Efficiency.withSetup(null));
		assertNull(Efficiency.withSetup(stats().millis(20_000).setup(30_000).blocks(100).spread(0).ticks(null).boost(4.0, 20_000).blockTicks(null).build()));
	}
}
