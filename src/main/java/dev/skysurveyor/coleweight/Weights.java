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
	private static final String FILE = "/skysurveyor/coleweight.txt";
	private static final String XP = "Mining Experience";
	private static final String POWDER = "Glacite Powder";
	private static final String GEMS = "Gemstone";
	private static Weights defaults;

	private final double perXp;
	private final double perPowder;
	private final double perFine;
	private final Map<String, Double> perItem = new HashMap<>();

	private Weights(List<String> lines, Map<String, Double> newer) {
		Map<String, Double> costs = new HashMap<>();
		for (String line : lines) {
			int eq = line.indexOf('=');
			if (eq < 0 || line.startsWith("#")) continue;
			String name = line.substring(0, eq).strip();
			String[] parts = line.substring(eq + 1).split(",");
			double cost = newer.getOrDefault(name, Double.valueOf(parts[0].strip()));
			costs.put(name, cost);
			if (parts.length > 1) addItem(parts[1].strip(), 1 / cost);
		}
		perXp = 1 / costs.get(XP);
		perPowder = 1 / costs.get(POWDER);
		// unconfirmed: that the Gemstone collection counts a Flawed as 80 Rough and a Fine as 6,400
		perFine = GemYield.countPerFine("Rough") / costs.get(GEMS);
	}

	private void addItem(String item, double weight) {
		perItem.put(item, weight);
		Ladder.Step step = Ladder.compactsInto(item);
		if (step != null && !step.keepsInput()) addItem(step.into(), weight * step.per());
	}

	public static synchronized Weights defaults() {
		if (defaults == null) defaults = of(Map.of());
		return defaults;
	}

	static Weights of(Map<String, Double> newer) {
		List<String> lines = Resources.lines(FILE);
		if (lines == null) throw new IllegalStateException(FILE + " missing");
		return new Weights(lines, newer);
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

	public double session(List<JournalEntry> shafts, List<MiningEntry> outside, Long xp) {
		double weight = xp == null ? 0 : xp(xp);
		for (JournalEntry shaft : shafts) weight += shaft(shaft);
		for (MiningEntry mined : outside) weight += outside(mined);
		return weight;
	}
}
