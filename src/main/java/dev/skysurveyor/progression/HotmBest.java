package dev.skysurveyor.progression;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;
import dev.skysurveyor.util.Resources;

// which perks comes from a file, their levels from the player's own powder and numbers
final class HotmBest {
	private static final String FILE = "/skysurveyor/hotm_best.txt";
	// only a display choice: a smaller gain than this share of the coins isn't worth telling the player to reset
	private static final double RESET_FROM = 0.01;
	// the first three have no value here, Surveyor is worth about 0: sooner shafts, but fewer gems on the way
	private static final Set<String> LEFTOVER = Set.of("Gifts from the Departed", "No Stone Unturned", "Powder Buff", "Surveyor");
	private static final List<String> SIDES = List.of(Upgrades.SHAFT, Upgrades.TUNNEL);

	private record Row(String side, int tier, int tokens, List<String> codes) {
	}

	private static List<Row> rows;

	private final Valued.Player player;
	private final HotmTree table;
	private final HotmNow now;
	private final List<String> own;
	private final List<String> other;
	private final Map<String, Map<String, Integer>> used = new HashMap<>();
	private final Map<String, Upgrades.Perk> known = new HashMap<>();

	private HotmBest(Valued.Player player, Upgrades list, Gear.Trees trees, String tree, HotmTree table, HotmNow now) {
		this.player = player;
		this.table = table;
		this.now = now;
		String side = HotmWorth.side(trees, tree);
		own = side == null ? SIDES : List.of(side);
		other = SIDES.stream().filter(s -> !own.contains(s)).toList();
		used.put(Upgrades.SHAFT, used(trees, trees.shaft(), tree));
		used.put(Upgrades.TUNNEL, used(trees, trees.tunnels(), tree));
		for (Upgrades.Perk p : list.perks()) known.put(p.name(), p);
	}

	// the player's numbers come from the tree used on that side, which can be another one than this
	private Map<String, Integer> used(Gear.Trees trees, String on, String tree) {
		Map<String, Integer> out = new HashMap<>();
		if (on == null || on.equals(tree)) {
			out.putAll(now.levels());
			out.keySet().removeAll(now.off());
			return out;
		}
		trees.perks().getOrDefault(on, Map.of()).forEach((name, p) -> {
			if (p.enabled()) out.put(name, p.bought());
		});
		return out;
	}

	static HotmPlan of(Valued.Player player, Upgrades list, Gear.Trees trees, String tree, HotmTree table, HotmNow now) {
		return new HotmBest(player, list, trees, tree, table, now).best();
	}

	static synchronized void load() {
		if (rows == null) rows = Resources.lines(FILE).stream().filter(l -> !l.startsWith("#")).map(HotmBest::row).toList();
	}

	private static Row row(String line) {
		String[] sides = line.split(" = ");
		String[] at = sides[0].split(" ");
		return new Row(at[0], Integer.parseInt(at[1]), Integer.parseInt(at[2]), List.of(sides[1].split(" ")));
	}

	// null = one tree for shafts and the tunnels
	static List<Perk> perks(HotmTree table, HotmNow now, String side) {
		load();
		Map<String, Perk> byCode = new HashMap<>();
		for (Perk p : table.perks()) byCode.put(p.code(), p);
		List<Perk> out = List.of();
		String name = side == null ? "one" : side.equals(Upgrades.SHAFT) ? "shaft" : "spawn";
		for (Row row : rows) {
			if (!row.side().equals(name)) continue;
			List<Perk> perks = row.codes().stream().map(byCode::get).toList();
			boolean core = perks.stream().allMatch(p -> p.kind() != Kind.CORE || now.level(p) > 0);
			// the file goes up in tiers and tokens, so the last one that fits has the most
			if (row.tier() <= now.tier() && row.tokens() <= now.tokens() && core) out = perks;
		}
		return out.stream().filter(p -> p.kind() != Kind.CORE).toList();
	}

	private HotmPlan best() {
		List<Perk> wanted = perks(table, now, own.size() > 1 ? null : own.getFirst());
		Map<String, Integer> fresh = new LinkedHashMap<>();
		for (Perk p : wanted) fresh.put(p.name(), 1);
		Map<String, Long> all = new HashMap<>(now.free());
		now.refund().forEach((kind, n) -> all.merge(kind, n, Long::sum));
		fill(fresh, all, Set.of());
		Map<String, Integer> start = kept(wanted);
		// turning a perk back on is one click, so that alone is never a reason to reset
		Map<String, Integer> kept = new LinkedHashMap<>(start);
		fill(kept, now.free(), Set.of());
		if (coins(fresh, own) - coins(kept, own) > RESET_FROM * player.leaving()) return HotmPlan.of(table, now, fresh);
		fill(start, now.free(), now.off());
		return HotmPlan.of(table, now, start);
	}

	private Map<String, Integer> kept(List<Perk> wanted) {
		Map<String, Integer> out = new LinkedHashMap<>(now.levels());
		Map<String, Integer> both = new LinkedHashMap<>(out);
		for (Perk p : wanted) both.putIfAbsent(p.name(), 1);
		Map<String, Double> worth = worth(both, own);
		while (true) {
			long tokens = now.tokens() - table.spent(out).getOrDefault(HotmTree.TOKEN, 0L);
			List<Perk> best = null;
			double most = -1;
			for (List<Perk> path : paths(out, wanted)) {
				if (path.size() > tokens) continue;
				double x = path.stream().mapToDouble(p -> Math.max(0, worth.getOrDefault(p.name(), 0.0)) * p.max()).sum() / path.size();
				if (x > most) {
					most = x;
					best = path;
				}
			}
			if (best == null) return out;
			for (Perk p : best) out.put(p.name(), 1);
		}
	}

	// the shortest way from the tree to every wanted perk it doesn't have
	private List<List<Perk>> paths(Map<String, Integer> levels, List<Perk> wanted) {
		Map<Perk, List<Perk>> out = new LinkedHashMap<>();
		List<Perk> left = wanted.stream().filter(p -> !levels.containsKey(p.name())).toList();
		Deque<Perk> todo = new ArrayDeque<>();
		for (Perk p : left) {
			if (!table.canOpen(levels, p)) continue;
			out.put(p, List.of(p));
			todo.add(p);
		}
		while (!todo.isEmpty()) {
			Perk from = todo.pop();
			for (Perk p : table.around(from)) {
				if (!left.contains(p) || out.containsKey(p)) continue;
				List<Perk> path = new ArrayList<>(out.get(from));
				path.add(p);
				out.put(p, path);
				todo.add(p);
			}
		}
		return List.copyOf(out.values());
	}

	private void fill(Map<String, Integer> levels, Map<String, Long> powder, Set<String> off) {
		Map<String, Long> left = new HashMap<>(powder);
		buy(levels, left, worth(levels, own), off);
		if (!other.isEmpty()) buy(levels, left, worth(levels, other), off);
		Map<String, Double> rest = new HashMap<>();
		for (String name : levels.keySet()) {
			if (LEFTOVER.contains(name)) rest.put(name, 1.0);
		}
		buy(levels, left, rest, off);
	}

	// what one level adds on average, with every other perk at its max
	private Map<String, Double> worth(Map<String, Integer> levels, List<String> sides) {
		Map<String, Integer> all = new LinkedHashMap<>();
		levels.keySet().forEach(name -> all.put(name, table.perk(name).max()));
		double top = coins(all, sides);
		Map<String, Double> out = new HashMap<>();
		for (String name : levels.keySet()) {
			if (!known.containsKey(name)) continue;
			Map<String, Integer> less = new LinkedHashMap<>(all);
			less.remove(name);
			out.put(name, (top - coins(less, sides)) / table.perk(name).max());
		}
		return out;
	}

	private void buy(Map<String, Integer> levels, Map<String, Long> left, Map<String, Double> worth, Set<String> off) {
		while (true) {
			Perk best = null;
			double most = 0;
			for (Map.Entry<String, Double> e : worth.entrySet()) {
				Perk p = table.perk(e.getKey());
				int level = levels.get(p.name());
				if (p.kind() != Kind.LEVELS || level >= p.max() || off.contains(p.name())) continue;
				long cost = p.cost(level + 1);
				if (cost <= left.getOrDefault(p.powder(), 0L) && e.getValue() / cost > most) {
					best = p;
					most = e.getValue() / cost;
				}
			}
			if (best == null) return;
			left.merge(best.powder(), -best.cost(levels.get(best.name()) + 1), Long::sum);
			levels.merge(best.name(), 1, Integer::sum);
		}
	}

	private double coins(Map<String, Integer> levels, List<String> sides) {
		Map<String, Double> step = new LinkedHashMap<>();
		for (String side : sides) {
			known.forEach((name, p) -> PowderList.place(Valued.step(p.at(used.get(side).getOrDefault(name, 0)), p.at(levels.getOrDefault(name, 0))), side)
					.forEach((key, x) -> step.merge(key, x, Double::sum)));
		}
		return step.isEmpty() ? 0 : player.gain(step);
	}
}
