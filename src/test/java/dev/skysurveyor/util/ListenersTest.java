package dev.skysurveyor.util;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListenersTest {
	@Test
	void runsInTheOrderAdded() {
		List<String> seen = new ArrayList<>();
		Listeners<String> listeners = new Listeners<>("listeners test");
		listeners.add(value -> seen.add("first " + value));
		listeners.add("listeners test named", value -> seen.add("second " + value));
		listeners.each("a");
		assertEquals(List.of("first a", "second a"), seen);
	}

	@Test
	void failingStepCountsUnderItsNameAndTheRestRuns() {
		List<String> seen = new ArrayList<>();
		Listeners<String> listeners = new Listeners<>("listeners test unnamed");
		listeners.add(value -> {
			throw new IllegalStateException("unnamed");
		});
		listeners.add("listeners test step", value -> {
			throw new IllegalStateException("named");
		});
		listeners.add(seen::add);
		listeners.each("a");
		assertEquals(List.of("a"), seen);
		List<String> failed = Guard.failures().stream().map(Guard.Failure::what).toList();
		assertTrue(failed.contains("listeners test unnamed"), failed.toString());
		assertTrue(failed.contains("listeners test step"), failed.toString());
	}
}
