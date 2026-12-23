package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartAxisTest {
	@Test
	void spawnPicksTheSmallestStepThatFitsFour() {
		ChartAxis.Scale scale = ChartAxis.scale(47, 3, ChartAxis.SPAWN_STEPS);
		assertEquals(new ChartAxis.Scale(15, 60, 0), scale);
		assertEquals(List.of(0.0, 15.0, 30.0, 45.0, 60.0), scale.ticks());
	}

	@Test
	void negativeCoinsHangBelowZero() {
		ChartAxis.Scale scale = ChartAxis.scale(3_200_000, -1_100_000, ChartAxis.COIN_STEPS);
		assertEquals(new ChartAxis.Scale(2_000_000, 4_000_000, -2_000_000), scale);
		assertEquals(List.of(-2_000_000.0, 0.0, 2_000_000.0, 4_000_000.0), scale.ticks());
		assertTrue(scale.isZero(0));
		assertFalse(scale.isZero(2_000_000));
	}

	@Test
	void allZeroStillHasOneStep() {
		ChartAxis.Scale scale = ChartAxis.scale(0, 0, ChartAxis.COIN_STEPS);
		assertEquals(new ChartAxis.Scale(1, 1, 0), scale);
	}

	@Test
	void hugeValuesUseTheBiggestStep() {
		ChartAxis.Scale scale = ChartAxis.scale(100_000, 0, ChartAxis.SPAWN_STEPS);
		assertEquals(3600, scale.step());
		assertEquals(28 * 3600, scale.top());
	}

	@Test
	void coinStepsAre125() {
		assertEquals(39, ChartAxis.COIN_STEPS.length);
		assertEquals(List.of(1.0, 2.0, 5.0, 10.0, 20.0, 50.0), List.of(ChartAxis.COIN_STEPS[0], ChartAxis.COIN_STEPS[1],
				ChartAxis.COIN_STEPS[2], ChartAxis.COIN_STEPS[3], ChartAxis.COIN_STEPS[4], ChartAxis.COIN_STEPS[5]));
	}

	@Test
	void pixelRows() {
		ChartAxis.Scale scale = new ChartAxis.Scale(15, 60, 0);
		assertEquals(100, scale.y(0, 100, 80));
		assertEquals(20, scale.y(60, 100, 80));
		assertEquals(60, scale.y(30, 100, 80));
		ChartAxis.Scale coins = new ChartAxis.Scale(2, 4, -2);
		assertEquals(70, coins.y(0, 100, 90));
	}

	@Test
	void barsShrinkThenStopAtThree() {
		assertEquals(new ChartAxis.Bars(15, 3, 11), ChartAxis.bars(200, 10));
		assertEquals(new ChartAxis.Bars(24, 6, 6), ChartAxis.bars(200, 2));
		assertEquals(new ChartAxis.Bars(3, 2, 39), ChartAxis.bars(200, 500));
		assertEquals(2, new ChartAxis.Bars(15, 3, 11).x(0));
		assertEquals(38, new ChartAxis.Bars(15, 3, 11).x(2));
	}

	@Test
	void secondsLabels() {
		assertEquals("0", ChartAxis.seconds(0));
		assertEquals("45s", ChartAxis.seconds(45));
		assertEquals("2m", ChartAxis.seconds(120));
		assertEquals("1m 30s", ChartAxis.seconds(90));
	}

	@Test
	void rangeLeavesZeroOut() {
		ChartAxis.Scale scale = ChartAxis.range(19_900_000, 19_220_000, ChartAxis.COIN_STEPS, 4);
		assertEquals(new ChartAxis.Scale(200_000, 20_000_000, 19_200_000), scale);
		assertEquals(5, scale.ticks().size());
		assertEquals(new ChartAxis.Scale(500_000, 20_000_000, 19_000_000), ChartAxis.range(19_900_000, 19_220_000, ChartAxis.COIN_STEPS, 2));
	}

	@Test
	void flatRangeStillHasOneStep() {
		ChartAxis.Scale scale = ChartAxis.range(5_000_000, 5_000_000, ChartAxis.COIN_STEPS, 4);
		assertTrue(scale.bottom() < 5_000_000);
		assertTrue(scale.top() > 5_000_000);
		assertTrue(scale.ticks().size() <= 5);
	}

	@Test
	void coinTicksShowTheirStep() {
		assertEquals("19.2M", ChartAxis.coins(19_200_000, 200_000));
		assertEquals("19.25M", ChartAxis.coins(19_250_000, 50_000));
		assertEquals("20M", ChartAxis.coins(20_000_000, 1_000_000));
		assertEquals("1.5B", ChartAxis.coins(1_500_000_000, 100_000_000));
		assertEquals("0", ChartAxis.coins(0, 1_000_000));
	}

	@Test
	void zoomGoesFromZeroToTheLine() {
		assertEquals(0, ChartAxis.zoomed(6.4e9, 6.3e9, 0));
		assertEquals(6.3e9, ChartAxis.zoomed(6.4e9, 6.3e9, 1), 1);
		double half = ChartAxis.zoomed(6.4e9, 6.3e9, 0.5);
		assertTrue(half > 0 && half < 6.3e9);
		assertEquals(6.4e9 - 6.4e9 / 100, ChartAxis.zoomed(6.4e9, 6.395e9, 1), 1);
	}

	@Test
	void closeEndsJustOverTheHighestBar() {
		ChartAxis.Scale scale = ChartAxis.close(102_900_000, 1_800_000, ChartAxis.COIN_STEPS, 4);
		assertEquals(List.of(0.0, 50_000_000.0, 100_000_000.0), scale.ticks());
		assertTrue(scale.top() > 102_900_000 && scale.top() < 110_000_000);
		assertEquals(List.of(0.0, 60.0, 120.0, 180.0), ChartAxis.close(219, 0, ChartAxis.SPAWN_STEPS, 4).ticks());
	}

	@Test
	void closeKeepsLossesUnderZero() {
		ChartAxis.Scale scale = ChartAxis.close(3_200_000, -1_100_000, ChartAxis.COIN_STEPS, 4);
		assertEquals(List.of(-2_000_000.0, 0.0, 2_000_000.0), scale.ticks());
		assertTrue(scale.top() > 3_200_000);
		assertEquals(new ChartAxis.Scale(1, 1, 0), ChartAxis.close(0, 0, ChartAxis.COIN_STEPS, 4));
		assertEquals(0, ChartAxis.close(-1, -10, ChartAxis.COIN_STEPS, 4).ticks().getLast());
	}

	@Test
	void spreadBarsFillTheWidth() {
		ChartAxis.Bars bars = ChartAxis.spread(550, 23);
		assertTrue(bars.x(0) >= 0 && bars.x(0) < 10);
		assertTrue(bars.x(22) + bars.width() <= 550 && bars.x(22) + bars.width() > 540);
		assertEquals(23, Math.min(23, bars.max()));
	}

	@Test
	void fewSpreadBarsStayNarrow() {
		ChartAxis.Bars one = ChartAxis.spread(550, 1);
		assertEquals(40, one.width());
		assertEquals(255, one.x(0));
	}

	@Test
	void tooManySpreadBarsLeaveOutTheOldest() {
		ChartAxis.Bars bars = ChartAxis.spread(200, 500);
		assertEquals(40, bars.max());
		assertEquals(3, bars.width());
		assertTrue(bars.x(39) + bars.width() <= 200);
	}
}
