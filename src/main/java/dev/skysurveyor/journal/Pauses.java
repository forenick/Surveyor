package dev.skysurveyor.journal;

import java.util.function.Consumer;
import java.util.function.LongFunction;

// paused time leaves session time + per hour rates, session stays open (nick, 2026-11-28)
// spawn = on the base camp spawn a while, manual = /sv pause
public final class Pauses {
	public static final String SPAWN = "spawn";
	public static final String MANUAL = "manual";
	// every warp + shaft exit lands here (recs 11-08 to 11-21)
	public static final double SPAWN_X = 0.5;
	public static final double SPAWN_Y = 128;
	public static final double SPAWN_Z = 200.5;
	// display choice
	public static final double SPAWN_RADIUS = 3;
	// display choice. u stood 5 to 10 s after landing a few times (recs)
	public static final long SPAWN_DELAY_MILLIS = 10_000;

	private final LongFunction<Journal.Session> session;
	private final Consumer<BreakEntry> listener;
	private boolean manual;
	// -1 = not there
	private long atSpawnSince = -1;
	// -1 = not paused
	private long pausedSince = -1;
	private String kind;

	public Pauses(LongFunction<Journal.Session> session, Consumer<BreakEntry> listener) {
		this.session = session;
		this.listener = listener;
	}

	public static boolean nearSpawn(double x, double y, double z) {
		double dx = x - SPAWN_X;
		double dz = z - SPAWN_Z;
		return dx * dx + dz * dz <= SPAWN_RADIUS * SPAWN_RADIUS && Math.abs(y - SPAWN_Y) <= SPAWN_RADIUS;
	}

	// atSpawn = setting on, in the mines, near the spot
	public void tick(long now, boolean atSpawn) {
		if (!atSpawn) atSpawnSince = -1;
		else if (atSpawnSince < 0) atSpawnSince = now;
		update(now);
	}

	// true = paused now
	public boolean toggle(long now) {
		manual = !manual;
		update(now);
		return manual;
	}

	public boolean manual() {
		return manual;
	}

	public boolean paused() {
		return pausedSince >= 0;
	}

	// null = none
	public BreakEntry current(long now) {
		if (pausedSince < 0) return null;
		Journal.Session current = session.apply(now);
		if (current == null) return null;
		long from = Math.max(pausedSince, current.id());
		return now > from ? new BreakEntry(BreakEntry.VERSION, current.id(), from, now, kind) : null;
	}

	// open pause saved + manual off, f.e. quit or a new session
	public void stop(long now) {
		manual = false;
		if (pausedSince >= 0) end(now);
	}

	private void update(long now) {
		boolean spawn = atSpawnSince >= 0 && now - atSpawnSince >= SPAWN_DELAY_MILLIS;
		boolean paused = manual || spawn;
		String want = spawn ? SPAWN : MANUAL;
		if (paused && pausedSince < 0) {
			// from landing, the wait only hides the flicker after a shaft
			pausedSince = spawn ? atSpawnSince : now;
			kind = want;
		} else if (paused && !want.equals(kind)) {
			// other kind took over, own entry from here
			end(now);
			pausedSince = now;
			kind = want;
		} else if (!paused && pausedSince >= 0) {
			end(now);
		}
	}

	private void end(long now) {
		BreakEntry ended = current(now);
		if (ended != null) listener.accept(ended);
		pausedSince = -1;
		kind = null;
	}
}
