package dev.skysurveyor.skills;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// locked: the file loads on the io thread while new lines come in
final class XpSums {
	private final Map<Long, Long> bySession = new HashMap<>();
	private final Map<Long, Long> byShaft = new HashMap<>();
	private long all;

	synchronized void add(List<XpGain> lines) {
		for (XpGain line : lines) {
			all += line.xp();
			if (line.session() != 0) bySession.merge(line.session(), line.xp(), Long::sum);
			if (line.shaft() != 0) byShaft.merge(line.shaft(), line.xp(), Long::sum);
		}
	}

	synchronized Long session(long id) {
		return bySession.get(id);
	}

	synchronized Long shaft(long enteredAt) {
		return byShaft.get(enteredAt);
	}

	synchronized long allTime() {
		return all;
	}
}
