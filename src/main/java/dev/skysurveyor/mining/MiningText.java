package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.skysurveyor.util.Format;

// the shaft details Mining part, § coded. plain java
public final class MiningText {
	// value = "69%", details = the gray lines under it
	public record Lines(String value, List<String> details) {
	}

	private MiningText() {
	}

	public static String percent(double efficiency) {
		return Math.round(efficiency * 100) + "%";
	}

	// null = nothing to show (skipped shaft, old entry)
	public static Lines of(MiningStats stats) {
		Double efficiency = Efficiency.shown(stats);
		if (efficiency == null) return null;
		List<String> details = new ArrayList<>();
		details.add("§8" + Format.number(stats.blocks()) + " blocks of " + Format.number(Math.round(Efficiency.nonstop(stats)))
				+ " at your speed");
		if (stats.spread() > 0) details.add("§8" + Format.number(stats.spread()) + " more from Gemstone Spread");
		if (stats.ticks() != null && stats.boostTicks() != null) {
			details.add("§8" + ticks(stats.ticks()) + " ticks a block, " + ticks(stats.boostTicks()) + " in boost");
		} else if (stats.ticks() != null) {
			details.add("§8" + ticks(stats.ticks()) + " ticks a block");
		} else if (stats.boostTicks() != null) {
			details.add("§8" + ticks(stats.boostTicks()) + " ticks a block in boost");
		}
		if (stats.boostMillis() >= 1000 && stats.millis() > 0) {
			details.add("§8Boost " + Format.duration(stats.boostMillis()) + " (" + Math.round(100.0 * stats.boostMillis() / stats.millis()) + "%)");
		}
		if (stats.setupMillis() >= 1000) details.add("§8Setup " + Format.duration(stats.setupMillis()) + ", not counted");
		if (stats.pausedMillis() >= 1000) details.add("§8Paused " + Format.duration(stats.pausedMillis()));
		return new Lines(percent(efficiency), List.copyOf(details));
	}

	// 13 or 12.4, an average over kinds can land between
	static String ticks(double ticks) {
		return Math.abs(ticks - Math.rint(ticks)) < 0.05 ? String.valueOf((long) Math.rint(ticks)) : String.format(Locale.ROOT, "%.1f", ticks);
	}
}
