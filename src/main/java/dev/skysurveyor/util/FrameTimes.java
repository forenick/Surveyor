package dev.skysurveyor.util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

// how long the last minutes of play took per frame, and how much of that was Surveyor. client thread only
public final class FrameTimes {
	public enum Part {
		HUD("HUD"),
		SIDEBAR("sidebar look"),
		WAYPOINTS("waypoints"),
		PLAYERS("names and cosmetics"),
		TICKS("ticks");

		public final String label;

		Part(String label) {
			this.label = label;
		}
	}

	static final int SECONDS = 300;
	static final long SLOW = 50_000_000;
	private static final long SECOND = 1_000_000_000;

	// milliseconds a frame, own is Surveyor's part of it
	public record Average(double frame, double own, Map<Part, Double> parts) {
	}

	private static final class Bucket {
		final long[] own = new long[Part.values().length];
		int frames;
		int slow;
		long nanos;
		long slowest;
		long slowestOwn;
	}

	private final Deque<Bucket> seconds = new ArrayDeque<>();
	private final long[] own = new long[Part.values().length];
	private Long last;

	public void time(Part part, Runnable task) {
		get(part, () -> {
			task.run();
			return null;
		});
	}

	public <T> T get(Part part, Supplier<T> task) {
		long from = System.nanoTime();
		try {
			return task.get();
		} finally {
			add(part, System.nanoTime() - from);
		}
	}

	void add(Part part, long nanos) {
		own[part.ordinal()] += nanos;
	}

	// a frame with a screen open says nothing about playing, so it's left out
	public void frame(long now, boolean playing) {
		if (last != null && playing) count(now - last);
		last = playing ? now : null;
		Arrays.fill(own, 0);
	}

	private void count(long nanos) {
		if (seconds.isEmpty() || seconds.getLast().nanos >= SECOND) {
			seconds.addLast(new Bucket());
			if (seconds.size() > SECONDS) seconds.removeFirst();
		}
		Bucket b = seconds.getLast();
		b.frames++;
		b.nanos += nanos;
		if (nanos >= SLOW) b.slow++;
		b.slowest = Math.max(b.slowest, nanos);
		long mine = 0;
		for (int i = 0; i < own.length; i++) {
			b.own[i] += own[i];
			mine += own[i];
		}
		b.slowestOwn = Math.max(b.slowestOwn, mine);
	}

	// null until something is measured
	public Average average() {
		Bucket all = sum();
		if (all.frames == 0) return null;
		Map<Part, Double> parts = new EnumMap<>(Part.class);
		double mine = 0;
		for (Part part : Part.values()) {
			double millis = all.own[part.ordinal()] / 1e6 / all.frames;
			parts.put(part, millis);
			mine += millis;
		}
		return new Average(all.nanos / 1e6 / all.frames, mine, parts);
	}

	private Bucket sum() {
		Bucket all = new Bucket();
		for (Bucket b : seconds) {
			all.frames += b.frames;
			all.slow += b.slow;
			all.nanos += b.nanos;
			all.slowest = Math.max(all.slowest, b.slowest);
			all.slowestOwn = Math.max(all.slowestOwn, b.slowestOwn);
			for (int i = 0; i < all.own.length; i++) all.own[i] += b.own[i];
		}
		return all;
	}

	public List<String> lines() {
		Bucket all = sum();
		if (all.frames == 0) return List.of("nothing measured yet");
		long mine = 0;
		List<String> parts = new ArrayList<>();
		for (Part part : Part.values()) {
			long nanos = all.own[part.ordinal()];
			mine += nanos;
			parts.add(part.label + " " + millis(nanos / (double) all.frames));
		}
		return List.of("Measured: last " + Math.max(1, Math.round(all.nanos / (double) SECOND)) + " s of play",
				"FPS: " + Math.round(all.frames * (double) SECOND / all.nanos) + " average, slowest frame " + millis(all.slowest) + ", " + all.slow
						+ " over " + SLOW / 1_000_000 + " ms",
				"Surveyor: " + millis(mine / (double) all.frames) + " a frame (" + String.format(Locale.ROOT, "%.1f", 100.0 * mine / all.nanos)
						+ "%), slowest " + millis(all.slowestOwn),
				"Per part: " + String.join(", ", parts));
	}

	private static String millis(double nanos) {
		return String.format(Locale.ROOT, "%.2f ms", nanos / 1_000_000);
	}
}
