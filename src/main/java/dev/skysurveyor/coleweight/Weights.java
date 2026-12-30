package dev.skysurveyor.coleweight;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.util.Resources;

// Coleweight = every amount divided by its own cost, added up
public final class Weights {
	private static final List<String> LINES = Resources.lines("/skysurveyor/coleweight.txt");
	private static final String XP = "Mining Experience";
	private static final String POWDER = "Glacite Powder";
	private static final String GEMS = "Gemstone";

	private final double perXp;
	private final double perPowder;
	private final double perFine;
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
		perPowder = 1 / costs.get(POWDER);
		// unconfirmed: that the Gemstone collection counts a Flawed as 80 Rough and a Fine as 6,400
		perFine = GemYield.countPerFine("Rough") / costs.get(GEMS);
	}

	// an enchanted one without a step on the ladder counts for nothing: its raw ones are in the entry too
	private void addItem(String item, double weight) {
		perItem.put(item, weight);
		Ladder.Step step = Ladder.compactsInto(item);
		if (step != null && !step.keepsInput()) addItem(step.into(), weight * step.per());
	}

	// only what was mined: unconfirmed whether gems from corpses count for the collection
	public double shaft(JournalEntry entry) {
		double weight = JournalStats.powder(entry) * perPowder;
		if (entry.gems() != null) weight += entry.gems().fineEquivalent() * perFine;
		if (entry.metal() != null) weight += entry.metal().in(MetalYield.RAW) * perItem.getOrDefault(entry.metal().metal(), 0.0);
		return entry.otherDrops() == null ? weight : weight + items(entry.otherDrops());
	}

	public double outside(MiningEntry entry) {
		double fine = 0;
		for (double count : GemYield.fineByGem(entry.items(), TextPatterns.defaults()).values()) fine += count;
		return fine * perFine + items(entry.items());
	}

	public double xp(long xp) {
		return xp * perXp;
	}

	private double items(Map<String, Long> items) {
		double weight = 0;
		for (Map.Entry<String, Long> item : items.entrySet()) weight += perItem.getOrDefault(item.getKey(), 0.0) * item.getValue();
		return weight;
	}

	public double session(List<JournalEntry> shafts, List<MiningEntry> outside) {
		return since(Long.MIN_VALUE, shafts, outside);
	}

	public double since(long at, List<JournalEntry> shafts, List<MiningEntry> outside) {
		double weight = 0;
		for (JournalEntry shaft : shafts) weight += shaft(shaft) * after(at, shaft.enteredAt(), shaft.endedAt());
		for (MiningEntry mined : outside) weight += mined.at() >= at ? outside(mined) : 0;
		return weight;
	}

	// a shaft that was going on counts for the part of its time after it, when each gem came isn't saved
	static double after(long at, long start, long end) {
		if (at <= start) return 1;
		return at >= end ? 0 : (double) (end - at) / (end - start);
	}
}
