package dev.skysurveyor.recorder;

public final class AutoRecordRule {
	public enum Action {
		NONE, START, STOP, ROTATE
	}

	private Long skipped;
	private long runId = -1;
	private long runAt;

	// recordingAuto null = a recording started by hand, never touched
	public Action next(boolean on, boolean recording, Long recordingAuto, Long session, boolean inArea, boolean switched) {
		if (recording && recordingAuto == null) return Action.NONE;
		if (recordingAuto != null) {
			if (!on || !recordingAuto.equals(session)) return Action.STOP;
			return switched ? Action.ROTATE : Action.NONE;
		}
		if (!on || session == null || !inArea || session.equals(skipped)) return Action.NONE;
		return Action.START;
	}

	// mining with no journal session still gets one log per run, so the run needs an id of its own
	public void mined(long now, long gap) {
		if (runId < 0 || now - runAt > gap) runId = now;
		runAt = now;
	}

	public Long run(long now, long gap) {
		return runId >= 0 && now - runAt <= gap ? runId : null;
	}

	public void stoppedByHand(Long session) {
		skipped = session;
	}
}
