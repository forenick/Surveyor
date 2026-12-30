package dev.skysurveyor.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.skysurveyor.util.Resources;

public final class CorpseLootTable {
	// display choice: rare is under 0.35% a roll, just low enough that a Flawless gem still counts as common
	static final double RARE_SHARE = 0.0035;

	// weight -1 = the wiki doesn't know it
	public record Row(String id, int amount, int weight, String name) {
	}

	// rolls = what corpses really gave, wikiRolls = averages the wiki lists
	public record Table(double averageRolls, double wikiRolls, List<Row> rows, int totalWeight) {
		static Table of(double averageRolls, double wikiRolls, List<Row> rows) {
			int total = rows.stream().mapToInt(Row::weight).filter(w -> w > 0).sum();
			return new Table(averageRolls, wikiRolls, List.copyOf(rows), total);
		}

		public boolean rare(Row row) {
			return row.weight() < 0 || row.weight() < RARE_SHARE * totalWeight;
		}

		// chat adds an item up over all rolls: with a common and a rare row, the count has to reach the rare one
		public boolean rareDrop(String id, long count) {
			boolean any = false;
			boolean common = false;
			int least = Integer.MAX_VALUE;
			for (Row row : rows) {
				if (!row.id().equals(id)) continue;
				if (rare(row)) {
					any = true;
					least = Math.min(least, row.amount());
				} else {
					common = true;
				}
			}
			return any && (!common || count >= least);
		}
	}

	public record Value(double worth, double perRoll, double rolls, List<String> unpriced) {
	}

	private static CorpseLootTable defaults;

	private final Map<String, Table> tables;
	private final Map<String, String> ids = new HashMap<>();

	private CorpseLootTable(Map<String, Table> tables) {
		this.tables = Map.copyOf(tables);
		for (Table table : tables.values()) table.rows().forEach(row -> ids.put(row.name(), row.id()));
	}

	public static synchronized CorpseLootTable defaults() {
		if (defaults == null) {
			List<String> lines = Resources.lines("/skysurveyor/corpse_loot.txt");
			defaults = parse(lines == null ? List.of() : lines);
		}
		return defaults;
	}

	public static CorpseLootTable parse(List<String> lines) {
		Map<String, Double> rolls = new HashMap<>();
		Map<String, Double> wiki = new HashMap<>();
		Map<String, List<Row>> rows = new HashMap<>();
		for (String line : lines) {
			int hash = line.indexOf('#');
			String text = (hash >= 0 ? line.substring(0, hash) : line).strip();
			if (text.isEmpty()) continue;
			int eq = text.indexOf('=');
			if (eq < 0) throw new IllegalArgumentException("Bad corpse loot line: " + line);
			String[] key = text.substring(0, eq).strip().split("\\s+");
			String value = text.substring(eq + 1).strip();
			if (key[0].equals("rolls") || key[0].equals("wiki_rolls")) {
				String[] parts = value.split("\\s+");
				(key[0].equals("rolls") ? rolls : wiki).put(key[1], (Integer.parseInt(parts[0]) + Integer.parseInt(parts[1])) / 2.0);
			} else if (key[0].equals("loot")) {
				String[] parts = value.split(",", 4);
				String weight = parts[2].strip();
				rows.computeIfAbsent(key[1], k -> new ArrayList<>()).add(new Row(parts[0].strip(), Integer.parseInt(parts[1].strip()),
						weight.equals("?") ? -1 : Integer.parseInt(weight), parts[3].strip()));
			}
		}
		Map<String, Table> tables = new HashMap<>();
		rows.forEach((name, list) -> {
			Double average = rolls.get(name);
			if (average == null) throw new IllegalArgumentException("No rolls for " + name);
			tables.put(name, Table.of(average, wiki.getOrDefault(name, average), list));
		});
		return new CorpseLootTable(tables);
	}

	public Table of(String corpseType) {
		return switch (corpseType) {
			case "Umber", "Tungsten" -> tables.get("umber_tungsten");
			case "Lapis" -> tables.get("lapis");
			case "Vanguard" -> tables.get("vanguard");
			default -> null;
		};
	}

	public String id(String name) {
		return ids.get(name);
	}

	public static Value value(Table table, Function<Row, Double> price, double extraRoll) {
		double sum = 0;
		List<String> unpriced = new ArrayList<>();
		for (Row row : table.rows()) {
			if (row.weight() <= 0) continue;
			Double each = price.apply(row);
			if (each == null) {
				if (!unpriced.contains(row.name())) unpriced.add(row.name());
				continue;
			}
			sum += row.weight() * row.amount() * each;
		}
		double perRoll = sum / table.totalWeight();
		double rolls = table.averageRolls() + extraRoll;
		return new Value(perRoll * rolls, perRoll, rolls, List.copyOf(unpriced));
	}
}
