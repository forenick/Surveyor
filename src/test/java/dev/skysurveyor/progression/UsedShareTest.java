package dev.skysurveyor.progression;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.TunnelNumbers.Shaft;
import dev.skysurveyor.money.ConsumableUse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsedShareTest {
	private static final long MIN = 60_000;
	private static final Map<String, Double> MINUTES = Map.of("cold_resistance", 51.2, "filet_o_fortune", 60.0);
	private static final String POTION = "cold_resistance";

	private static ConsumableUse use(long at, String id) {
		return new ConsumableUse(at, id, null, 1, null);
	}

	@Test
	void savedBlocksPerShaft() {
		List<Shaft> shafts = List.of(new Shaft(0, 10 * MIN, 1_000, Map.of(POTION, 900)), new Shaft(20 * MIN, 30 * MIN, 1_000, Map.of()));
		Map<String, Double> shares = UsedShare.of(shafts, List.of(), MINUTES);
		assertEquals(0.45, shares.get(POTION), 1e-12);
		assertEquals(0.0, shares.get("filet_o_fortune"));
	}

	@Test
	void olderShaftsGoByTheUsesFile() {
		long used = 100 * MIN;
		List<ConsumableUse> uses = List.of(use(used, POTION));
		assertEquals(1.0, UsedShare.of(List.of(new Shaft(used + MIN, used + 15 * MIN, 1_200, null)), uses, MINUTES).get(POTION), 1e-12);
		Shaft half = new Shaft(used + 41 * MIN + 12_000, used + 61 * MIN + 12_000, 1_000, null);
		assertEquals(0.5, UsedShare.of(List.of(half), uses, MINUTES).get(POTION), 1e-9);
		assertEquals(0.0, UsedShare.of(List.of(half), uses, MINUTES).get("filet_o_fortune"));
		List<ConsumableUse> two = List.of(use(used, POTION), use(used + 45 * MIN, POTION));
		assertEquals(1.0, UsedShare.of(List.of(half), two, MINUTES).get(POTION), 1e-9);
		assertEquals(0.0, UsedShare.of(List.of(new Shaft(used + MIN, used + 15 * MIN, 1_200, Map.of())), uses, MINUTES).get(POTION));
	}

	@Test
	void unknownShaftsAreLeftOut() {
		Shaft old = new Shaft(0, 10 * MIN, 1_000, null);
		assertTrue(UsedShare.of(List.of(old), List.of(), MINUTES).isEmpty());
		assertTrue(UsedShare.of(List.of(old), List.of(use(50 * MIN, POTION)), MINUTES).isEmpty());
		assertTrue(UsedShare.of(List.of(), List.of(), MINUTES).isEmpty());
		Map<String, Double> shares = UsedShare.of(List.of(old, new Shaft(20 * MIN, 30 * MIN, 500, Map.of(POTION, 500))), List.of(), MINUTES);
		assertEquals(1.0, shares.get(POTION));
		assertFalse(shares.containsKey("pristine_potato"));
	}
}
