package dev.skysurveyor.calc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.journal.JournalEntry;

// byGem: portals per gem they spawned on, and how many of those shafts were that gem
record Portals(Map<String, int[]> byGem, int total) {
	static Portals of(List<JournalEntry> entries, GameData data) {
		Map<String, int[]> byGem = new HashMap<>();
		int total = 0;
		for (JournalEntry entry : entries) {
			GameData.Gem gem = data.gemOfBlock(entry.spawnBlock());
			if (gem == null) continue;
			total++;
			int[] counts = byGem.computeIfAbsent(gem.code(), code -> new int[2]);
			counts[0]++;
			if (gem.code().equals(entry.shaftType())) counts[1]++;
		}
		return new Portals(byGem, total);
	}

	boolean enough() {
		return total >= Learner.MIN_SHAFTS;
	}

	String most(GameData data) {
		String best = null;
		for (GameData.Gem gem : data.gems()) {
			int[] counts = byGem.get(gem.code());
			if (counts != null && (best == null || counts[0] > byGem.get(best)[0])) best = gem.code();
		}
		return best;
	}

	// the last block counts the same on every gem, so all portals teach it unless one gem is picked
	int[] own(String gem, boolean every) {
		if (every && enough()) return new int[] {total, byGem.values().stream().mapToInt(counts -> counts[1]).sum()};
		return gem == null ? null : byGem.get(gem);
	}

	Map<String, Double> shares(String picked) {
		if (picked != null || !enough()) return Map.of();
		Map<String, Double> shares = new HashMap<>();
		byGem.forEach((gem, counts) -> shares.put(gem, (double) counts[0] / total));
		return shares;
	}
}
