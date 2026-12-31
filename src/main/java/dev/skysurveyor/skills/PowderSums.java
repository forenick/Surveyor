package dev.skysurveyor.skills;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// the powder the journal doesn't have from chat
final class PowderSums {
	private final Map<Long, Powder> bySession = new HashMap<>();
	private final List<PowderGain> lines = new ArrayList<>();
	private long sinceAt = Long.MAX_VALUE;
	private Powder since = Powder.NONE;

	void add(PowderGain line) {
		lines.add(line);
		if (line.at() >= sinceAt) since = since.plus(line.extra());
		if (line.session() != 0) bySession.merge(line.session(), line.extra(), Powder::plus);
	}

	Powder session(long id) {
		return bySession.getOrDefault(id, Powder.NONE);
	}

	// asked for the same moment over and over, so its sum is kept
	Powder since(long at) {
		if (at != sinceAt) {
			sinceAt = at;
			since = lines.stream().filter(line -> line.at() >= at).map(PowderGain::extra).reduce(Powder.NONE, Powder::plus);
		}
		return since;
	}
}
