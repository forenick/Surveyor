package dev.skysurveyor.hud;

import java.util.ArrayDeque;

// counts on one ping packet per server tick, like SkyHanni does. its numbers too, unconfirmed
public final class TickRate {
	static final long WARMUP_MILLIS = 5_000;
	static final long STALE_MILLIS = 1_000;
	static final int GAPS = 100;
	static final int MIN_GAPS = 20;
	private static final double MAX_TPS = 20;

	private final ArrayDeque<Long> times = new ArrayDeque<>();
	private long since;
	private int lastId;
	private boolean hasId;

	public void reset(long now) {
		times.clear();
		since = now;
		hasId = false;
	}

	public void onPing(int id, long now) {
		if (hasId && id == lastId) return;
		lastId = id;
		hasId = true;
		if (now - since < WARMUP_MILLIS) return;
		times.addLast(now);
		if (times.size() > GAPS + 1) times.removeFirst();
	}

	public Double tps(long now) {
		if (times.size() < MIN_GAPS + 1) return null;
		if (now - times.getLast() > STALE_MILLIS) return 0.0;
		long span = times.getLast() - times.getFirst();
		if (span <= 0) return MAX_TPS;
		return Math.min(MAX_TPS, (times.size() - 1) * 1000.0 / span);
	}
}
