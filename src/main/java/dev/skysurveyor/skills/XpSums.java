package dev.skysurveyor.skills;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// xp.jsonl summed by session + shaft. immutable, any thread
public final class XpSums {
	public static final XpSums NONE = new XpSums(Map.of(), Map.of(), 0);

	private final Map<Long, Long> bySession;
	private final Map<Long, Long> byShaft;
	private final long all;

	private XpSums(Map<Long, Long> bySession, Map<Long, Long> byShaft, long all) {
		this.bySession = bySession;
		this.byShaft = byShaft;
		this.all = all;
	}

	public static XpSums of(List<XpGain> lines) {
		if (lines.isEmpty()) return NONE;
		Map<Long, Long> bySession = new HashMap<>();
		Map<Long, Long> byShaft = new HashMap<>();
		long all = 0;
		for (XpGain line : lines) {
			all += line.xp();
			if (line.session() != 0) bySession.merge(line.session(), line.xp(), Long::sum);
			if (line.shaft() != 0) byShaft.merge(line.shaft(), line.xp(), Long::sum);
		}
		return new XpSums(Map.copyOf(bySession), Map.copyOf(byShaft), all);
	}

	// null = none saved, sessions b4 0.32 too
	public Long session(long id) {
		return bySession.get(id);
	}

	// null = none
	public Long sessions(Collection<Long> ids) {
		Long sum = null;
		for (long id : ids) {
			Long xp = bySession.get(id);
			if (xp != null) sum = sum == null ? xp : sum + xp;
		}
		return sum;
	}

	public boolean has(long session) {
		return bySession.containsKey(session);
	}

	// key = the shafts enteredAt, null = none
	public Long shaft(long enteredAt) {
		return byShaft.get(enteredAt);
	}

	public long allTime() {
		return all;
	}
}
