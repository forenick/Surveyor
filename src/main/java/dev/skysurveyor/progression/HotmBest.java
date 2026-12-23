package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;
import dev.skysurveyor.util.Resources;

// which perks comes from a file, their levels from the player's own powder and numbers
final class HotmBest {
	private static final String FILE = "/skysurveyor/hotm_best.txt";
	// only a display choice: a smaller gain than this share of the coins isn't worth telling the player to reset
	private static final double RESET_FROM = 0.01;

	private record Row(int tier, int tokens, List<String> codes) {
	}

	private static List<Row> rows;

	private final Valued.Player player;
	private final HotmTree table;
	private final HotmNow now;
	private final String side;
	private final Map<String, Upgrades.Perk> known = new HashMap<>();
	private final Map<String, Long> powder;

	private HotmBest(Valued.Player player, Upgrades list, Gear.Trees trees, String tree, HotmTree table, HotmNow now) {
		this.player = player;
		this.table = table;
		this.now = now;
		side = HotmWorth.side(trees, tree);
		for (Upgrades.Perk p : list.perks()) known.put(p.name(), p);
		powder = new HashMap<>(now.free());
		now.refund().forEach((kind, n) -> powder.merge(kind, n, Long::sum));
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
		return new Row(Integer.parseInt(at[0]), Integer.parseInt(at[1]), List.of(sides[1].split(" ")));
	}

	static List<Perk> perks(HotmTree table, HotmNow now) {
		load();
		Map<String, Perk> byCode = new HashMap<>();
		for (Perk p : table.perks()) byCode.put(p.code(), p);
		List<Perk> out = List.of();
		for (Row row : rows) {
			List<Perk> perks = row.codes().stream().map(byCode::get).toList();
			boolean core = perks.stream().allMatch(p -> p.kind() != Kind.CORE || now.level(p) > 0);
			// the file goes up in tiers and tokens, so the last one that fits has the most
			if (row.tier() <= now.tier() && row.tokens() <= now.tokens() && core) out = perks;
		}
		return out.stream().filter(p -> p.kind() != Kind.CORE).toList();
	}

	private HotmPlan best() {
		List<Perk> wanted = perks(table, now);
		Map<String, Integer> fresh = new LinkedHashMap<>();
		for (Perk p : wanted) fresh.put(p.name(), 1);
		fill(fresh, wanted);
		Map<String, Integer> kept = kept(wanted);
		fill(kept, wanted);
		double more = coins(fresh, side) - coins(kept, side);
		return HotmPlan.of(table, now, more > RESET_FROM * player.leaving() ? fresh : kept);
	}

	private Map<String, Integer> kept(List<Perk> wanted) {
		Map<String, Integer> out = new LinkedHashMap<>(now.levels());
		List<Perk> left = new ArrayList<>(wanted);
		left.removeIf(p -> now.level(p) > 0);
		while (table.spent(out).getOrDefault(HotmTree.TOKEN, 0L) < now.tokens()) {
			Perk next = left.stream().filter(p -> table.canOpen(out, p)).findFirst().orElse(null);
			if (next == null) return out;
			left.remove(next);
			out.put(next.name(), 1);
		}
		return out;
	}

	private void fill(Map<String, Integer> levels, List<Perk> wanted) {
		Map<String, Long> left = new HashMap<>(powder);
		table.spent(levels).forEach((kind, n) -> left.merge(kind, -n, Long::sum));
		buy(levels, left, worth(levels, side));
		if (side != null) buy(levels, left, worth(levels, side.equals(Upgrades.SHAFT) ? Upgrades.TUNNEL : Upgrades.SHAFT));
		Map<String, Double> rest = new HashMap<>();
		for (Perk p : wanted) {
			if (p.unknown() && levels.containsKey(p.name())) rest.put(p.name(), 1.0);
		}
		buy(levels, left, rest);
	}

	// what one level adds on average, with every other perk at its max
	private Map<String, Double> worth(Map<String, Integer> levels, String side) {
		Map<String, Integer> all = new LinkedHashMap<>();
		levels.keySet().forEach(name -> all.put(name, table.perk(name).max()));
		double top = coins(all, side);
		Map<String, Double> out = new HashMap<>();
		for (String name : levels.keySet()) {
			if (!known.containsKey(name)) continue;
			Map<String, Integer> less = new LinkedHashMap<>(all);
			less.remove(name);
			out.put(name, (top - coins(less, side)) / table.perk(name).max());
		}
		return out;
	}

	private void buy(Map<String, Integer> levels, Map<String, Long> left, Map<String, Double> worth) {
		while (true) {
			Perk best = null;
			double most = 0;
			for (Map.Entry<String, Double> e : worth.entrySet()) {
				Perk p = table.perk(e.getKey());
				int level = levels.get(p.name());
				if (p.kind() != Kind.LEVELS || level >= p.max()) continue;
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

	private double coins(Map<String, Integer> levels, String side) {
		Map<String, Double> step = new LinkedHashMap<>();
		for (Map.Entry<String, Upgrades.Perk> e : known.entrySet()) {
			Perk p = table.perk(e.getKey());
			if (p == null) continue;
			int from = now.off().contains(p.name()) ? 0 : now.level(p);
			PowderList.place(Valued.step(e.getValue().at(from), e.getValue().at(levels.getOrDefault(p.name(), 0))), side)
					.forEach((key, x) -> step.merge(key, x, Double::sum));
		}
		return step.isEmpty() ? 0 : player.gain(step);
	}
}
