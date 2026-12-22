package dev.skysurveyor.progression;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.util.Resources;

public final class HotmTree {
	public static final String TOKEN = "token";
	private static final String FILE = "/skysurveyor/hotm_tree.txt";
	private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, -1 }, { 0, 1 } };

	public enum Kind {
		LEVELS,
		SINGLE,
		ABILITY,
		CORE
	}

	public record Perk(String name, int tier, int column, Kind kind, int max, String powder, double exponent, double offset) {
		public long cost(int level) {
			return level < 2 || powder == null ? 0 : (long) Math.floor(Math.pow(level + offset, exponent));
		}

		public long cost(int from, int to) {
			long sum = 0;
			for (int level = from + 1; level <= to; level++) sum += cost(level);
			return sum;
		}
	}

	private static HotmTree defaults;

	private final Map<String, Perk> byName = new LinkedHashMap<>();
	private final Map<Integer, Perk> byPlace = new LinkedHashMap<>();

	HotmTree(List<String> lines) {
		for (String line : lines) {
			int eq = line.indexOf('=');
			if (eq < 0 || line.startsWith("#")) continue;
			String[] place = line.substring(0, eq).strip().split(" ");
			String[] parts = line.substring(eq + 1).strip().split(", ");
			int tier = Integer.parseInt(place[0]);
			int column = Integer.parseInt(place[1]);
			Perk perk = switch (parts[parts.length - 1]) {
				case "single" -> new Perk(parts[0], tier, column, Kind.SINGLE, 1, null, 0, 0);
				case "ability" -> new Perk(parts[0], tier, column, Kind.ABILITY, 1, null, 0, 0);
				case "core" -> new Perk(parts[0], tier, column, Kind.CORE, Integer.parseInt(parts[1]), null, 0, 0);
				default -> new Perk(parts[0], tier, column, Kind.LEVELS, Integer.parseInt(parts[1]), parts[2], Double.parseDouble(parts[3]),
						Double.parseDouble(parts[4]));
			};
			byName.put(perk.name(), perk);
			byPlace.put(place(tier, column), perk);
		}
	}

	public static synchronized HotmTree defaults() {
		if (defaults == null) {
			List<String> lines = Resources.lines(FILE);
			if (lines == null) throw new IllegalStateException(FILE + " missing");
			defaults = new HotmTree(lines);
		}
		return defaults;
	}

	private static int place(int tier, int column) {
		return tier * 10 + column;
	}

	public List<Perk> perks() {
		return List.copyOf(byName.values());
	}

	public Perk perk(String name) {
		return byName.get(name);
	}

	public Perk at(int tier, int column) {
		return byPlace.get(place(tier, column));
	}

	public List<Perk> around(Perk perk) {
		List<Perk> out = new ArrayList<>();
		for (int[] side : SIDES) {
			Perk next = at(perk.tier() + side[0], perk.column() + side[1]);
			if (next != null) out.add(next);
		}
		return out;
	}

	// core opens only upwards
	private static boolean opens(Perk from, Perk to) {
		return from.kind() != Kind.CORE || to.tier() > from.tier();
	}

	private static boolean root(Perk perk) {
		return perk.tier() == 1 || perk.kind() == Kind.CORE;
	}

	public boolean canOpen(Map<String, Integer> levels, Perk perk) {
		return root(perk) || around(perk).stream().anyMatch(p -> levels.getOrDefault(p.name(), 0) > 0 && opens(p, perk));
	}

	public Map<String, Integer> connected(Map<String, Integer> levels) {
		Map<String, Integer> out = new LinkedHashMap<>();
		Deque<Perk> todo = new ArrayDeque<>();
		for (Perk p : byName.values()) {
			if (root(p)) todo.add(p);
		}
		while (!todo.isEmpty()) {
			Perk p = todo.pop();
			int level = levels.getOrDefault(p.name(), 0);
			if (level <= 0 || out.putIfAbsent(p.name(), level) != null) continue;
			for (Perk next : around(p)) {
				if (opens(p, next)) todo.add(next);
			}
		}
		return out;
	}

	public Map<String, Long> spent(Map<String, Integer> levels) {
		Map<String, Long> out = new LinkedHashMap<>();
		levels.forEach((name, level) -> {
			Perk p = perk(name);
			if (p == null || level <= 0 || p.kind() == Kind.CORE) return;
			out.merge(TOKEN, 1L, Long::sum);
			if (level > 1) out.merge(p.powder(), p.cost(0, level), Long::sum);
		});
		return out;
	}
}
