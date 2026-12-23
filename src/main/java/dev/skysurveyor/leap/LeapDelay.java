package dev.skysurveyor.leap;

import java.util.ArrayDeque;
import java.util.Deque;

// how many ticks you keep moving between the click and the leap the server sends back
public final class LeapDelay {
	static final int SAMPLES = 5;

	private final Deque<Integer> samples = new ArrayDeque<>();

	public void add(LeapWatch.Leap leap, int ticks) {
		// with more clicks waiting it's unclear which one the leap answers
		if (!leap.clean() || leap.clicks() != 1 || ticks < 0) return;
		samples.addLast(ticks);
		if (samples.size() > SAMPLES) samples.removeFirst();
	}

	public int ticks() {
		if (samples.isEmpty()) return 0;
		return samples.stream().sorted().toList().get(samples.size() / 2);
	}
}
