package dev.skysurveyor.effects;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

public final class CakeTimers {
	// saved ids, never rename
	public static final String MINING_FORTUNE = "cake_mining_fortune";
	public static final String COLD_RESISTANCE = "cake_cold_resistance";
	private static final Map<String, String> BY_STAT = Map.of("Mining Fortune", MINING_FORTUNE, "Cold Resistance", COLD_RESISTANCE);
	private static final long HOUR = 3_600_000L;

	private final TextPatterns patterns;
	private final Map<String, Long> ends = new LinkedHashMap<>();
	private int version;

	public CakeTimers(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public int version() {
		return version;
	}

	public void onChat(long now, String legacy) {
		if (legacy == null) return;
		Matcher m = patterns.match("cake.eaten", TextPatterns.clean(legacy).strip());
		if (m == null) return;
		String id = BY_STAT.get(m.group("stat"));
		if (id == null) return;
		ends.put(id, now + Long.parseLong(m.group("hours")) * HOUR);
		version++;
	}

	public void onTab(long now, List<String> tabLines) {
		for (String raw : tabLines) {
			Matcher m = patterns.match("cake.tab", TextPatterns.clean(raw).strip());
			if (m == null) continue;
			if (m.group("inactive") != null) {
				if (!ends.isEmpty()) {
					ends.clear();
					version++;
				}
				return;
			}
			EffectTime time = EffectTime.parse(m.group("time"));
			// one time for all cakes, so it only says something about ours when every cake is on
			if (time == null || !m.group("on").equals(m.group("of"))) return;
			for (String id : BY_STAT.values()) {
				Long end = ends.get(id);
				if (end != null && end > now) continue;
				ends.put(id, now + time.millis());
				version++;
			}
			return;
		}
	}

	public Set<String> running(long now) {
		Set<String> out = new TreeSet<>();
		ends.forEach((id, end) -> {
			if (end > now) out.add(id);
		});
		return out;
	}

	public Map<String, Long> saved() {
		return new LinkedHashMap<>(ends);
	}

	public void restore(Map<String, Long> saved, long now) {
		saved.forEach((id, end) -> {
			if (BY_STAT.containsValue(id) && end != null && end > now && !ends.containsKey(id)) ends.put(id, end);
		});
	}
}
