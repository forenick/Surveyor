package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.ShaftEvent.AbilityExpired;
import dev.skysurveyor.detection.ShaftEvent.ColdChanged;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiningMeterTest {
	private static final String GEM = "magenta_stained_glass";
	private static final String STONE = "stone";

	private static long mine(MiningMeter meter, long at, int blocks, int ticks, int every) {
		long now = at;
		for (int i = 0; i < blocks; i++) {
			now += every * 50L;
			meter.onHit(now);
			meter.onBreak(now, GEM, ticks, true, 0);
		}
		return now;
	}

	private static List<Integer> counts(int... tickAndCount) {
		List<Integer> out = new ArrayList<>();
		for (int i = 0; i < tickAndCount.length; i += 2) out.addAll(Collections.nCopies(tickAndCount[i + 1], tickAndCount[i]));
		return out;
	}

	@Test
	void timeLostToRoundingUpIsPaidBack() {
		assertEquals(10.5, MiningMeter.exactTicks(counts(9, 12, 10, 45, 11, 40, 12, 15)), 0.05);
		assertEquals(10.5, MiningMeter.exactTicks(counts(9, 14, 10, 50, 11, 53, 12, 21)), 0.06);
		assertEquals(9, MiningMeter.exactTicks(counts(8, 21, 9, 86, 10, 29, 11, 10)), "rounded down stays");
		assertEquals(11, MiningMeter.exactTicks(counts(10, 12, 11, 60, 12, 12)), "a few faster ones are ping");
		assertTrue(MiningMeter.exactTicks(counts(9, 5, 10, 28, 11, 43, 12, 30, 13, 10)) < 11, "both sides high is ping");
		assertEquals(4, MiningMeter.exactTicks(counts(4, 40, 5, 36, 6, 10)), "the floor");
	}

	@Test
	void exactTicksAreSavedNextToTheWholeOnes() {
		MiningStats many = inTurns(80);
		assertEquals(10.0, many.ticks());
		assertEquals(10.0, many.blockTicks());
		assertEquals(10.5, many.exactTicks(), 1e-9);
		assertEquals(10.5, many.exactBlockTicks(), 1e-9);
		assertNull(many.exactBoostTicks());
		assertEquals(10.5, many.exact().ticks(), 1e-9);
		assertEquals(10.5, many.exact().shownTicks(), 1e-9);
		assertEquals(many.exact(), many.exact().exact());

		MiningStats few = inTurns(MiningMeter.EXACT_MIN - 2);
		assertNull(few.exactTicks(), "too few breaks");
		assertEquals(few, few.exact());

		MiningMeter steady = new MiningMeter();
		long end = mine(steady, 0, 200, 13, 13);
		assertNull(steady.stats(0, end).exactTicks(), "the same as the whole count");
	}

	private static MiningStats inTurns(int blocks) {
		MiningMeter meter = new MiningMeter();
		long now = 0;
		for (int i = 0; i < blocks / 2; i++) {
			now = mine(meter, now, 1, 11, 11);
			now = mine(meter, now, 1, 10, 10);
		}
		return meter.stats(0, now);
	}

	@Test
	void nothingBrokenIsNull() {
		assertNull(new MiningMeter().stats(0, 60_000));
	}

	@Test
	void nonstopMiningIsAHundredPercent() {
		MiningMeter meter = new MiningMeter();
		long end = mine(meter, 0, 200, 13, 13);
		MiningStats stats = meter.stats(0, end);
		assertEquals(200, stats.blocks());
		assertEquals(13.0, stats.ticks());
		assertNull(stats.boostTicks());
		assertEquals(0, stats.setupMillis());
		assertEquals(1.0, Efficiency.of(stats), 1e-9);
	}

	@Test
	void blocksPerRunningConsumable() {
		MiningMeter meter = new MiningMeter();
		long end = mine(meter, 0, 50, 13, 13);
		assertNull(meter.stats(0, end).effects());
		meter.onEffects(Set.of("cold_resistance", "filet_o_fortune"));
		end = mine(meter, end, 100, 13, 13);
		meter.onEffects(Set.of("filet_o_fortune"));
		end = mine(meter, end, 30, 13, 13);
		assertEquals(Map.of("cold_resistance", 100, "filet_o_fortune", 130), meter.stats(0, end).effects());
		meter.onWorldChange();
		end = mine(meter, end, 20, 13, 13);
		assertEquals(Map.of("filet_o_fortune", 20), meter.stats(end - 20 * 13 * 50L, end).effects());
		meter.onWorldChange();
		meter.onEffects(Set.of());
		end = mine(meter, end, 20, 13, 13);
		assertEquals(Map.of(), meter.stats(end - 20 * 13 * 50L, end).effects());
	}

	@Test
	void blocksInBoostAreCountedApart() {
		MiningMeter meter = new MiningMeter();
		long end = mine(meter, 0, 100, 13, 13);
		meter.onEvent(new PickaxeAbility(MiningMeter.BOOST), end);
		end = mine(meter, end, 60, 4, 6);
		meter.onEvent(new AbilityExpired(MiningMeter.BOOST), end);
		end = mine(meter, end, 40, 13, 13);
		MiningStats stats = meter.stats(0, end);
		assertEquals(200, stats.blocks());
		assertEquals(60, stats.boostBlocks());
		assertEquals(60 * 6 * 50L, stats.boostMillis());
	}

	@Test
	void slowerThanTheBreakTimeIsLess() {
		MiningMeter meter = new MiningMeter();
		long end = mine(meter, 0, 200, 13, 20);
		assertEquals(13.0 / 20, Efficiency.of(meter.stats(0, end)), 0.01);
	}

	@Test
	void coldIsTheMeanAtTheMainBlocks() {
		MiningMeter meter = new MiningMeter();
		long now = mine(meter, 0, 10, 13, 13);
		assertNull(meter.stats(0, now).cold());
		meter.onEvent(new ColdChanged(0), now);
		now = mine(meter, now, 20, 13, 13);
		meter.onEvent(new ColdChanged(-30), now);
		meter.onBreak(now, STONE, 1, true, 0);
		now = mine(meter, now, 40, 13, 13);
		MiningStats stats = meter.stats(0, now);
		assertEquals(70, stats.blocks());
		assertEquals(40 * 30 / 60.0, stats.cold());
		meter.onWorldChange();
		now = mine(meter, now, 10, 13, 13);
		assertNull(meter.stats(now - 10 * 650, now).cold());
	}

	@Test
	void setupBeforeTheFirstGemIsNotCounted() {
		MiningMeter meter = new MiningMeter();
		meter.onHit(2_000);
		meter.onBreak(2_000, STONE, 1, true, 0);
		meter.onHit(40_000);
		long end = mine(meter, 40_000, 200, 13, 13);
		MiningStats stats = meter.stats(0, end);
		assertEquals(GEM, stats.block());
		assertEquals(40_000, stats.setupMillis());
		assertEquals(200, stats.blocks());
		assertEquals(1.0, Efficiency.of(stats), 1e-9);
		assertEquals(0, stats.pausedMillis());
	}

	@Test
	void boostTimeCountsAtItsOwnBreakTime() {
		MiningMeter meter = new MiningMeter();
		long now = mine(meter, 0, 100, 13, 13);
		meter.onEvent(new PickaxeAbility("Mining Speed Boost"), now);
		assertTrue(meter.boosting());
		now = mine(meter, now, 100, 4, 4);
		meter.onEvent(new AbilityExpired("Mining Speed Boost"), now);
		assertFalse(meter.boosting());
		now = mine(meter, now, 100, 13, 13);
		MiningStats stats = meter.stats(0, now);
		assertEquals(13.0, stats.ticks());
		assertEquals(4.0, stats.boostTicks());
		assertEquals(100 * 4 * 50, stats.boostMillis());
		assertEquals(1.0, Efficiency.of(stats), 1e-9);
	}

	@Test
	void wastedBoostCostsMoreThanWastedNormalTime() {
		MiningMeter idleInBoost = new MiningMeter();
		long now = mine(idleInBoost, 0, 100, 13, 13);
		idleInBoost.onEvent(new PickaxeAbility("Mining Speed Boost"), now);
		now = mine(idleInBoost, now, 20, 4, 4);
		idleInBoost.onEvent(new AbilityExpired("Mining Speed Boost"), now + 20_000);
		double boostWasted = Efficiency.of(idleInBoost.stats(0, now + 20_000));

		MiningMeter idleOutside = new MiningMeter();
		now = mine(idleOutside, 0, 100, 13, 13);
		idleOutside.onEvent(new PickaxeAbility("Mining Speed Boost"), now);
		now = mine(idleOutside, now, 20, 4, 4);
		idleOutside.onEvent(new AbilityExpired("Mining Speed Boost"), now);
		double normalWasted = Efficiency.of(idleOutside.stats(0, now + 20_000));
		assertTrue(boostWasted < normalWasted, boostWasted + " < " + normalWasted);
	}

	@Test
	void anOtherAbilityIsNotABoost() {
		MiningMeter meter = new MiningMeter();
		meter.onEvent(new PickaxeAbility("Pickobulus"), 0);
		assertFalse(meter.boosting());
	}

	@Test
	void breakTimeIsTheMostCommonCleanOne() {
		MiningMeter meter = new MiningMeter();
		long now = 0;
		int[] ticks = {13, 13, 14, 13, 13, 14, 13, 13, 14, 13, 13, 14, 13, 13, 14, 13, 13};
		for (int t : ticks) {
			now += 13 * 50L;
			meter.onBreak(now, GEM, t, true, 0);
		}
		for (int i = 0; i < 3; i++) {
			now += 13 * 50L;
			meter.onBreak(now, GEM, 5, false, 0);
		}
		assertEquals(13.0, meter.stats(0, now).ticks());
	}

	@Test
	void underTenBreaksUseTheMiddleOne() {
		MiningMeter meter = new MiningMeter();
		meter.onBreak(1_000, GEM, 12, true, 0);
		meter.onBreak(2_000, GEM, 12, false, 0);
		meter.onBreak(3_000, GEM, 20, true, 0);
		assertEquals(12.0, meter.stats(0, 3_000).ticks());
	}

	@Test
	void theFirstBlocksOfALoopDontReadSlow() {
		int[] ticks = {12, 4, 15, 10, 8, 9, 9, 9, 9, 8, 8, 9, 9, 10};
		boolean[] clean = {true, false, false, true, false, false, false, false, true, false, false, false, false, false};
		boolean[] pane = {false, false, false, false, false, false, false, true, true, true, true, true, true, false};
		MiningMeter meter = new MiningMeter();
		long now = 0;
		for (int i = 0; i < ticks.length; i++) {
			now += 9 * MiningMeter.TICK_MILLIS;
			meter.onBreak(now, pane[i] ? GEM + "_pane" : GEM, ticks[i], clean[i], 0);
		}
		assertEquals(9.0, meter.stats(0, now).ticks());
	}

	@Test
	void spreadIsCountedApart() {
		MiningMeter meter = new MiningMeter();
		long now = 0;
		for (int i = 0; i < 150; i++) {
			now += 13 * 50L;
			meter.onBreak(now, GEM, 13, true, i % 10 == 0 ? 1 : 0);
		}
		MiningStats stats = meter.stats(0, now);
		assertEquals(150, stats.blocks());
		assertEquals(15, stats.spread());
		assertEquals(1.0, Efficiency.of(stats), 1e-9);
	}

	@Test
	void spreadIsTheSameGemOnly() {
		assertEquals(1, MiningMeter.spread("green_stained_glass", List.of("green_stained_glass_pane")));
		assertEquals(2, MiningMeter.spread("green_stained_glass_pane", List.of("green_stained_glass", "green_stained_glass_pane", "stone")));
		assertEquals(0, MiningMeter.spread("green_stained_glass", List.of("stone", "ice", "snow")));
		assertEquals(0, MiningMeter.spread("green_stained_glass", List.of("lime_stained_glass", "lime_stained_glass_pane")));
		assertEquals(0, MiningMeter.spread("snow", List.of("snow_block")));
	}

	@Test
	void stoneSpreadIsNotTheShaftsSpread() {
		MiningMeter meter = new MiningMeter();
		long now = 0;
		for (int i = 0; i < 120; i++) {
			now += 11 * 50L;
			meter.onBreak(now, i % 2 == 0 ? "green_stained_glass" : "green_stained_glass_pane", 11, true, i % 6 == 0 ? 1 : 0);
		}
		meter.onBreak(now + 200, STONE, 4, true, MiningMeter.spread(STONE, List.of(STONE, STONE, STONE, STONE, STONE, STONE)));
		MiningStats stats = meter.stats(0, now + 200);
		assertEquals(120, stats.blocks(), "the stone isnt the shafts block");
		assertEquals(20, stats.spread());
	}

	@Test
	void theFirstPaneStartsTheClockToo() {
		MiningMeter meter = new MiningMeter();
		meter.onBreak(30_000, "green_stained_glass_pane", 11, true, 0);
		long now = 30_000;
		for (int i = 0; i < 20; i++) {
			now += 11 * 50L;
			meter.onBreak(now, "green_stained_glass", 11, true, 0);
		}
		MiningStats stats = meter.stats(0, now);
		assertEquals("green_stained_glass", stats.block());
		assertEquals(30_000 - 11 * 50, stats.setupMillis());
		assertEquals(21, stats.blocks());
	}

	@Test
	void theGemsOwnBreakTimeIsSavedApart() {
		MiningMeter meter = new MiningMeter();
		long now = 0;
		for (int i = 0; i < 40; i++) {
			now += 11 * 50L;
			meter.onBreak(now, "green_stained_glass", 11, true, 0);
			if (i % 4 == 0) meter.onBreak(now + 200, STONE, 4, true, 0);
		}
		MiningStats stats = meter.stats(0, now + 200);
		assertEquals(11.0, stats.blockTicks());
		assertEquals(11.0, stats.shownTicks());
		assertEquals(11.0, stats.ticks(), "stone isnt counted since alpha.17");
	}

	@Test
	void instaMinedStoneIsNotTheMainBlock() {
		MiningMeter meter = new MiningMeter();
		long now = 0;
		for (int i = 0; i < 100; i++) {
			now += 11 * 50L;
			meter.onBreak(now, i % 2 == 0 ? "green_stained_glass" : "green_stained_glass_pane", 11, true, 0);
			meter.onBreak(now + 100, STONE, 1, false, 6);
			meter.onBreak(now + 200, STONE, 1, false, 6);
		}
		MiningStats stats = meter.stats(0, now + 200);
		assertEquals("green_stained_glass", stats.block());
		assertEquals(100, stats.blocks());
		assertEquals(0, stats.spread());
		assertEquals(11.0, stats.ticks());
		assertEquals(1.0, Efficiency.of(stats), 0.01);
	}

	@Test
	void pausesOverFiveSecondsAddUp() {
		MiningMeter meter = new MiningMeter();
		long now = mine(meter, 0, 100, 13, 13);
		now = mine(meter, now + 4_000, 50, 13, 13);
		now = mine(meter, now + 12_000, 50, 13, 13);
		MiningStats stats = meter.stats(0, now);
		assertEquals(12_000 + 13 * 50, stats.pausedMillis());
		assertEquals(12_000 + 13 * 50 + 30_000, meter.stats(0, now + 30_000).pausedMillis());
	}

	@Test
	void worldChangeStartsOver() {
		MiningMeter meter = new MiningMeter();
		long now = mine(meter, 0, 100, 13, 13);
		meter.onEvent(new PickaxeAbility("Mining Speed Boost"), now);
		meter.onWorldChange();
		assertFalse(meter.boosting());
		assertNull(meter.stats(now, now + 1_000));
	}

	@Test
	void modeTiesGoToTheShorterTime() {
		assertEquals(12, MiningMeter.mode(List.of(13, 12, 13, 12)));
		assertEquals(4, MiningMeter.mode(List.of(3, 4, 4, 5, 4)));
	}
}
