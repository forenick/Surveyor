package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

import dev.skysurveyor.progression.ProgressionList.Plain;

// what's on an owned item in as few words as fit
final class OwnedNames {
	private OwnedNames() {
	}

	// the item is the first of its parts, a kind like Pets has no item of its own
	static boolean isItem(String name, List<Plain> parts) {
		return !parts.isEmpty() && parts.getFirst().name().equals(name);
	}

	static List<String> of(String name, List<Plain> parts) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		for (Plain p : parts.subList(isItem(name, parts) ? 1 : 0, parts.size())) counts.merge(p.name(), 1, Integer::sum);
		List<String> out = new ArrayList<>();
		counts.forEach((part, count) -> out.add(count == 1 ? part : count + " " + part));
		return out;
	}

	static String line(List<String> names, int room, ToIntFunction<String> width) {
		String all = String.join(", ", names);
		if (width.applyAsInt(all) <= room) return all;
		for (int shown = names.size() - 1; shown > 0; shown--) {
			String some = String.join(", ", names.subList(0, shown)) + ", " + (names.size() - shown) + " more";
			if (width.applyAsInt(some) <= room) return some;
		}
		return names.size() + " more";
	}
}
