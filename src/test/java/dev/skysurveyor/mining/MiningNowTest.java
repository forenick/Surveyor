package dev.skysurveyor.mining;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;
import dev.skysurveyor.detection.ShaftEvent.PortalSpawned;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.TestShafts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiningNowTest {
	private static final String GEM = "lime_stained_glass";
	private boolean mines = true;
	private final MiningNow now = new MiningNow(() -> mines, block -> block.contains("stained_glass"));

	private long mine(long at, int blocks, int ticks, int every) {
		long t = at;
		for (int i = 0; i < blocks; i++) {
			t += every * 50L;
			now.onHit(t - ticks * 50L);
			now.onBreak(t, GEM, ticks, true, 0);
		}
		return t;
	}

	@Test
	void nothingYetIsDash() {
		assertNull(now.percent(10_000));
	}

	@Test
	void tunnelLoopCountsFromItsFirstBlock() {
		long end = mine(60_000, 50, 8, 10);
		assertEquals(80L, now.percent(end));
	}

	@Test
	void underTenBlocksIsDash() {
		long end = mine(0, MiningNow.HUD_MIN_BLOCKS - 1, 8, 8);
		assertNull(now.percent(end));
		end = mine(end, 1, 8, 8);
		assertEquals(100L, now.percent(end));
	}

	@Test
	void neverOverAHundred() {
		long end = mine(0, 30, 10, 8);
		assertEquals(100L, now.percent(end));
		assertEquals(1.0, now.track(end).getLast());
	}

	@Test
	void hubBlocksDontCount() {
		mines = false;
		long end = mine(0, 50, 8, 8);
		assertNull(now.percent(end));
	}

	@Test
	void twoMinutesWithoutMiningStartsANewLoop() {
		long end = mine(0, 50, 8, 16);
		assertEquals(51L, now.percent(end));
		assertEquals(49L, now.percent(end + 1_000));
		assertNull(now.percent(end + MiningNow.LOOP_GAP_MILLIS + 1));
		long next = mine(end + 3 * 60_000L, 50, 8, 8);
		assertEquals(100L, now.percent(next));
	}

	@Test
	void enteringAShaftSwitchesToTheShaft() {
		long end = mine(0, 50, 8, 16);
		Shaft shaft = TestShafts.entered(end + 5_000);
		now.onEvent(new ShaftEntered(shaft), end + 6_000);
		assertTrue(now.inShaft());
		assertNull(now.percent(end + 6_000));
		long mined = mine(end + 25_000, 100, 13, 13);
		assertEquals(100L, now.percent(mined));
		assertEquals(100, now.shaftStats(shaft.enteredAt(), mined).blocks());
	}

	@Test
	void theSpawnBlockWaitsForTheShaft() {
		assertNull(now.spawnBlock());
		long end = mine(0, 50, 8, 16);
		now.onBreak(end + 100, "infested_stone", 1, true, 0);
		now.onEvent(new PortalSpawned(true), end + 200);
		assertNull(now.spawnBlock(), "not in the shaft yet");
		now.onWorldChange();
		Shaft shaft = TestShafts.entered(end + 3_000);
		now.onEvent(new ShaftEntered(shaft), end + 3_000);
		assertEquals(GEM, now.spawnBlock());
		now.onEvent(new ShaftLeft(shaft), end + 60_000);
		assertEquals(GEM, now.spawnBlock(), "still there for the journal entry");
	}

	@Test
	void theLastGemBlockIsTheSpawnBlock() {
		long end = mine(0, 50, 8, 16);
		now.onBreak(end + 100, "black_stained_glass", 8, true, 0);
		now.onBreak(end + 200, "infested_stone", 1, true, 0);
		now.onEvent(new PortalSpawned(true), end + 300);
		now.onWorldChange();
		now.onEvent(new ShaftEntered(TestShafts.entered(end + 3_000)), end + 3_000);
		assertEquals("black_stained_glass", now.spawnBlock());
	}

	@Test
	void someoneElsesPortalHasNoSpawnBlock() {
		long end = mine(0, 50, 8, 16);
		now.onEvent(new PortalSpawned(false), end + 200);
		now.onWorldChange();
		now.onEvent(new ShaftEntered(TestShafts.entered(end + 3_000)), end + 3_000);
		assertNull(now.spawnBlock());
	}

	@Test
	void leavingStartsAFreshLoop() {
		Shaft shaft = TestShafts.entered(0);
		now.onEvent(new ShaftEntered(shaft), 0);
		long end = mine(1_000, 100, 13, 26);
		now.onEvent(new ShaftLeft(shaft), end);
		now.onWorldChange();
		assertNull(now.percent(end + 1_000));
		long tunnels = mine(end + 10_000, 30, 8, 8);
		assertEquals(100L, now.percent(tunnels));
	}

	@Test
	void trackSamplesTheLastMinuteEveryTenSeconds() {
		long end = mine(0, 150, 8, 8);
		assertEquals(1, now.track(end).size());
		assertEquals(1.0, now.track(end).getFirst(), 0.02);
		assertEquals(1, now.track(end + 5_000).size(), "not before 10 s");
		end = mine(end, 75, 8, 16);
		List<Double> points = now.track(end);
		assertEquals(2, points.size());
		assertEquals(0.5, points.getLast(), 0.03, "the last minute only");
		long next = mine(end + MiningNow.LOOP_GAP_MILLIS + 60_000, 30, 8, 8);
		assertEquals(1, now.track(next).size());
	}

	@Test
	void trackWaitsForTenBlocksOfANewMainBlock() {
		long end = mine(0, 10, 8, 8);
		now.percent(end);
		long t = end;
		for (int i = 0; i < 6; i++) now.onBreak(t += 100, "black_stained_glass", 15, true, 0);
		assertEquals(List.of(), now.track(t));
	}

	@Test
	void instaBrokenBlocksWhileLootingShowNothing() {
		Shaft shaft = TestShafts.entered(0);
		now.onEvent(new ShaftEntered(shaft), 0);
		long t = 20_000;
		for (int i = 0; i < 50; i++) {
			t += 200;
			now.onHit(t - 100);
			now.onBreak(t, i % 2 == 0 ? "quartz_block" : "quartz_slab", 1 + i % 3, false, 0);
		}
		assertNull(now.percent(t), "no real mining yet");
		for (int i = 0; i < 20; i++) {
			t += 300;
			now.onHit(t - 200);
			now.onBreak(t, "stone", 4, true, 0);
		}
		assertNull(now.percent(t), "4 ticks is the floor, still insta-mined");
		long end = mine(t + 40_000, 100, 13, 13);
		assertEquals(100L, now.percent(end), "counted from the first gem block, quartz left out");
	}

	@Test
	void slowFossilBlocksAreNeverTheMainBlock() {
		now.onEvent(new ShaftEntered(TestShafts.entered(0)), 0);
		long t = 20_000;
		for (int i = 0; i < 12; i++) {
			t += 1_000;
			now.onHit(t - 1_000);
			now.onBreak(t, "quartz_block", 20, true, 0);
		}
		assertNull(now.percent(t), "a fossil isn't what you mine");
		long end = mine(t + 3_000, 10, 13, 13);
		assertEquals(100L, now.percent(end), "gems from the tenth block on");
		assertEquals(GEM, now.current(end).block());
	}

	@Test
	void boostIsSeenInTheTunnelsToo() {
		now.onEvent(new PickaxeAbility("Mining Speed Boost"), 0);
		assertTrue(now.boosting());
	}

	@Test
	void keepsTheNumberForASecond() {
		long end = mine(0, 50, 8, 16);
		Long first = now.percent(end);
		mine(end, 20, 8, 8);
		assertEquals(first, now.percent(end + 999), "worked out again within the second");
		assertTrue(now.percent(end + 8_000) > first);
	}

	@Test
	void aNewShaftNeverShowsTheLoopsNumber() {
		long end = mine(0, 50, 8, 16);
		assertEquals(51L, now.percent(end));
		now.onEvent(new ShaftEntered(TestShafts.entered(end + 100)), end + 100);
		assertNull(now.percent(end + 200));
	}
}
