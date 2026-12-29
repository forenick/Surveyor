package dev.skysurveyor.hud;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

// Hypixel's tab list ping is always 1, so this times its answers to vanilla's own block packets
// an answer can wait for the next server tick, so it can read up to 50 ms high
public final class PingTimer {
	static final int SAMPLES = 10;
	static final long STALE_MILLIS = 60_000;
	private static final int MAX_PENDING = 64;

	private record Sent(int sequence, long time) {
	}

	private final ArrayDeque<Sent> pending = new ArrayDeque<>();
	private final ArrayDeque<Long> samples = new ArrayDeque<>();
	private long lastSample;

	public void reset() {
		pending.clear();
	}

	public void onSent(int sequence, long now) {
		pending.addLast(new Sent(sequence, now));
		if (pending.size() > MAX_PENDING) pending.removeFirst();
	}

	public void onAck(int sequence, long now) {
		while (!pending.isEmpty() && pending.getFirst().sequence() < sequence) pending.removeFirst();
		if (pending.isEmpty() || pending.getFirst().sequence() != sequence) return;
		if (now - lastSample > STALE_MILLIS) samples.clear();
		samples.addLast(now - pending.removeFirst().time());
		if (samples.size() > SAMPLES) samples.removeFirst();
		lastSample = now;
	}

	public Long ping(long now) {
		if (samples.isEmpty() || now - lastSample > STALE_MILLIS) return null;
		List<Long> sorted = new ArrayList<>(samples);
		sorted.sort(null);
		return sorted.get(sorted.size() / 2);
	}
}
