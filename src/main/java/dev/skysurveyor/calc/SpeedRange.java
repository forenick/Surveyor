package dev.skysurveyor.calc;

import java.util.List;

import dev.skysurveyor.util.Stats;

// the mining speeds a tick count allows. high is infinite at the fewest ticks, more speed changes nothing there
record SpeedRange(double low, double high) {
	// how far off an exact tick count can be, a guess
	static final double EXACT_NOISE = 0.25;

	static SpeedRange of(int strength, double ticks, GameData data) {
		double factor = strength * data.value("tick_factor");
		double min = data.value("min_ticks");
		if (data.fractionalTicks()) {
			// a whole count can be an older shaft's, so anything that rounds to it. 10.6 is the time itself
			double slack = Math.abs(ticks - Math.rint(ticks)) < 1e-9 ? 0.5 : EXACT_NOISE;
			double fast = ticks - slack;
			return new SpeedRange(factor / Math.max(min + 0.5, ticks + slack), fast <= min ? Double.POSITIVE_INFINITY : factor / fast);
		}
		double fewest = Math.max(min, Math.floor(ticks));
		double most = Math.max(min, Math.ceil(ticks));
		return new SpeedRange(factor / (most + 0.5), fewest <= min ? Double.POSITIVE_INFINITY : factor / (fewest - 0.5));
	}

	static SpeedRange of(int strength, List<Double> ticks, GameData data) {
		if (data.fractionalTicks() && ticks.size() > 1) {
			List<SpeedRange> each = ticks.stream().map(count -> of(strength, count, data)).toList();
			// one exact count can be off by half a tick, so two shafts have to agree on each end
			double low = each.stream().mapToDouble(SpeedRange::low).sorted().skip(each.size() - 2).findFirst().orElseThrow();
			double high = each.stream().mapToDouble(SpeedRange::high).sorted().skip(1).findFirst().orElseThrow();
			if (low < high) return new SpeedRange(low, high);
		}
		return of(strength, Stats.median(ticks), data);
	}

	static SpeedRange overlap(List<SpeedRange> ranges) {
		if (ranges.isEmpty()) return null;
		double low = 0;
		double high = Double.POSITIVE_INFINITY;
		for (SpeedRange range : ranges) {
			low = Math.max(low, range.low());
			high = Math.min(high, range.high());
		}
		return low < high ? new SpeedRange(low, high) : null;
	}

	boolean touches(SpeedRange other) {
		return other != null && low <= other.high() && other.low() <= high;
	}

	double middle(GameData data) {
		double min = data.value("min_ticks");
		return Double.isInfinite(high) ? low * (min + 0.5) / min : (low + high) / 2;
	}
}
