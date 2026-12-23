package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.util.Resources;

public final class GameData {
	public record Gem(String code, String name, int strength, int breakingPower) {
	}

	// group = layouts that share one efficiency: crystals per breaking power, any other layout is its own
	// route = own blocks until the simulated route is done, 0 = no limit
	public record Layout(String id, String gem, String variant, String group, double route, Card card) {
	}

	// ticks lost per own block on the simulated route: on close steps, on those in boost, and on moves
	public record Card(double close, double closeBoost, double moves) {
	}

	// same letter as ShaftNames.CRYSTAL
	static final String CRYSTAL = "C";
	// in saved config keys (efficiency_CRYS_9), never rename
	static final String CRYSTAL_GROUP = "CRYS_";

	private static GameData defaults;
	private static GameData fractional;

	private final List<Gem> gems;
	private final java.util.Set<String> notInTunnels;
	private final Map<String, Double> values;
	private final Map<String, String> blocks;
	private final List<Layout> layouts;
	private final Map<String, Layout> layoutsById = new HashMap<>();
	private final List<Integer> strengths;
	private final boolean fractionalTicks;

	private GameData(List<Gem> gems, java.util.Set<String> notInTunnels, Map<String, Double> values, Map<String, String> blocks, List<Layout> layouts,
			boolean fractionalTicks) {
		this.gems = List.copyOf(gems);
		this.notInTunnels = java.util.Set.copyOf(notInTunnels);
		this.values = Map.copyOf(values);
		this.blocks = Map.copyOf(blocks);
		this.layouts = List.copyOf(layouts);
		for (Layout layout : layouts) layoutsById.put(layout.id(), layout);
		this.fractionalTicks = fractionalTicks;
		this.strengths = gems.stream().map(Gem::strength).distinct().sorted((a, b) -> b - a).toList();
	}

	public static synchronized GameData defaults() {
		if (defaults == null) {
			List<String> lines = Resources.lines("/skysurveyor/calculator.txt");
			defaults = parse(lines == null ? List.of() : lines);
		}
		return defaults;
	}

	public static synchronized GameData of(boolean fractionalTicks) {
		if (!fractionalTicks) return defaults();
		GameData whole = defaults();
		if (fractional == null) fractional = new GameData(whole.gems, whole.notInTunnels, whole.values, whole.blocks, whole.layouts, true);
		return fractional;
	}

	public static GameData parse(List<String> lines) {
		List<Gem> gems = new ArrayList<>();
		Map<String, Double> values = new HashMap<>();
		Map<String, String> blocks = new HashMap<>();
		List<Layout> layouts = new ArrayList<>();
		java.util.Set<String> notInTunnels = new java.util.HashSet<>();
		for (String line : lines) {
			int hash = line.indexOf('#');
			String text = (hash >= 0 ? line.substring(0, hash) : line).strip();
			if (text.isEmpty()) continue;
			int eq = text.indexOf('=');
			if (eq < 0) throw new IllegalArgumentException("Bad calculator line: " + line);
			String key = text.substring(0, eq).strip();
			String value = text.substring(eq + 1).strip();
			if (key.startsWith("gem ")) {
				String[] parts = value.split(",");
				gems.add(new Gem(key.substring(4).strip(), parts[0].strip(), Integer.parseInt(parts[1].strip()), Integer.parseInt(parts[2].strip())));
			} else if (key.equals("not_in_tunnels")) {
				for (String code : value.split(",")) notInTunnels.add(code.strip());
			} else if (key.startsWith("block ")) {
				blocks.put(key.substring(6).strip(), value);
			} else if (key.startsWith("layout ")) {
				String id = key.substring(7).strip();
				int split = id.indexOf('_');
				String code = id.substring(0, split);
				String variant = id.substring(split + 1);
				// the gem lines have to come first in the file, or a crystal layout gets no group
				Gem gem = gems.stream().filter(g -> g.code().equals(code)).findFirst().orElse(null);
				boolean crystal = variant.equals(CRYSTAL) && gem != null;
				String[] parts = value.split(",");
				Card card = parts.length == 4
						? new Card(Double.parseDouble(parts[1].strip()), Double.parseDouble(parts[2].strip()), Double.parseDouble(parts[3].strip()))
						: null;
				layouts.add(new Layout(id, code, variant, crystal ? CRYSTAL_GROUP + gem.breakingPower() : id, Double.parseDouble(parts[0].strip()), card));
			} else {
				values.put(key, Double.parseDouble(value));
			}
		}
		return new GameData(gems, notInTunnels, values, blocks, layouts, false);
	}

	public List<Gem> gems() {
		return gems;
	}

	public List<Gem> spawnGems() {
		return gems.stream().filter(g -> !notInTunnels.contains(g.code())).toList();
	}

	public Gem gem(String code) {
		for (Gem gem : gems) {
			if (gem.code().equals(code)) return gem;
		}
		return null;
	}

	public Gem gemOfBlock(String block) {
		if (block == null) return null;
		String code = blocks.get(block.endsWith("_pane") ? block.substring(0, block.length() - "_pane".length()) : block);
		return code == null ? null : gem(code);
	}

	public Gem gemByName(String name) {
		for (Gem gem : gems) {
			if (gem.name().equalsIgnoreCase(name)) return gem;
		}
		return null;
	}

	public List<Layout> layouts() {
		return layouts;
	}

	public Layout layout(String id) {
		return id == null ? null : layoutsById.get(id);
	}

	public List<Layout> layoutsOf(String gem) {
		return layouts.stream().filter(l -> l.gem().equals(gem)).toList();
	}

	public double value(String key) {
		Double value = values.get(key);
		if (value == null) throw new IllegalStateException("calculator.txt has no " + key);
		return value;
	}

	public double start(String key) {
		return value("start." + key);
	}

	public double sharePerCorpse() {
		return value("per_corpse");
	}

	public double sharePerCorpse(Double perfection) {
		return perfection == null ? sharePerCorpse() : perfection * sharePerCorpse();
	}

	public List<Integer> strengths() {
		return strengths;
	}

	public boolean fractionalTicks() {
		return fractionalTicks;
	}

	public MiningStats read(MiningStats mining) {
		return fractionalTicks ? mining.exact() : mining;
	}

	public double ticks(int strength, double speed) {
		return rounded(strength * value("tick_factor") / speed);
	}

	// fractional: only time that was rounded up is paid back, so 9.4 is still 9
	public double rounded(double raw) {
		double whole = Math.floor(raw + 0.5);
		return Math.max(value("min_ticks"), fractionalTicks ? Math.min(raw, whole) : whole);
	}

	// strongestTicks is for the strongest gems. unconfirmed: that the others scale with strength
	public double boostTicks(double strongestTicks, int strength, double ticks) {
		return Math.min(ticks, rounded(strongestTicks * strength / strengths.getFirst()));
	}
}
