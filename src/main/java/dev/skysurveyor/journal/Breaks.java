package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;

public final class Breaks {
	public static final long BREAK_MILLIS = 2 * 60_000L;
	// every gap over this is saved whole, so a changed break setting also works on saved sessions
	public static final long SAVE_MILLIS = 30_000L;

	private final MiningClock clock;
	private final LongFunction<Journal.Session> session;
	private final Consumer<BreakEntry> listener;
	private final LongSupplier breakAfter;
	private long lastActiveAt = -1;
	private long activeSession = -1;

	public Breaks(BooleanSupplier inMiningArea, LongFunction<Journal.Session> session, Consumer<BreakEntry> listener, LongSupplier breakAfter) {
		this.clock = new MiningClock(MiningClock.Scope.MINES_OR_SHAFT, inMiningArea);
		this.session = session;
		this.listener = listener;
		this.breakAfter = breakAfter;
	}

	public static long counted(List<BreakEntry> breaks, long from, long until, long breakAfter) {
		return within(spans(breaks, from, until, breakAfter), Long.MIN_VALUE, Long.MAX_VALUE);
	}

	public static List<long[]> spans(List<BreakEntry> breaks, long from, long until, long breakAfter) {
		List<long[]> spans = new ArrayList<>();
		for (BreakEntry entry : breaks) {
			if (entry.to() > until) continue;
			long start = Math.max(entry.from(), from) + (entry.paused() ? 0 : breakAfter);
			if (entry.to() > start) spans.add(new long[] {start, entry.to()});
		}
		spans.sort(Comparator.comparingLong(span -> span[0]));
		List<long[]> merged = new ArrayList<>();
		// a pause can sit inside a break, that time comes off once
		long end = Long.MIN_VALUE;
		for (long[] span : spans) {
			long start = Math.max(span[0], end);
			if (span[1] > start) merged.add(new long[] {start, span[1]});
			end = Math.max(end, span[1]);
		}
		return merged;
	}

	public static long within(List<long[]> spans, long from, long to) {
		long total = 0;
		for (long[] span : spans) {
			long start = Math.max(span[0], from);
			long end = Math.min(span[1], to);
			if (end > start) total += end - start;
		}
		return total;
	}

	public static long paused(List<BreakEntry> breaks, long from, long until) {
		return counted(breaks.stream().filter(BreakEntry::paused).toList(), from, until, 0);
	}

	// also counts a pause that goes on past the end, up to there
	public static long pausedWithin(List<BreakEntry> breaks, long from, long to) {
		return within(spans(breaks.stream().filter(BreakEntry::paused).toList(), from, Long.MAX_VALUE, 0), from, to);
	}

	// a break, or a manual pause: its start can be in the spawn timer too, so what's left of the gap isn't known
	public static boolean unclear(List<BreakEntry> breaks, long from, long to) {
		for (BreakEntry entry : breaks) {
			boolean leaveOut = entry.paused() ? Pauses.MANUAL.equals(entry.pause()) : entry.to() - entry.from() > BREAK_MILLIS;
			if (leaveOut && entry.from() < to && entry.to() > from) return true;
		}
		return false;
	}

	public void onBlockHit(long now) {
		if (clock.onBlockHit(now)) mining(now);
	}

	public void onEvent(ShaftEvent event, long now) {
		// save the break first: once the clock is in a shaft, current() returns null
		if (event instanceof ShaftEntered) active(now);
		if (clock.onEvent(event, now)) mining(now);
		if (event instanceof ShaftLeft) mark(now);
	}

	public void resume(long sessionId, long at) {
		if (lastActiveAt >= 0 && (sessionId != activeSession || at <= lastActiveAt)) return;
		activeSession = sessionId;
		lastActiveAt = at;
	}

	public boolean onBreak(long now) {
		BreakEntry current = current(now);
		return current != null && now - current.from() > breakAfter.getAsLong();
	}

	public BreakEntry current(long now) {
		if (clock.inShaft() || lastActiveAt < 0 || now - lastActiveAt <= SAVE_MILLIS) return null;
		Journal.Session current = session.apply(now);
		if (current == null || current.id() != activeSession) return null;
		return new BreakEntry(BreakEntry.VERSION, activeSession, lastActiveAt, now);
	}

	private void mining(long now) {
		if (clock.inShaft()) mark(now);
		else active(now);
	}

	private void active(long now) {
		BreakEntry ended = current(now);
		if (ended != null) listener.accept(ended);
		mark(now);
	}

	private void mark(long now) {
		Journal.Session current = session.apply(now);
		if (current == null) return;
		activeSession = current.id();
		lastActiveAt = now;
	}
}
