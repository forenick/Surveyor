package dev.skysurveyor.coleweight;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.skills.Powder;
import dev.skysurveyor.util.Resources;

// Coleweight = every amount divided by its own cost, added up
public final class Weights {
	private static final List<String> LINES = Resources.lines("/skysurveyor/coleweight.txt");
	private static final String XP = "Mining Experience";
	private static final String GEMS = "Gemstone";

	private final double perXp;
	private final double perMithrilPowder;
	private final double perGemstonePowder;
	private final double perGlacitePowder;
	private final double perRough;
	private final Map<String, Double> perItem = new HashMap<>();

	Weights(Map<String, Double> newer) {
		Map<String, Double> costs = new HashMap<>();
		Map<String, String> items = new HashMap<>();
		for (String line : LINES) {
			int eq = line.indexOf('=');
			if (eq < 0 || line.startsWith("#")) continue;
			String name = line.substring(0, eq).strip();
			String[] parts = line.substring(eq + 1).split(",");
			costs.put(name, Double.valueOf(parts[0].strip()));
			if (parts.length > 1) items.put(name, parts[1].strip());
		}
		costs.putAll(newer);
		costs.forEach((name, cost) -> addItem(items.getOrDefault(name, name), 1 / cost));
		perXp = 1 / costs.get(XP);
		perMithrilPowder = 1 / costs.get("Mithril Powder");
		perGemstonePowder = 1 / costs.get("Gemstone Powder");
		perGlacitePowder = 1 / costs.get("Glacite Powder");
		perRough = 1 / costs.get(GEMS);
	}

	// an enchanted one without a step on the ladder counts for nothing: its raw ones are in the entry too
	// a Refined one neither, Hypixel's collections leave out those from corpses
	private void addItem(String item, double weight) {
		perItem.put(item, weight);
		Ladder.Step step = Ladder.compactsInto(item);
		if (step != null) perItem.put(step.into(), weight * step.per());
	}

	// corpse loot goes to the collections like what you mine
	public double shaft(JournalEntry entry) {
		double weight = JournalStats.powder(entry) * perGlacitePowder;
		if (entry.gems() != null) weight += entry.gems().fineEquivalent() * GemYield.countPerFine("Rough") * perRough;
		if (entry.metal() != null) weight += entry.metal().in(MetalYield.RAW) * each(entry.metal().metal());
		if (entry.otherDrops() != null) weight += items(entry.otherDrops());
		for (CorpseLoot loot : entry.loots()) {
			for (ItemCount item : loot.items()) weight += each(item.item()) * item.count();
		}
		return weight;
	}

	public double outside(MiningEntry entry) {
		return items(entry.items());
	}

	public double powder(Powder powder) {
		return powder.mithril() * perMithrilPowder + powder.gemstone() * perGemstonePowder + powder.glacite() * perGlacitePowder;
	}

	public double xp(long xp) {
		return xp * perXp;
	}

	private double items(Map<String, Long> items) {
		double weight = 0;
		for (Map.Entry<String, Long> item : items.entrySet()) weight += each(item.getKey()) * item.getValue();
		return weight;
	}

	private double each(String item) {
		Double weight = perItem.get(item);
		if (weight != null) return weight;
		Matcher gem = TextPatterns.defaults().match("gem.any_tier", item);
		Integer tier = gem == null ? null : Ladder.gem().tier(item, gem.group("gem"));
		return tier == null ? 0 : Ladder.gem().base(tier) * perRough;
	}

	public double session(List<JournalEntry> shafts, List<MiningEntry> outside) {
		return since(Long.MIN_VALUE, shafts, outside);
	}

	public double since(long at, List<JournalEntry> shafts, List<MiningEntry> outside) {
		double weight = 0;
		for (JournalEntry shaft : shafts) {
			double share = after(at, shaft.enteredAt(), shaft.endedAt());
			if (share > 0) weight += shaft(shaft) * share;
		}
		for (MiningEntry mined : outside) weight += mined.at() >= at ? outside(mined) : 0;
		return weight;
	}

	// a shaft that was going on counts for the part of its time after it, when each gem came isn't saved
	static double after(long at, long start, long end) {
		if (at <= start) return 1;
		return at >= end ? 0 : (double) (end - at) / (end - start);
	}
}
