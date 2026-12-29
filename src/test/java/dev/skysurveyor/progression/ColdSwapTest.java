package dev.skysurveyor.progression;

import java.util.Arrays;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColdSwapTest {
	private static final Map<String, Double> LUSTROUS = Map.of("tunnel:mining_fortune", 50.0, "tunnel:fortune_per_cold", -2.0, "tunnel:mining_speed", 75.0);
	private static final Valued.Player PLAYER = ProgressionTest.midPlayer();

	private static double shaftGain(double until) {
		double[] all = PLAYER.shaftColds();
		double[] early = Arrays.stream(all).filter(cold -> cold < until).toArray();
		double share = (double) early.length / all.length;
		double cold = Arrays.stream(early).average().orElse(0);
		return PLAYER.gain(Map.of("shaft:mining_fortune", share * (50 - 2 * cold), "shaft:mining_speed", share * 75));
	}

	@Test
	void theStartOfAShaftCountsToo() {
		Map<String, Double> step = ColdSwap.withShaft(LUSTROUS, PLAYER);
		assertTrue(step.get("shaft:mining_fortune") > 0, step.toString());
		assertTrue(step.get("shaft:mining_speed") > 0 && step.get("shaft:mining_speed") < 75, step.toString());
		assertEquals(50.0, step.get("tunnel:mining_fortune"));
		assertTrue(PLAYER.gain(step) > PLAYER.gain(LUSTROUS));
	}

	@Test
	void swapsWhereItPaysMost() {
		double until = ColdSwap.until(LUSTROUS, PLAYER);
		assertTrue(until > 25, "the speed keeps Lustrous ahead past the 25 Cold where the Fortune ties: " + until);
		double best = shaftGain(until);
		for (double off : new double[] {-20, -10, -5, 5, 10, 20}) assertTrue(best > shaftGain(until + off), until + " against " + (until + off));
	}

	@Test
	void theRowKeepsTheDrillsOwnPoints() {
		Map<String, Double> step = ColdSwap.withShaft(LUSTROUS, PLAYER);
		Valued v = ColdSwap.valued(Upgrades.defaults().get("lustrous_drill"), PLAYER, step, 1e9);
		assertEquals(3, v.parts().size());
		double spent = 0;
		for (Valued.StatPart p : v.parts()) {
			assertEquals(LUSTROUS.get("tunnel:" + p.stat()), p.points(), p.stat());
			if (p.pointPrice() != null) spent += p.pointPrice() * p.points();
		}
		assertEquals(1e9, spent, 1);
		Valued noPrice = ColdSwap.valued(Upgrades.defaults().get("lustrous_drill"), PLAYER, step, null);
		for (Valued.StatPart p : noPrice.parts()) assertNull(p.pointPrice(), p.stat());
	}

	@Test
	void otherRowsShowTheShaftSideFirst() {
		Map<String, Double> slowerInShafts = Map.of("shaft:mining_speed", -15.0, "tunnel:mining_speed", 60.0);
		assertEquals(-15.0, Valued.of(PLAYER, slowerInShafts, null).parts().getFirst().points());
	}

	@Test
	void aLongSetupStartsAtItsOwnCold() {
		YourNumbers n = PLAYER.numbers().withNum(NumberId.FREEZE, num(687.5)).withNum(NumberId.SETUP, num(270));
		StatMap.Context c = StatMap.Context.START.withTunnel(35.0, 5, null, null, null, null, null);
		double[] colds = StatMap.shaftColds(n, c);
		assertEquals(30, colds[0], 0.2);
		assertEquals(35, Arrays.stream(colds).average().orElseThrow(), 1e-9);
	}

	@Test
	void aTrackedAverageUnderTheStartStaysThere() {
		YourNumbers n = PLAYER.numbers().withNum(NumberId.FREEZE, num(687.5)).withNum(NumberId.SETUP, num(270));
		double[] colds = StatMap.shaftColds(n, StatMap.Context.START.withTunnel(20.0, 5, null, null, null, null, null));
		for (double cold : colds) assertEquals(20, cold, 1e-9);
	}

	private static YourNumbers.Num num(double value) {
		return new YourNumbers.Num(value, YourNumbers.Source.START, null, 0, null);
	}

	@Test
	void nothingToSwapWithoutFortunePerCold() {
		Map<String, Double> glacial = Map.of("shaft:mining_fortune", -50.0, "shaft:fortune_per_cold", 2.0, "shaft:mining_speed", -75.0);
		assertNull(ColdSwap.until(glacial, PLAYER));
		assertEquals(glacial, ColdSwap.withShaft(glacial, PLAYER));
	}

	@Test
	void saysTheColdToSwapAt() {
		assertEquals("Assumes you swap drills at 31 Cold", ProgressionText.swap(30.6));
		assertEquals("Assumes you swap drills", ProgressionText.swap(null));
	}
}
