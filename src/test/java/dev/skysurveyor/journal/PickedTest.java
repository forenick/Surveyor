package dev.skysurveyor.journal;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PickedTest {
	private static final List<String> ROWS = List.of("a", "b", "c", "d", "e");
	private final Picked<String> picked = new Picked<>();

	@Test
	void plainClickIsAClickAndPicksNothing() {
		picked.down("b", false, false, ROWS);
		assertTrue(picked.up());
		assertTrue(picked.isEmpty());
	}

	@Test
	void dragDownAndBackUp() {
		picked.down("b", false, false, ROWS);
		picked.over("d", ROWS);
		assertEquals(Set.of("b", "c", "d"), picked.keys());
		picked.over("a", ROWS);
		assertEquals(Set.of("a", "b"), picked.keys());
		assertFalse(picked.up());
	}

	@Test
	void backOnTheFirstRowStaysADrag() {
		picked.down("b", false, false, ROWS);
		picked.over("c", ROWS);
		picked.over("b", ROWS);
		assertEquals(Set.of("b"), picked.keys());
		assertFalse(picked.up());
	}

	@Test
	void ctrlAddsAndTakesOne() {
		picked.down("a", false, false, ROWS);
		picked.over("b", ROWS);
		picked.up();
		picked.down("d", true, false, ROWS);
		assertFalse(picked.up());
		assertEquals(Set.of("a", "b", "d"), picked.keys());
		picked.down("a", true, false, ROWS);
		picked.up();
		assertEquals(Set.of("b", "d"), picked.keys());
	}

	@Test
	void ctrlDragAddsARange() {
		picked.down("a", true, false, ROWS);
		picked.up();
		picked.down("c", true, false, ROWS);
		picked.over("e", ROWS);
		picked.up();
		assertEquals(Set.of("a", "c", "d", "e"), picked.keys());
	}

	@Test
	void shiftExtendsFromTheAnchor() {
		picked.down("b", true, false, ROWS);
		picked.up();
		picked.down("e", false, true, ROWS);
		assertFalse(picked.up());
		assertEquals(Set.of("b", "c", "d", "e"), picked.keys());
		picked.down("c", false, true, ROWS);
		picked.up();
		assertEquals(Set.of("b", "c"), picked.keys());
	}

	@Test
	void aPlainDragReplacesThePick() {
		picked.pickAll(List.of("a", "b"), false);
		picked.down("d", false, false, ROWS);
		picked.over("e", ROWS);
		picked.up();
		assertEquals(Set.of("d", "e"), picked.keys());
	}

	@Test
	void dayRowsPickTheDayCtrlAdds() {
		picked.pickAll(List.of("a", "b"), false);
		picked.pickAll(List.of("d"), true);
		assertEquals(Set.of("a", "b", "d"), picked.keys());
		picked.pickAll(List.of("e"), false);
		assertEquals(Set.of("e"), picked.keys());
	}

	@Test
	void aSortBetweenPicksUsesTheNewOrder() {
		picked.down("a", true, false, ROWS);
		picked.up();
		List<String> sorted = List.of("e", "a", "d", "b", "c");
		picked.down("d", false, true, sorted);
		picked.up();
		assertEquals(Set.of("a", "d"), picked.keys());
		picked.retain(List.of("a", "b"));
		assertEquals(Set.of("a"), picked.keys());
	}
}
