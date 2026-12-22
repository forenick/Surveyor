package dev.skysurveyor.recorder;

public final class AutoRecordRule {
	public enum Action {
		NONE, START, STOP, ROTATE
	}

	private Long skipped;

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

	public void stoppedByHand(Long session) {
		skipped = session;
	}
}
