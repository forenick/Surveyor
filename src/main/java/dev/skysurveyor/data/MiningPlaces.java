package dev.skysurveyor.data;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.util.Resources;

public final class MiningPlaces {
	private static MiningPlaces defaults;

	private record Rule(String place, String area, List<String> zones) {
	}

	private final List<Rule> rules = new ArrayList<>();

	MiningPlaces(List<String> lines) {
		for (String line : lines) {
			int eq = line.indexOf('=');
			if (eq < 0 || line.strip().startsWith("#")) continue;
			String[] where = line.substring(eq + 1).split(":", 2);
			List<String> zones = where.length < 2 ? List.of() : List.of(where[1].strip().split("\\s*,\\s*"));
			rules.add(new Rule(line.substring(0, eq).strip(), where[0].strip(), zones));
		}
	}

	public static synchronized MiningPlaces defaults() {
		if (defaults == null) {
			List<String> lines = Resources.lines("/skysurveyor/mining_places.txt");
			defaults = new MiningPlaces(lines == null ? List.of() : lines);
		}
		return defaults;
	}

	public String withoutArea() {
		return rules.isEmpty() ? null : rules.getFirst().place();
	}

	// a mining place on an island without shafts. null = none, or the island the shaft journal covers
	public String elsewhere(String area, String zone) {
		// the first place in the file is the one with shafts
		for (Rule rule : rules) {
			if (rule.area().equals(area) && rule.place().equals(withoutArea())) return null;
		}
		return place(area, zone);
	}

	// null = not a mining place
	public String place(String area, String zone) {
		for (Rule rule : rules) {
			if (rule.area().equals(area) && (rule.zones().isEmpty() || zone != null && rule.zones().contains(zone))) return rule.place();
		}
		return null;
	}
}
