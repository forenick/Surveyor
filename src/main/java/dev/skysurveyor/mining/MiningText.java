package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.util.Format;

// the shaft details Mining part, § coded. plain java
public final class MiningText {
	// value = "66%", withSetup = "63%" (null = no setup), tooltip = the rows hover. "" = empty line
	public record Lines(String value, String withSetup, List<String> tooltip) {
	}

	private MiningText() {
	}

	// null = nothing to show (skipped shaft, old entry)
	public static Lines of(MiningStats stats) {
		Double efficiency = Efficiency.shown(stats);
		if (efficiency == null) return null;
		String value = Format.percent(efficiency);
		List<String> tooltip = new ArrayList<>();
		tooltip.add("§fEfficiency " + value);
		tooltip.add("§7Blocks you broke §f" + Format.number(stats.blocks()));
		tooltip.add("§7Nonstop mining would break §f" + Format.number(Math.round(Efficiency.nonstop(stats))));
		tooltip.add("§8Over " + Format.duration(stats.millis()) + ", from your first gem block");
		Double ticks = stats.shownTicks();
		Double boostTicks = stats.boostTicks();
		if (ticks != null || boostTicks != null) {
			String line = "§8At " + ticks(ticks != null ? ticks : boostTicks) + " ticks a block";
			if (boostTicks != null) line += ticks != null ? ", " + ticks(boostTicks) + " in boost" : " in boost";
			tooltip.add(line);
		}
		if (stats.boostMillis() >= 1000 && stats.millis() > 0) {
			tooltip.add("§8Boost " + Format.duration(stats.boostMillis()) + " (" + Format.percent(stats.boostMillis(), stats.millis()) + ")");
		}
		if (stats.pausedMillis() >= 1000) tooltip.add("§8Paused " + Format.duration(stats.pausedMillis()));
		Double withSetup = stats.setupMillis() >= 1000 ? Efficiency.withSetup(stats) : null;
		if (withSetup != null || stats.spread() > 0) {
			tooltip.add("");
			tooltip.add("§7Not counted");
			if (withSetup != null) tooltip.add("§8Setup " + Format.duration(stats.setupMillis()) + ", " + Format.percent(withSetup) + " with it");
			if (stats.spread() > 0) {
				tooltip.add("§8Gemstone Spread " + Format.number(stats.spread()) + (stats.spread() == 1 ? " block, " : " blocks, ")
						+ Format.percent(stats.spread(), stats.blocks()) + " on top");
			}
		}
		return new Lines(value, withSetup == null ? null : Format.percent(withSetup), List.copyOf(tooltip));
	}

	// 13 or 12.4, an average over kinds can land between
	public static String ticks(double ticks) {
		return Math.abs(ticks - Math.rint(ticks)) < 0.05 ? String.valueOf((long) Math.rint(ticks)) : Format.decimal(ticks);
	}
}
