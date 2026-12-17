package dev.skysurveyor.recorder;

public final class AutoRecordRule {
	public enum Action {
		NONE, START, STOP
	}

	private Long skipped;

	public Action next(boolean on, boolean recording, Long recordingAuto, Long session, boolean inArea) {
		if (recording && recordingAuto == null) return Action.NONE;
		if (recordingAuto != null) return on && recordingAuto.equals(session) ? Action.NONE : Action.STOP;
		if (!on || session == null || !inArea || session.equals(skipped)) return Action.NONE;
		return Action.START;
	}

	public void stoppedByHand(Long session) {
		skipped = session;
	}
}
