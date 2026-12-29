package dev.skysurveyor.performance;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.performance.FarStands.Stand;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FarStandsTest {
	private final FarStands stands = new FarStands();

	private static Stand prop(double x) {
		return new Stand(1, x, 120, 225, true, false, false);
	}

	private boolean isProp(Stand stand) {
		stands.onScan(List.of(stand));
		stands.onScan(List.of(stand));
		return stands.isProp(stand);
	}

	@Test
	void aStillInvisibleStandIsDecoration() {
		stands.onScan(List.of(prop(20)));
		assertFalse(stands.isProp(prop(20)), "not on the first look, a pet stands still too when it comes in");
		stands.onScan(List.of(prop(20)));
		assertTrue(stands.isProp(prop(20)));
	}

	@Test
	void neverAVisibleNamedOrArmoredStand() {
		assertFalse(isProp(new Stand(2, 20, 120, 225, false, false, false)), "visible");
		assertFalse(isProp(new Stand(3, 20, 120, 225, true, true, false)), "named");
		assertFalse(isProp(new Stand(4, 20, 120, 225, true, false, true)), "armored, like a corpse");
	}

	@Test
	void whatEverMovedStays() {
		stands.onScan(List.of(prop(20)));
		stands.onScan(List.of(prop(20.5)));
		stands.onScan(List.of(prop(20)));
		stands.onScan(List.of(prop(20)));
		assertFalse(stands.isProp(prop(20)));
	}

	@Test
	void aChangeBetweenScansCountsAtOnce() {
		assertTrue(isProp(prop(20)));
		assertFalse(stands.isProp(new Stand(1, 20, 120, 225, true, false, true)), "put armor on");
		assertFalse(stands.isProp(prop(21)), "moved");
		assertFalse(stands.isProp(prop(20)), "came back, a prop never moves");
		stands.onScan(List.of(prop(20)));
		assertFalse(stands.isProp(prop(20)));
	}

	@Test
	void onlyInBaseCamp() {
		assertFalse(isProp(new Stand(5, 20, 120, 380, true, false, false)), "the lake");
		assertFalse(isProp(new Stand(6, 20, 200, 225, true, false, false)), "the mines above");
	}

	@Test
	void aNameThatComesLaterCounts() {
		assertTrue(isProp(prop(20)));
		stands.onScan(List.of(new Stand(1, 20, 120, 225, true, true, false)));
		assertFalse(stands.isProp(prop(20)));
	}

	@Test
	void anotherServerStartsOver() {
		assertTrue(isProp(prop(20)));
		stands.clear();
		assertFalse(stands.isProp(prop(20)));
	}
}
