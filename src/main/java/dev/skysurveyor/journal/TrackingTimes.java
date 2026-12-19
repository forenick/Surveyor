package dev.skysurveyor.journal;

public record TrackingTimes(long pauseMillis, long breakMillis, long sessionGapMillis) {
	public static final TrackingTimes DEFAULTS = new TrackingTimes(Pauses.SPAWN_DELAY_MILLIS, Breaks.BREAK_MILLIS, Journal.SESSION_GAP_MILLIS);
}
