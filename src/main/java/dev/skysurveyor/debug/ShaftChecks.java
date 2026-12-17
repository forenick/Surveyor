package dev.skysurveyor.debug;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.Shaft;

public final class ShaftChecks {
	private ShaftChecks() {
	}

	public static List<String> failed(Shaft shaft) {
		List<String> failed = new ArrayList<>();
		corpseLoots(shaft.corpses(), shaft.loots(), failed);
		return failed;
	}

	static void corpseLoots(List<Corpse> corpses, List<CorpseLoot> loots, List<String> failed) {
		Map<String, int[]> counts = new LinkedHashMap<>();
		for (Corpse corpse : corpses) {
			if (corpse.looted()) counts.computeIfAbsent(corpse.type(), t -> new int[2])[0]++;
		}
		for (CorpseLoot loot : loots) counts.computeIfAbsent(loot.type(), t -> new int[2])[1]++;
		counts.forEach((type, count) -> {
			if (count[0] > count[1] || count[1] > count[0] + 1) {
				failed.add("corpse loots: " + type + " tab list " + count[0] + " looted, chat " + count[1]);
			}
		});
	}
}
