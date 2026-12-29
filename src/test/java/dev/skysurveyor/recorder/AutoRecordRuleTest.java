package dev.skysurveyor.recorder;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.recorder.AutoRecordRule.Action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AutoRecordRuleTest {
	@Test
	void startsInSessionInArea() {
		AutoRecordRule rule = new AutoRecordRule();
		assertEquals(Action.START, rule.next(true, false, null, 5L, true, false));
		assertEquals(Action.NONE, rule.next(true, false, null, 5L, false, false), "warp through w/o area");
		assertEquals(Action.NONE, rule.next(true, false, null, null, true, false), "no session yet");
		assertEquals(Action.NONE, rule.next(false, false, null, 5L, true, false), "setting off");
	}

	@Test
	void keepsGoingOutsideAreaUntilSessionEnds() {
		AutoRecordRule rule = new AutoRecordRule();
		assertEquals(Action.NONE, rule.next(true, true, 5L, 5L, false, false));
		assertEquals(Action.STOP, rule.next(true, true, 5L, null, false, false), "session ended");
		assertEquals(Action.STOP, rule.next(true, true, 5L, 6L, true, false), "new session, new file");
		assertEquals(Action.STOP, rule.next(false, true, 5L, 5L, true, false), "turned off");
	}

	@Test
	void neverTouchesManual() {
		AutoRecordRule rule = new AutoRecordRule();
		assertEquals(Action.NONE, rule.next(true, true, null, 5L, true, false));
		assertEquals(Action.NONE, rule.next(true, true, null, null, false, false));
	}

	@Test
	void stoppedByHandWaitsForNextSession() {
		AutoRecordRule rule = new AutoRecordRule();
		rule.stoppedByHand(5L);
		assertEquals(Action.NONE, rule.next(true, false, null, 5L, true, false));
		assertEquals(Action.START, rule.next(true, false, null, 6L, true, false));
	}

	@Test
	void miningWithoutASessionIsOneRunUntilTheGap() {
		AutoRecordRule rule = new AutoRecordRule();
		assertNull(rule.session(null, 1_000, 900_000), "no session, nothing mined");
		rule.mined(1_000, 900_000);
		rule.mined(600_000, 900_000);
		assertEquals(1_000L, rule.session(null, 1_500_000, 900_000));
		assertNull(rule.session(null, 1_500_001, 900_000), "the gap passed");
		rule.mined(1_600_000, 900_000);
		assertEquals(1_600_000L, rule.session(null, 1_600_000, 900_000), "a new run, a new log");
		assertEquals(Action.START, rule.next(true, false, null, rule.session(null, 1_600_000, 900_000), true, false));
	}

	@Test
	void aJournalSessionEndsTheRun() {
		AutoRecordRule rule = new AutoRecordRule();
		rule.mined(1_000, 900_000);
		assertEquals(5L, rule.session(5L, 2_000, 900_000));
		assertNull(rule.session(null, 3_000, 900_000), "/sv session end must not start a log from the older run");
		rule.mined(4_000, 900_000);
		assertEquals(4_000L, rule.session(null, 5_000, 900_000));
	}

	@Test
	void switchingLogsSwapsTheFileAtOnce() {
		AutoRecordRule rule = new AutoRecordRule();
		assertEquals(Action.ROTATE, rule.next(true, true, 5L, 5L, true, true));
		assertEquals(Action.ROTATE, rule.next(true, true, 5L, 5L, false, true), "outside the area it kept going too");
		assertEquals(Action.NONE, rule.next(true, true, null, 5L, true, true), "by hand stays");
		assertEquals(Action.STOP, rule.next(false, true, 5L, 5L, true, true), "Auto-log off");
		assertEquals(Action.STOP, rule.next(true, true, 5L, null, true, true), "session ended");
	}
}
