package dev.skysurveyor.calc;

import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;

// you open them in shafts you skip too, so what a key makes is in the loop, like Lapis loot, and one shaft beats
// another only by how many corpses it has. worth = loot minus key, null = only Lapis opened
public record MetalCorpses(double loot, Double worth, int least) {
	public static final MetalCorpses NONE = new MetalCorpses(0, null, 0);

	static MetalCorpses of(double loot, Map<String, Double> keyCosts, GameData data) {
		double sum = 0;
		for (CorpseType type : CorpseType.KEY_LOOT) {
			Double key = keyCosts.get(type.label());
			if (key == null) return NONE;
			sum += loot - key;
		}
		// Umber and Tungsten corpses are as common, so the plain average
		return new MetalCorpses(loot, sum / CorpseType.KEY_LOOT.size(), (int) data.value("corpses_base"));
	}

	public boolean opened() {
		return worth != null;
	}

	public int count(List<Corpse> corpses) {
		long count = corpses.stream().map(corpse -> CorpseType.of(corpse.type()))
				.filter(type -> type == CorpseType.LAPIS || opened() && type != null && CorpseType.KEY_LOOT.contains(type)).count();
		return (int) Math.min(ShaftModel.MAX_CORPSES, count);
	}
}
