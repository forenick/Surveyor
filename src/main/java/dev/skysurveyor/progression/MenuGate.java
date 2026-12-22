package dev.skysurveyor.progression;

public final class MenuGate {
	static final long GAP_MILLIS = 1500;

	public enum No {
		NOT_CONFIRMED,
		NO_READER,
		OFF_SKYBLOCK,
		CONTAINER_OPEN,
		TOO_SOON
	}

	private long last = Long.MIN_VALUE;

	// null = may send, and it counts as sent: a double click sends once
	public No check(Menu menu, boolean skyblock, boolean containerOpen, long now) {
		if (!menu.confirmed) return No.NOT_CONFIRMED;
		if (!menu.read) return No.NO_READER;
		if (!skyblock) return No.OFF_SKYBLOCK;
		if (containerOpen) return No.CONTAINER_OPEN;
		if (last != Long.MIN_VALUE && now - last < GAP_MILLIS) return No.TOO_SOON;
		last = now;
		return null;
	}
}
