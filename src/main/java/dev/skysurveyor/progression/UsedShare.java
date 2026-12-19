package dev.skysurveyor.progression;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.calc.TunnelNumbers;
import dev.skysurveyor.money.ConsumableUse;

public final class UsedShare {
	private UsedShare() {
	}

	public static Map<String, Double> of(List<TunnelNumbers.Shaft> shafts, List<ConsumableUse> uses, Map<String, Double> minutes) {
		long logFrom = Long.MAX_VALUE;
		for (ConsumableUse use : uses) logFrom = Math.min(logFrom, use.at());
		Map<String, Double> out = new LinkedHashMap<>();
		for (Map.Entry<String, Double> e : minutes.entrySet()) {
			String id = e.getKey();
			long lasts = Math.round(e.getValue() * 60_000);
			double on = 0;
			long known = 0;
			for (TunnelNumbers.Shaft shaft : shafts) {
				if (shaft.blocks() <= 0) continue;
				if (shaft.effects() != null) {
					on += Math.min(shaft.blocks(), shaft.effects().getOrDefault(id, 0));
				} else if (shaft.from() >= logFrom && shaft.to() > shaft.from()) {
					on += shaft.blocks() * (double) covered(shaft, uses, id, lasts) / (shaft.to() - shaft.from());
				} else {
					continue;
				}
				known += shaft.blocks();
			}
			if (known > 0) out.put(id, Math.clamp(on / known, 0, 1));
		}
		return out;
	}

	private static long covered(TunnelNumbers.Shaft shaft, List<ConsumableUse> uses, String id, long lasts) {
		long covered = 0;
		long until = shaft.from();
		for (ConsumableUse use : uses.stream().filter(u -> id.equals(u.id())).sorted((a, b) -> Long.compare(a.at(), b.at())).toList()) {
			long from = Math.max(use.at(), until);
			long to = Math.min(use.at() + lasts, shaft.to());
			if (to <= from) continue;
			covered += to - from;
			until = to;
		}
		return covered;
	}
}
