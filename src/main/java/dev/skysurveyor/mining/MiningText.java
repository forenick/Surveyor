package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.util.Format;

// the shaft details Mining part, § coded. plain java
public final class MiningText {
	// value = "69%", details = the gray lines under it
	public record Lines(String value, List<String> details) {
	}

	private MiningText() {
	}

	// null = nothing to show (skipped shaft, old entry)
	public static Lines of(MiningStats stats) {
		Double efficiency = Efficiency.shown(stats);
		if (efficiency == null) return null;
		List<String> details = new ArrayList<>();
		details.add("§8" + Format.number(stats.blocks()) + " blocks of " + Format.number(Math.round(Efficiency.nonstop(stats)))
				+ " at your speed");
		if (stats.spread() > 0) details.add("§8" + Format.number(stats.spread()) + " more from Gemstone Spread");
		Double ticks = stats.shownTicks();
		Double boostTicks = stats.boostTicks();
		if (ticks != null || boostTicks != null) {
			String line = "§8" + ticks(ticks != null ? ticks : boostTicks) + " ticks a block";
			if (boostTicks != null) line += ticks != null ? ", " + ticks(boostTicks) + " in boost" : " in boost";
			details.add(line);
		}
		if (stats.boostMillis() >= 1000 && stats.millis() > 0) {
			details.add("§8Boost " + Format.duration(stats.boostMillis()) + " (" + Format.percent(stats.boostMillis(), stats.millis()) + ")");
		}
		if (stats.setupMillis() >= 1000) details.add("§8Setup " + Format.duration(stats.setupMillis()) + ", not counted");
		if (stats.pausedMillis() >= 1000) details.add("§8Paused " + Format.duration(stats.pausedMillis()));
		return new Lines(Format.percent(efficiency), List.copyOf(details));
	}

	// 13 or 12.4, an average over kinds can land between
	public static String ticks(double ticks) {
		return Math.abs(ticks - Math.rint(ticks)) < 0.05 ? String.valueOf((long) Math.rint(ticks)) : Format.decimal(ticks);
	}
}
