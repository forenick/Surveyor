package dev.skysurveyor.debug;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// last events, unmatched chat + errors for /sv debug log. any thread
public final class EventLog {
	// display choice
	public static final int SIZE = 200;

	public enum Kind {
		EVENT, UNMATCHED, ERROR
	}

	public record Line(long at, Kind kind, String text) {
	}

	private final Deque<Line> lines = new ArrayDeque<>();
	private int unmatched;
	private int errors;

	public synchronized void add(long at, Kind kind, String text) {
		lines.addLast(new Line(at, kind, text));
		if (lines.size() > SIZE) lines.removeFirst();
		if (kind == Kind.UNMATCHED) unmatched++;
		if (kind == Kind.ERROR) errors++;
	}

	public synchronized List<Line> lines() {
		return new ArrayList<>(lines);
	}

	// null = none yet
	public synchronized Line last(Kind kind) {
		var it = lines.descendingIterator();
		while (it.hasNext()) {
			Line line = it.next();
			if (line.kind() == kind) return line;
		}
		return null;
	}

	// since start, not just whats still kept
	public synchronized int unmatched() {
		return unmatched;
	}

	public synchronized int errors() {
		return errors;
	}
}
