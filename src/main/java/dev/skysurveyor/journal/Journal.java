package dev.skysurveyor.journal;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.PortalSpawned;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.TextPatterns;

public final class Journal {
	public static final long SESSION_GAP_MILLIS = 15 * 60_000L;

	// our pick, just over the Pickobulus cooldown. also how long a found portal can wait
	public static final long PAUSE_MILLIS = 40_000L;

	// a guess: mining while a found portal waits leaves up to 800, more means you searched before the timer ran
	static final long LATE_PITY = 1_000;

	public record Session(long id, int shafts, int timedSpawns, long searchMillis) {
		public Long averageSearchMillis() {
			return timedSpawns == 0 ? null : searchMillis / timedSpawns;
		}

		Session add(JournalEntry entry) {
			Long search = entry.searchMillis();
			return new Session(id, shafts + 1, timedSpawns + (search == null ? 0 : 1),
					searchMillis + (search == null ? 0 : search));
		}
	}

	private final TextPatterns patterns;
	private final MiningClock clock;
	private final Consumer<JournalEntry> listener;
	private final LongSupplier sessionGap;
	private Session session;
	private long lastActivity;
	private boolean searching;
	private long searchMillis;
	private long lastMiningAt;
	private boolean warped; // the time around a warp isn't searching
	private long portalFoundAt = -1;
	private Long timedSearch;
	private long pity = -1; // -1 = not in the tab list
	private boolean lateStart;

	public Journal(TextPatterns patterns, BooleanSupplier inMiningArea, Consumer<JournalEntry> listener, LongSupplier sessionGap) {
		this.patterns = patterns;
		this.clock = new MiningClock(MiningClock.Scope.MINES_OR_SHAFT, inMiningArea);
		this.listener = listener;
		this.sessionGap = sessionGap;
	}

	public Session session() {
		return session;
	}

	public long lastActivity() {
		return lastActivity;
	}

	public Session activeSession(long now) {
		return session == null || now - lastActivity > sessionGap.getAsLong() ? null : session;
	}

	public void resume(List<JournalEntry> entries) {
		if (entries.isEmpty() || session != null) return;
		JournalEntry last = entries.getLast();
		Session resumed = new Session(last.sessionId(), 0, 0, 0);
		for (JournalEntry entry : entries) {
			if (entry.sessionId() == last.sessionId()) resumed = resumed.add(entry);
		}
		session = resumed;
		lastActivity = last.endedAt();
	}

	public void keepAlive(long now) {
		if (activeSession(now) != null) lastActivity = now;
	}

	public void resumeActivity(long sessionId, long at) {
		if (session != null && session.id() == sessionId && at > lastActivity) lastActivity = at;
	}

	public boolean searchRunning() {
		return searching;
	}

	public boolean inShaft() {
		return clock.inShaft();
	}

	public Long spawnTimerMillis(long now) {
		if (activeSession(now) == null) return null;
		if (searching) return searchMillis + Math.max(0, gap(now));
		return timedSearch;
	}

	public void onBlockHit(long now) {
		if (clock.onBlockHit(now)) mining(now);
	}

	public void onEvent(ShaftEvent event, long now) {
		if (clock.onEvent(event, now)) mining(now);
		switch (event) {
			case PortalSpawned spawned when spawned.foundByYou() -> {
				touch(now);
				timedSearch = searching && !lateStart ? searchMillis + gap(now) : null;
				searching = false;
				portalFoundAt = now;
			}
			case ShaftEntered entered -> {
				touch(now);
				searching = false;
				portalFoundAt = -1;
			}
			case ShaftLeft left -> {
				touch(now);
				JournalEntry entry = JournalEntry.of(left.shaft(), session.id(), timedSearch, patterns);
				timedSearch = null;
				session = session.add(entry);
				listener.accept(entry);
			}
			default -> {
			}
		}
	}

	public void onPity(long value) {
		pity = value;
	}

	public void onWorldChange(long now) {
		pity = -1;
		if (!searching || warped) return;
		searchMillis += gap(now);
		warped = true;
	}

	public void newSession(long now) {
		session = new Session(now, 0, 0, 0);
		lastActivity = now;
		searching = false;
		portalFoundAt = -1;
		timedSearch = null;
	}

	public Session endSession(long now) {
		Session ended = activeSession(now);
		if (ended == null) return null;
		session = null;
		searching = false;
		portalFoundAt = -1;
		timedSearch = null;
		return ended;
	}

	private void mining(long now) {
		touch(now);
		if (!clock.inMines()) return;
		if (portalFoundAt >= 0 && now - portalFoundAt <= PAUSE_MILLIS) return;
		if (searching) {
			searchMillis += gap(now);
		} else {
			searching = true;
			// pity carries on over a break or a restart, the timer starts at 0
			// after a portal you didn't enter, that search and the wait would count for the next shaft too
			lateStart = pity >= LATE_PITY || portalFoundAt >= 0;
			searchMillis = 0;
			timedSearch = null;
		}
		lastMiningAt = now;
		warped = false;
	}

	private long gap(long now) {
		return warped ? 0 : Math.min(now - lastMiningAt, PAUSE_MILLIS);
	}

	private void touch(long now) {
		if (session == null || now - lastActivity > sessionGap.getAsLong()) {
			newSession(now);
		} else {
			lastActivity = now;
		}
	}
}
