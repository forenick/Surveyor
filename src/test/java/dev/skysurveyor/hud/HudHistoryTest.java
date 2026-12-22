package dev.skysurveyor.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudHistoryTest {
	@Test
	void undoAndRedo() {
		HudHistory history = new HudHistory("a");
		assertFalse(history.canUndo());
		assertFalse(history.record("a"), "no change, no step");
		assertTrue(history.record("b"));
		history.record("c");
		assertEquals("b", history.undo());
		assertEquals("a", history.undo());
		assertNull(history.undo());
		assertEquals("b", history.redo());
		history.record("d");
		assertFalse(history.canRedo(), "a new change clears redo");
		assertEquals("b", history.undo());
		for (int i = 0; i < HudHistory.LIMIT + 10; i++) history.record("x" + i);
		int steps = 0;
		while (history.undo() != null) steps++;
		assertEquals(HudHistory.LIMIT, steps);
	}
}
