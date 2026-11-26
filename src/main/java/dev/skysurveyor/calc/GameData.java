package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.util.Resources;

// calculator.txt: gems, corpse rules, starting values
public final class GameData {
	public record Gem(String code, String name, int strength, int breakingPower) {
	}

	private static GameData defaults;

	private final List<Gem> gems;
	private final Map<String, Double> values;
	// vanilla block id -> gem code
	private final Map<String, String> blocks;

	private GameData(List<Gem> gems, Map<String, Double> values, Map<String, String> blocks) {
		this.gems = List.copyOf(gems);
		this.values = Map.copyOf(values);
		this.blocks = Map.copyOf(blocks);
	}

	public static synchronized GameData defaults() {
		if (defaults == null) {
			List<String> lines = Resources.lines("/skysurveyor/calculator.txt");
			defaults = parse(lines == null ? List.of() : lines);
		}
		return defaults;
	}

	public static GameData parse(List<String> lines) {
		List<Gem> gems = new ArrayList<>();
		Map<String, Double> values = new HashMap<>();
		Map<String, String> blocks = new HashMap<>();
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
			} else if (key.startsWith("block ")) {
				blocks.put(key.substring(6).strip(), value);
			} else {
				values.put(key, Double.parseDouble(value));
			}
		}
		return new GameData(gems, values, blocks);
	}

	public List<Gem> gems() {
		return gems;
	}

	// null = not a gem shaft
	public Gem gem(String code) {
		for (Gem gem : gems) {
			if (gem.code().equals(code)) return gem;
		}
		return null;
	}

	// a gem block or its pane, f.e. green_stained_glass_pane. null = not a gem (or null)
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

	public double value(String key) {
		Double value = values.get(key);
		if (value == null) throw new IllegalStateException("calculator.txt has no " + key);
		return value;
	}

	public double start(String key) {
		return value("start." + key);
	}

	// strengths, strongest first
	public List<Integer> strengths() {
		return gems.stream().map(Gem::strength).distinct().sorted((a, b) -> b - a).toList();
	}

	public List<Gem> gemsOf(int strength) {
		return gems.stream().filter(g -> g.strength() == strength).toList();
	}

	public int ticks(int strength, double speed) {
		double raw = strength * value("tick_factor") / speed;
		return (int) Math.max(value("min_ticks"), Math.floor(raw + 0.5));
	}
}
