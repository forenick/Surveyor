package dev.skysurveyor.skills;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// locked: the file loads on the io thread while new lines come in
final class XpSums {
	private final Map<Long, Long> bySession = new HashMap<>();
	private final Map<Long, Long> byShaft = new HashMap<>();
	private final List<XpGain> lines = new ArrayList<>();
	private long all;
	private long sinceAt = Long.MAX_VALUE;
	private long since;

	synchronized void add(List<XpGain> added) {
		lines.addAll(added);
		for (XpGain line : added) {
			all += line.xp();
			if (line.at() >= sinceAt) since += line.xp();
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

	// asked for the same moment over and over, so its sum is kept
	synchronized long since(long at) {
		if (at != sinceAt) {
			sinceAt = at;
			since = lines.stream().filter(line -> line.at() >= at).mapToLong(XpGain::xp).sum();
		}
		return since;
	}

	synchronized long allTime() {
		return all;
	}
}
