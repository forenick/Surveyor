package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;

// loot minus key per metal corpse opened in a mined shaft, empty with only Lapis opened
// never counted in a skipped shaft: Time per skip has no time for opening them
public record MetalCorpses(Map<String, Double> worth) {
	public static final MetalCorpses NONE = new MetalCorpses(Map.of());
	// Umber and Tungsten corpses are as common
	static final double UMBER_SHARE = 0.5;

	static MetalCorpses of(double loot, Map<String, Double> keyCosts) {
		Map<String, Double> worth = new HashMap<>();
		for (CorpseType type : CorpseType.KEY_LOOT) {
			Double key = keyCosts.get(type.label());
			if (key == null) return NONE;
			worth.put(type.label(), loot - key);
		}
		return new MetalCorpses(Map.copyOf(worth));
	}

	public boolean opened() {
		return !worth.isEmpty();
	}

	public double average() {
		return worth.values().stream().mapToDouble(x -> x).average().orElse(0);
	}

	static List<String> types(int umber, int tungsten) {
		List<String> types = new ArrayList<>(Collections.nCopies(umber, CorpseType.UMBER.label()));
		types.addAll(Collections.nCopies(tungsten, CorpseType.TUNGSTEN.label()));
		return List.copyOf(types);
	}

	double of(Collection<String> types) {
		return types.stream().mapToDouble(worth::get).sum();
	}

	List<String> in(List<Corpse> corpses) {
		return corpses.stream().map(Corpse::type).filter(worth::containsKey).toList();
	}
}
