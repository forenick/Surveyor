package dev.skysurveyor.stats;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BacktestTest {
	// the one rule of walk forward: an event never sees itself or anything after it
	@Test
	void everyEventIsPredictedFromTheOnesBefore() {
		List<Integer> events = List.of(10, 11, 12, 13, 14, 15);
		List<Integer> seen = new ArrayList<>();
		Backtest.walkForward(events, 2, (past, next) -> {
			assertEquals(events.subList(0, past.size()), past);
			assertEquals(events.get(past.size()), next);
			seen.add(past.size());
			return 0;
		});
		assertEquals(List.of(2, 3, 4, 5), seen);
	}

	// a model that knows the chance beats one that is too sure about the wrong one, and a flat one sits between
	@Test
	void honestSpreadsScoreBetter() {
		SplittableRandom rng = new SplittableRandom(4);
		List<Boolean> events = new ArrayList<>();
		for (int i = 0; i < 400; i++) events.add(rng.nextDouble() < 0.3);
		Backtest.Score right = Backtest.walkForward(events, 20, (past, next) -> Math.log(next ? 0.3 : 0.7));
		Backtest.Score cocky = Backtest.walkForward(events, 20, (past, next) -> Math.log(next ? 0.05 : 0.95));
		Backtest.Score learned = Backtest.walkForward(events, 20, (past, next) -> {
			long h = past.stream().filter(b -> b).count();
			return Beta.prior(0.5, 4).observe(h, past.size()).logPredictive(next);
		});
		assertTrue(right.mean() > cocky.mean());
		assertTrue(learned.mean() > cocky.mean());
		// learning the chance costs a little vs knowing it, not a lot
		assertEquals(right.mean(), learned.mean(), 0.02);
		Bootstrap.Result gap = Backtest.paired(right, cocky, 0.9, 1);
		assertTrue(gap.interval().low() > 0);
	}

	@Test
	void refusesBadWarmupAndMismatchedScores() {
		assertThrows(IllegalArgumentException.class, () -> Backtest.walkForward(List.of(1, 2), 2, (p, n) -> 0));
		Backtest.Score a = new Backtest.Score(new double[] {1, 2});
		Backtest.Score b = new Backtest.Score(new double[] {1});
		assertThrows(IllegalArgumentException.class, () -> Backtest.paired(a, b, 0.9, 1));
	}
}
