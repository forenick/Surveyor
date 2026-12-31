package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.money.ShaftValue.CorpseValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;

// what a shaft's corpses gave and the keys they cost. notCounted = rare loot the player leaves out of the coins
record LootedCorpses(List<CorpseValue> corpses, Map<String, Long> loot, Map<String, Long> notCounted, Map<String, Long> keys, RareDrops rare) {
	// averages null = don't work out what the corpses give on average
	static LootedCorpses of(JournalEntry entry, PriceRules rules, PriceRules averages) {
		boolean countRare = rules.settings().countsRareLoot();
		Map<String, Long> loot = new LinkedHashMap<>();
		Map<String, Long> notCounted = new LinkedHashMap<>();
		Map<String, Long> keys = new LinkedHashMap<>();
		List<CorpseValue> corpses = new ArrayList<>();
		RareDrops rare = null;
		for (int i = 0; i < entry.loots().size(); i++) {
			CorpseLoot corpse = entry.loots().get(i);
			double coins = 0;
			int unpriced = 0;
			List<Line> items = new ArrayList<>();
			for (ItemCount item : corpse.items()) {
				boolean left = !countRare && RareDrops.rare(corpse.type(), item, rules.ids());
				(left ? notCounted : loot).merge(item.item(), item.count(), Long::sum);
				Line line = left ? Line.notCounted(Part.CORPSES, item.item(), item.count()) : ShaftValue.line(rules, Part.CORPSES, item.item(), item.count());
				items.add(line);
				if (line.coins() == null) unpriced++;
				else coins += line.coins();
			}
			String key = entry.keySaved(i) ? null : CorpseType.key(corpse.type());
			Double keyCost = null;
			if (key != null) {
				keys.merge(key, 1L, Long::sum);
				keyCost = rules.key(key);
				if (keyCost == null) unpriced++;
			}
			RareDrops one = averages == null ? null : RareDrops.of(corpse, items, averages);
			corpses.add(new CorpseValue(corpse.type(), coins, keyCost == null ? 0 : -keyCost, unpriced, List.copyOf(items), one));
			if (one != null) rare = one.plus(rare);
		}
		return new LootedCorpses(List.copyOf(corpses), loot, notCounted, keys, rare);
	}
}
