package dev.skysurveyor.mining;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlockCracksTest {
	private static final String JADE = "lime_stained_glass";
	private final BlockCracks cracks = new BlockCracks();
	private long now;

	@BeforeEach
	void fiveJadesOf400() {
		for (int i = 0; i < BlockCracks.MIN_BLOCKS; i++) mine(100 + i, 400);
	}

	@Test
	void runsFromTheFirstHit() {
		cracks.onHit(1, JADE, false, now);
		assertEquals(Map.of(1L, 0), at(0));
		assertEquals(Map.of(1L, 5), at(200));
		assertEquals(Map.of(1L, 9), at(390));
		assertEquals(Map.of(1L, 9), at(900), "waits full until the server takes the block");
		cracks.onBreak(1, now + 900);
		assertEquals(Map.of(), at(900));
	}

	@Test
	void paneCountsAsItsBlock() {
		cracks.onHit(1, JADE + "_pane", false, now);
		assertEquals(Map.of(1L, 5), at(200));
	}

	@Test
	void nothingBeforeFiveOfAKind() {
		cracks.onHit(1, JADE, true, now);
		assertEquals(Map.of(), at(200), "boost has its own times");
		cracks.onHit(2, "red_stained_glass", false, now);
		assertEquals(Map.of(), at(100));
	}

	@Test
	void leftNearlyDoneRunsOn() {
		cracks.onHit(1, JADE, false, now);
		cracks.onHit(2, JADE, false, now + 320);
		assertEquals(Map.of(1L, 9, 2L, 1), at(370));
		assertEquals(Map.of(2L, 9), at(900), "not gone in time, back to the server's crack");
	}

	@Test
	void leftHalfwayWaitsAndGoesOn() {
		cracks.onHit(1, JADE, false, now);
		cracks.onRelease(now + 160);
		assertEquals(Map.of(1L, 4), at(400));
		cracks.onHit(1, JADE, false, now + 1_000);
		assertEquals(Map.of(1L, 4), at(1_000));
		assertEquals(Map.of(1L, 6), at(1_100));
	}

	@Test
	void leftTooLongStartsOver() {
		cracks.onHit(1, JADE, false, now);
		cracks.onRelease(now + 160);
		cracks.onHit(1, JADE, false, now + 4_000);
		assertEquals(Map.of(1L, 0), at(4_000));
	}

	@Test
	void blocksWithEarlierProgressDontCount() {
		for (int i = 0; i < 20; i++) {
			cracks.onHit(1, JADE, false, now);
			cracks.onRelease(now + 100);
			cracks.onHit(1, JADE, false, now + 200);
			cracks.onBreak(1, now + 350);
			now += 1_000;
		}
		cracks.onHit(1, JADE, false, now);
		assertEquals(Map.of(1L, 5), at(200));
	}

	@Test
	void theRestOfABlockDoesntCountWhenBoostStarted() {
		for (int i = 0; i < BlockCracks.MIN_BLOCKS; i++) {
			cracks.onHit(1, JADE, false, now);
			cracks.onRelease(now + 200);
			cracks.onHit(1, JADE, true, now + 300);
			cracks.onBreak(1, now + 420);
			now += 1_000;
		}
		cracks.onHit(1, JADE, true, now);
		assertEquals(Map.of(), at(50));
	}

	@Test
	void followsANewSpeed() {
		for (int i = 0; i < 8; i++) mine(200 + i, 200);
		cracks.onHit(1, JADE, false, now);
		assertEquals(Map.of(1L, 5), at(100));
	}

	private void mine(long pos, long millis) {
		cracks.onHit(pos, JADE, false, now);
		cracks.onBreak(pos, now + millis);
		now += millis;
	}

	private Map<Long, Integer> at(long after) {
		Map<Long, Integer> out = new HashMap<>();
		cracks.draw(now + after, (pos, share) -> out.put(pos, BlockCracks.stage(share)));
		return out;
	}
}
