package dev.skysurveyor.progression;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaybackTest {
	private static final Map<String, Double> FASTER = Map.of("mining_speed", 100.0);
	private static final Map<String, Double> SLOWER = Map.of("mining_speed", -100.0);
	private static final double PRICE = 20_000_000;

	private final Valued.Player player = ProgressionTest.midPlayer();

	@Test
	void gainIsLeavingWithItMinusLeavingNow() {
		double gain = player.after(FASTER).leaving() - player.leaving();
		assertTrue(gain > 0);
		assertEquals(gain, Valued.of(player, FASTER, PRICE).gain(), 1e-6);
	}

	@Test
	void paybackIsThePriceOverTheGain() {
		Valued valued = Valued.of(player, FASTER, PRICE);
		assertEquals(PRICE / valued.gain(), valued.payback(), 1e-9);
		assertEquals(valued.gain() / 20, valued.perMillion(), 1e-6);
	}

	@Test
	void twiceThePriceTakesTwiceAsLong() {
		Valued once = Valued.of(player, FASTER, PRICE);
		Valued twice = Valued.of(player, FASTER, 2 * PRICE);
		assertEquals(2 * once.payback(), twice.payback(), 1e-9);
		assertEquals(once.perMillion() / 2, twice.perMillion(), 1e-6);
	}

	@Test
	void aLossNeverPaysBack() {
		Valued valued = Valued.of(player, SLOWER, PRICE);
		assertTrue(valued.gain() < 0);
		assertNull(valued.payback());
		assertEquals(valued.gain() / 20, valued.perMillion(), 1e-6);
	}

	@Test
	void withoutAPriceThereIsOnlyTheGain() {
		Valued valued = Valued.of(player, FASTER, null);
		assertTrue(valued.gain() > 0);
		assertNull(valued.payback());
		assertNull(valued.perMillion());
	}
}
