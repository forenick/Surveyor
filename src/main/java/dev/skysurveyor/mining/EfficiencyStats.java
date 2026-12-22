package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.util.Stats;

public final class EfficiencyStats {
	public static final int SLOW_POINTS = 15;

	public record Group(double median, int shafts, Double ticks) {
	}

	public record Type(String type, Group all, Map<String, Group> variants) {
	}

	public record Summary(Group all, List<Type> types) {
		public static final Summary NONE = new Summary(null, List.of());
	}

	private EfficiencyStats() {
	}

	public static Summary of(List<JournalEntry> entries) {
		List<JournalEntry> mined = entries.stream().filter(e -> Efficiency.shown(e.mining()) != null).toList();
		if (mined.isEmpty()) return Summary.NONE;
		Map<String, List<JournalEntry>> byType = new LinkedHashMap<>();
		for (JournalEntry entry : mined) {
			if (entry.shaftType() != null) byType.computeIfAbsent(entry.shaftType(), t -> new ArrayList<>()).add(entry);
		}
		List<Type> types = new ArrayList<>();
		byType.forEach((type, list) -> {
			Map<String, List<JournalEntry>> byVariant = new LinkedHashMap<>();
			for (JournalEntry entry : list) byVariant.computeIfAbsent(String.valueOf(entry.variant()), v -> new ArrayList<>()).add(entry);
			Map<String, Group> variants = new LinkedHashMap<>();
			byVariant.forEach((variant, of) -> variants.put(variant, group(of)));
			types.add(new Type(type, group(list), variants));
		});
		types.sort(Comparator.comparingDouble((Type t) -> -t.all().median()));
		return new Summary(group(mined), List.copyOf(types));
	}

	public static Map<String, Double> usual(List<JournalEntry> entries) {
		Map<String, Double> usual = new HashMap<>();
		for (Type type : of(entries).types()) usual.put(type.type(), type.all().median());
		return usual;
	}

	public static boolean slow(Double efficiency, Double usual) {
		return efficiency != null && usual != null && Math.round(usual * 100) - Math.round(efficiency * 100) >= SLOW_POINTS;
	}

	// median, because one shaft with a long break drags an average down
	private static Group group(List<JournalEntry> entries) {
		List<Double> efficiencies = entries.stream().map(e -> Efficiency.shown(e.mining())).toList();
		List<Double> ticks = entries.stream().map(e -> e.mining().shownTicks()).filter(t -> t != null).toList();
		return new Group(Stats.median(efficiencies), entries.size(), ticks.isEmpty() ? null : Stats.median(ticks));
	}

}
