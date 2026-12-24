package dev.skysurveyor.journal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FirstRunHintTest {
	@Test
	void showsOnceInTheMinesWithNoShafts() {
		FirstRunHint hint = new FirstRunHint();
		assertTrue(hint.check(true, true, 0));
		assertFalse(hint.check(true, true, 0));
	}

	@Test
	void notOutsideTheMines() {
		FirstRunHint hint = new FirstRunHint();
		assertFalse(hint.check(false, true, 0));
		assertTrue(hint.check(true, true, 0));
	}

	@Test
	void waitsForTheJournalToLoad() {
		FirstRunHint hint = new FirstRunHint();
		assertFalse(hint.check(true, false, 0));
		assertTrue(hint.check(true, true, 0));
	}

	@Test
	void neverWithShafts() {
		FirstRunHint hint = new FirstRunHint();
		assertFalse(hint.check(true, true, 1));
		assertFalse(hint.check(true, true, 250));
	}

	@Test
	void notAfterTheFirstShaftOfThisRun() {
		FirstRunHint hint = new FirstRunHint();
		assertFalse(hint.check(false, true, 0));
		assertFalse(hint.check(true, true, 1));
	}

	@Test
	void theLogNoticeComesInAnyMiningPlace() {
		FirstRunHint hint = new FirstRunHint();
		assertFalse(hint.checkLog(false, true, 0));
		assertTrue(hint.checkLog(true, true, 0));
		assertFalse(hint.checkLog(true, true, 0), "once");
		assertTrue(hint.check(true, true, 0), "the shaft line still comes in the mines");
		assertFalse(new FirstRunHint().checkLog(true, true, 3), "not for a player with shafts");
		assertFalse(new FirstRunHint().checkLog(true, false, 0), "not before the journal loaded");
	}

	@Test
	void notWhenLoadingFailed() {
		FirstRunHint hint = new FirstRunHint();
		for (int i = 0; i < 5; i++) assertFalse(hint.check(true, false, 0));
	}
}
