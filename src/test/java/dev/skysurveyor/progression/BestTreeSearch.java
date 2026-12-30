package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.stream.Collectors;

import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;

// fewest tokens for every set of useful perks (Steiner tree, one bit a perk), then the engine picks the set and the levels
public final class BestTreeSearch {
	enum Use {
		SHAFT, SPAWN, ONE
	}

	private static final HotmTree TREE = HotmTree.defaults();
	private static final List<String> FORCED = List.of("Mining Speed", "Mining Fortune", "Precision Mining", "Mining Speed Boost");
	private static final List<String> USEFUL = List.of("Professional", "Gem Lover", "Speedy Mineman", "Fortunate Mineman", "Warm Heart", "Eager Adventurer",
			"Rags to Riches", "Steady Hand", "Mining Master", "Surveyor", "Dead Man's Chest", "Mineshaft Mayhem", "Sky Mall", "Gifts from the Departed",
			"No Stone Unturned");
	// these are rolled or used up before you mine the shaft
	private static final Set<String> SPAWN_ONLY = Set.of("Surveyor", "Dead Man's Chest", "Mineshaft Mayhem");
	// coins an hour at max for perks the engine has no value for, Front Loaded at 3 hours a day
	private static final Map<String, Double> SHAFT_EXTRA = Map.of("Front Loaded", 420_000.0, "No Stone Unturned", 88_000.0, "Gifts from the Departed", 4_000.0);
	private static final Map<String, Double> SPAWN_EXTRA = Map.of("Gifts from the Departed", 35_000.0);
	// the trees the numbers were played with, a data folder only keeps the last look at each
	private static final Map<String, Integer> SHAFT_NOW = max("Mining Speed", "Mining Speed Boost", "Precision Mining", "Mining Fortune", "Efficient Miner",
			"Old-School", "Professional", "Mole", "Gem Lover", "Seasoned Mineman", "Eager Adventurer", "Fortunate Mineman", "Keep It Cool", "Miner's Blessing",
			"Mining Master", "No Stone Unturned", "Powder Buff", "Rags to Riches", "Speedy Mineman", "Steady Hand", "Strong Arm", "Surveyor", "Warm Heart");
	private static final Map<String, Integer> SPAWN_NOW = max("Mining Speed", "Mining Speed Boost", "Precision Mining", "Mining Fortune", "Efficient Miner",
			"Sky Mall", "Old-School", "Professional", "Mole", "Gem Lover", "Daily Grind", "Blockhead", "Speedy Mineman", "Fortunate Mineman", "No Stone Unturned",
			"Warm Heart", "Surveyor", "Mineshaft Mayhem", "Metal Head", "Eager Adventurer", "Crystalline", "Gifts from the Departed", "Mining Master",
			"Dead Man's Chest", "Vanguard Seeker");

	private final Valued.Player player;
	private final Map<String, Upgrades.Perk> perks = new HashMap<>();
	private final List<Perk> nodes = TREE.perks().stream().toList();
	private final List<String> useful;
	private int[][] cost;
	private int[][][] from;

	private BestTreeSearch(RowsBuild.Snapshot s, Use use) {
		useful = new ArrayList<>(USEFUL);
		if (use == Use.SHAFT) {
			useful.removeAll(SPAWN_ONLY);
			useful.add("Front Loaded");
		}
		player = RowsBuild.player(s);
		for (Upgrades.Perk p : s.all().perks()) perks.put(p.name(), p);
	}

	private static Map<String, Integer> max(String... names) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (String n : names) out.put(n, TREE.perk(n).max());
		return out;
	}

	private Map<String, Double> stats(Map<String, Integer> levels, boolean shaft, boolean tunnels) {
		Map<String, Double> out = new LinkedHashMap<>();
		levels.forEach((name, level) -> {
			Upgrades.Perk p = perks.get(name);
			if (p != null) add(out, p.at(level), shaft, tunnels);
		});
		// averages from the shafting config: a day's or a shaft's random buff
		if (levels.containsKey("Sky Mall")) {
			add(out, Map.of("mining_speed", 22.73, "mining_fortune", 11.37, "cooldown_reduction", 4.55), shaft, tunnels);
		}
		// rolled on entering, so it comes from the tree in the tunnels and works in the shaft
		if (levels.containsKey("Mineshaft Mayhem") && tunnels) {
			Map.of("mining_fortune", 20.0, "mining_speed", 40.0, "cold_resistance", 2.0, "cooldown_reduction", 5.0)
					.forEach((k, x) -> out.merge(Upgrades.SHAFT + k, x, Double::sum));
		}
		return out;
	}

	private static void add(Map<String, Double> out, Map<String, Double> stats, boolean shaft, boolean tunnels) {
		if (shaft) PowderList.place(stats, Upgrades.SHAFT).forEach((k, x) -> out.merge(k, x, Double::sum));
		if (tunnels) PowderList.place(stats, Upgrades.TUNNEL).forEach((k, x) -> out.merge(k, x, Double::sum));
	}

	// against the two trees the numbers were played with, null = keep that one
	private double both(Map<String, Integer> shaft, Map<String, Integer> spawn) {
		Map<String, Double> to = new LinkedHashMap<>(stats(shaft == null ? SHAFT_NOW : shaft, true, false));
		stats(spawn == null ? SPAWN_NOW : spawn, false, true).forEach((k, x) -> to.merge(k, x, Double::sum));
		Map<String, Double> was = new LinkedHashMap<>(stats(SHAFT_NOW, true, false));
		stats(SPAWN_NOW, false, true).forEach((k, x) -> was.merge(k, x, Double::sum));
		Map<String, Double> step = new LinkedHashMap<>(to);
		was.forEach((k, x) -> step.merge(k, -x, Double::sum));
		step.values().removeIf(x -> Math.abs(x) < 1e-9);
		return step.isEmpty() ? 0 : player.gain(step);
	}

	private static double extra(Map<String, Double> coins, Map<String, Integer> tree) {
		return coins.entrySet().stream().mapToDouble(e -> e.getValue() * tree.getOrDefault(e.getKey(), 0) / TREE.perk(e.getKey()).max()).sum();
	}

	private double gain(Use use, Map<String, Integer> tree) {
		return switch (use) {
			case SHAFT -> both(tree, null) + extra(SHAFT_EXTRA, tree);
			case SPAWN -> both(null, tree) + extra(SPAWN_EXTRA, tree);
			case ONE -> both(tree, tree);
		};
	}

	private List<Integer> next(int v, int tiers, boolean core) {
		List<Integer> out = new ArrayList<>();
		Perk p = nodes.get(v);
		for (Perk q : TREE.around(p)) {
			if (q.tier() > tiers || !core && (p.kind() == Kind.CORE || q.kind() == Kind.CORE)) continue;
			// the core opens only upwards, and is as good as a start
			if (p.kind() == Kind.CORE && q.tier() < p.tier() || q.kind() == Kind.CORE && p.tier() < q.tier()) continue;
			out.add(nodes.indexOf(q));
		}
		if (core && p.kind() == Kind.CORE) out.add(nodes.indexOf(TREE.perk("Mining Speed")));
		if (core && p.name().equals("Mining Speed")) out.add(nodes.indexOf(TREE.perk("Core of the Mountain")));
		return out;
	}

	private void connect(int tiers, boolean core) {
		int n = nodes.size();
		int k = useful.size();
		int[] price = new int[n];
		for (int v = 0; v < n; v++) price[v] = nodes.get(v).kind() == Kind.CORE || FORCED.contains(nodes.get(v).name()) ? 0 : 1;
		int[][] edges = new int[n][];
		for (int v = 0; v < n; v++) edges[v] = nodes.get(v).tier() > tiers ? new int[0] : next(v, tiers, core).stream().mapToInt(i -> i).toArray();
		cost = new int[1 << k][n];
		from = new int[1 << k][n][];
		int root = nodes.indexOf(TREE.perk("Mining Speed"));
		for (int mask = 0; mask < 1 << k; mask++) {
			int[] c = cost[mask];
			int[][] f = from[mask];
			Arrays.fill(c, 1_000);
			if (mask == 0) c[root] = 0;
			if (Integer.bitCount(mask) == 1) {
				int v = nodes.indexOf(TREE.perk(useful.get(Integer.numberOfTrailingZeros(mask))));
				if (nodes.get(v).tier() <= tiers) c[v] = price[v];
			}
			int low = mask & -mask;
			for (int sub = (mask - 1) & mask; sub > 0; sub = (sub - 1) & mask) {
				if ((sub & low) == 0) continue;
				int[] a = cost[sub];
				int[] b = cost[mask ^ sub];
				for (int v = 0; v < n; v++) {
					int x = a[v] + b[v] - price[v];
					if (x < c[v]) {
						c[v] = x;
						f[v] = new int[] {sub, v};
					}
				}
			}
			PriorityQueue<int[]> todo = new PriorityQueue<>(Comparator.comparingInt((int[] x) -> x[0]));
			for (int v = 0; v < n; v++) if (c[v] < 1_000) todo.add(new int[] {c[v], v});
			while (!todo.isEmpty()) {
				int[] top = todo.poll();
				int v = top[1];
				if (top[0] > c[v]) continue;
				for (int w : edges[v]) {
					int x = c[v] + price[w];
					if (x < c[w]) {
						c[w] = x;
						f[w] = new int[] {-1, v};
						todo.add(new int[] {x, w});
					}
				}
			}
		}
	}

	private void walk(int mask, int v, Map<String, Integer> out) {
		out.put(nodes.get(v).name(), 1);
		int[] f = from[mask][v];
		if (f == null) return;
		if (f[0] < 0) {
			walk(mask, f[1], out);
		} else {
			walk(f[0], v, out);
			walk(mask ^ f[0], v, out);
		}
	}

	record Best(Map<String, Integer> levels, double gain, int tokens) {
	}

	private Best best(Use use, int tiers, int tokens, Map<String, Long> powder) {
		Map<String, Integer> all = new LinkedHashMap<>();
		for (String n : FORCED) all.put(n, TREE.perk(n).max());
		for (String n : useful) if (TREE.perk(n).tier() <= tiers) all.put(n, TREE.perk(n).max());
		double top = gain(use, all);
		double[] worth = new double[useful.size()];
		Map<String, Double> perLevel = new HashMap<>();
		for (String n : all.keySet()) {
			Map<String, Integer> less = new LinkedHashMap<>(all);
			less.remove(n);
			double x = top - gain(use, less);
			if (useful.contains(n)) worth[useful.indexOf(n)] = x;
			perLevel.put(n, x / TREE.perk(n).max());
		}
		int root = nodes.indexOf(TREE.perk("Mining Speed"));
		int left = tokens - FORCED.size();
		record Pick(int mask, double x) {
		}
		List<Pick> picks = new ArrayList<>();
		for (int mask = 0; mask < cost.length; mask++) {
			if (cost[mask][root] > left) continue;
			double x = 0;
			for (int i = 0; i < worth.length; i++) if ((mask >> i & 1) == 1) x += Math.max(0, worth[i]) + 1e-3;
			picks.add(new Pick(mask, x));
		}
		picks.sort(Comparator.comparingDouble((Pick p) -> -p.x()));
		Best best = null;
		for (Pick p : picks.subList(0, Math.min(400, picks.size()))) {
			Map<String, Integer> levels = new LinkedHashMap<>();
			for (String n : FORCED) levels.put(n, 1);
			walk(p.mask(), root, levels);
			levels.put("Core of the Mountain", 10);
			fill(levels, perLevel, powder);
			double g = gain(use, levels);
			if (best == null || g > best.gain() + 1) best = new Best(levels, g, (int) (long) TREE.spent(levels).get(HotmTree.TOKEN));
		}
		return best;
	}

	private void fill(Map<String, Integer> levels, Map<String, Double> perLevel, Map<String, Long> powder) {
		Map<String, Long> left = new HashMap<>(powder);
		while (true) {
			String pick = null;
			double most = 0;
			for (Map.Entry<String, Integer> e : levels.entrySet()) {
				Perk p = TREE.perk(e.getKey());
				if (p.kind() != Kind.LEVELS || e.getValue() >= p.max() || perks.get(p.name()) == null) continue;
				long price = p.cost(e.getValue() + 1);
				double x = perLevel.getOrDefault(p.name(), 0.0) / price;
				if (price <= left.getOrDefault(p.powder(), 0L) && x > most) {
					most = x;
					pick = p.name();
				}
			}
			if (pick == null) return;
			Perk p = TREE.perk(pick);
			left.merge(p.powder(), -p.cost(levels.get(pick) + 1), Long::sum);
			levels.merge(pick, 1, Integer::sum);
		}
	}

	private Map<String, Integer> even(Map<String, Integer> to, Map<String, Long> powder) {
		Map<String, Integer> best = null;
		for (int step = 0; step <= 1_000; step++) {
			double share = step / 1_000.0;
			Map<String, Integer> levels = new LinkedHashMap<>();
			to.forEach((n, level) -> levels.put(n, Math.max(1, (int) (level * share))));
			levels.put("Core of the Mountain", 10);
			Map<String, Long> spent = TREE.spent(levels);
			if (powder.entrySet().stream().anyMatch(e -> spent.getOrDefault(e.getKey(), 0L) > e.getValue())) return best;
			best = levels;
		}
		return best;
	}

	// in the order you meet them from the bottom up
	private Map<String, Integer> oneByOne(Map<String, Integer> to, Map<String, Long> powder) {
		Map<String, Integer> levels = new LinkedHashMap<>();
		to.keySet().forEach(n -> levels.put(n, 1));
		levels.put("Core of the Mountain", 10);
		Map<String, Long> left = new HashMap<>(powder);
		for (Perk p : TREE.perks()) {
			if (!to.containsKey(p.name()) || p.kind() != Kind.LEVELS) continue;
			while (levels.get(p.name()) < to.get(p.name()) && p.cost(levels.get(p.name()) + 1) <= left.getOrDefault(p.powder(), 0L)) {
				left.merge(p.powder(), -p.cost(levels.get(p.name()) + 1), Long::sum);
				levels.merge(p.name(), 1, Integer::sum);
			}
		}
		return levels;
	}

	// takes levels off one perk, puts the powder in another, and asks the engine if that's better
	private String trade(Map<String, Integer> levels, Map<String, Long> powder) {
		double now = gain(Use.ONE, levels);
		Map<String, Long> spent = TREE.spent(levels);
		String best = "none";
		double most = 0;
		for (String down : levels.keySet()) {
			for (String up : levels.keySet()) {
				Perk a = TREE.perk(down);
				Perk b = TREE.perk(up);
				if (down.equals(up) || !perks.containsKey(down) || !perks.containsKey(up) || !a.powder().equals(b.powder())) continue;
				for (int off = 1; off < levels.get(down); off++) {
					Map<String, Integer> to = new LinkedHashMap<>(levels);
					to.put(down, levels.get(down) - off);
					long left = powder.get(a.powder()) - spent.get(a.powder());
					for (int l = to.get(down) + 1; l <= levels.get(down); l++) left += a.cost(l);
					while (to.get(up) < b.max() && b.cost(to.get(up) + 1) <= left) {
						left -= b.cost(to.get(up) + 1);
						to.merge(up, 1, Integer::sum);
					}
					double x = gain(Use.ONE, to) - now;
					if (x > most) {
						most = x;
						best = down + " -" + off + ", " + up + " +" + (to.get(up) - levels.get(up)) + " " + m(x);
					}
				}
			}
		}
		return best;
	}

	private static String m(double x) {
		return String.format(Locale.ROOT, "%+.2fM", x / 1e6);
	}

	private String show(Map<String, Integer> levels) {
		return levels.entrySet().stream().filter(e -> TREE.perk(e.getKey()).kind() != Kind.CORE).map(e -> TREE.perk(e.getKey()))
				.sorted(Comparator.comparingInt(Perk::tier).thenComparingInt(Perk::column))
				.map(p -> p.name() + (p.max() == 1 ? "" : " " + levels.get(p.name())) + (perks.containsKey(p.name()) || List.of("Sky Mall", "Mineshaft Mayhem",
						"Mining Speed Boost").contains(p.name()) ? "" : "*"))
				.collect(Collectors.joining(", "));
	}

	// what the button fills in, for a cleared tree with a share of the powder a full one needs
	public static String button(RowsBuild.Snapshot s) {
		Valued.Player player = RowsBuild.player(s);
		Map<String, Integer> core = Map.of("Core of the Mountain", 10);
		StringBuilder out = new StringBuilder();
		Map<String, Map<String, Gear.Perk>> played = Map.of("shaft", seen(SHAFT_NOW), "spawning", seen(SPAWN_NOW));
		for (Gear.Trees trees : List.of(new Gear.Trees("shaft", "spawning", played), new Gear.Trees("new", "spawning", played),
				new Gear.Trees("shaft", "new", played))) {
			for (double share : new double[] {2, 0.5, 0.1}) {
				Map<String, Long> free = Map.of(HotmTree.TOKEN, 25L, "mithril", (long) (3_873_088 * share), "gemstone", (long) (12_076_732 * share), "glacite",
						(long) (19_876_978 * share));
				HotmPlan plan = HotmBest.of(player, Upgrades.current(), trees, "new", TREE, new HotmNow(core, free, Map.of(), true, Set.of(), 10));
				out.append(trees.shaft()).append(" in shafts, ").append(trees.tunnels()).append(" in the tunnels ").append(share).append("  ")
						.append(HotmCode.write(TREE, plan.levels())).append('\n');
			}
		}
		return out.toString();
	}

	private static Map<String, Gear.Perk> seen(Map<String, Integer> levels) {
		return levels.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> new Gear.Perk(1, e.getValue(), e.getValue(), true, 0)));
	}

	// the lines of hotm_best.txt for one side
	public static String file(RowsBuild.Snapshot s, String side) {
		Use use = Use.valueOf(side.toUpperCase(Locale.ROOT));
		BestTreeSearch b = new BestTreeSearch(s, use);
		Map<String, Long> rich = Map.of("mithril", 1L << 40, "gemstone", 1L << 40, "glacite", 1L << 40);
		int[] perTier = {1, 2, 2, 2, 2, 2, 3, 2, 2, 2};
		StringBuilder out = new StringBuilder();
		int tokens = 0;
		for (int tier = 1; tier <= perTier.length; tier++) {
			tokens += perTier[tier - 1];
			if (tokens < FORCED.size()) {
				out.append(side).append(' ').append(tier).append(' ').append(tokens).append(" =");
				FORCED.subList(0, tokens).forEach(n -> out.append(' ').append(TREE.perk(n).code()));
				out.append('\n');
				continue;
			}
			for (int core = 0; core <= (tier < 5 ? 0 : 5); core++) {
				b.connect(tier, core > 0);
				Map<String, Integer> levels = new LinkedHashMap<>(b.best(use, tier, tokens + core, rich).levels());
				if (core == 0) levels.remove("Core of the Mountain");
				String row = TREE.perks().stream().filter(p -> levels.containsKey(p.name())).map(p -> " " + p.code()).collect(Collectors.joining());
				// the game takes the last row that fits, so only a repeat of the row right above can go
				if (!out.toString().endsWith(" =" + row + "\n")) out.append(side).append(' ').append(tier).append(' ').append(tokens + core).append(" =").append(row).append('\n');
			}
		}
		return out.toString();
	}

	public static String report(RowsBuild.Snapshot s) {
		BestTreeSearch b = new BestTreeSearch(s, Use.ONE);
		StringBuilder out = new StringBuilder();
		out.append(String.format(Locale.ROOT, "now %.2fM / h with the shaft tree in shafts and the spawning tree in the tunnels%n", b.player.leaving() / 1e6));
		out.append("spawning tree for everything ").append(m(b.both(SPAWN_NOW, SPAWN_NOW))).append(", shaft tree for everything ")
				.append(m(b.both(SHAFT_NOW, SHAFT_NOW))).append('\n');
		out.append("\nwhat each perk at max is worth, and per token\n");
		for (Use use : Use.values()) {
			Map<String, Integer> all = new LinkedHashMap<>();
			for (String n : FORCED) all.put(n, TREE.perk(n).max());
			for (String n : USEFUL) all.put(n, TREE.perk(n).max());
			double top = b.gain(use, all);
			out.append(use).append("  ").append(all.keySet().stream().map(n -> {
				Map<String, Integer> less = new LinkedHashMap<>(all);
				less.remove(n);
				return Map.entry(n, top - b.gain(use, less));
			}).sorted((x, y) -> Double.compare(y.getValue(), x.getValue())).map(e -> e.getKey() + " " + m(e.getValue())).collect(Collectors.joining(", ")))
					.append('\n');
		}
		Map<String, Long> rich = Map.of("mithril", 1L << 40, "gemstone", 1L << 40, "glacite", 1L << 40);
		Map<Integer, Best> one = new LinkedHashMap<>();
		for (int[] hotm : new int[][] {{10, 25}, {10, 24}, {10, 23}, {10, 22}, {10, 21}, {10, 20}, {9, 23}, {8, 21}, {7, 19}, {7, 14}, {6, 11}}) {
			b.connect(hotm[0], true);
			Best x = b.best(Use.ONE, hotm[0], hotm[1], rich);
			if (hotm[1] == 25) one.put(25, x);
			List<String> without = USEFUL.stream().filter(n -> !x.levels().containsKey(n) && TREE.perk(n).tier() <= hotm[0]).toList();
			out.append(String.format(Locale.ROOT, "%nHOTM %d, %d tokens: uses %d, %s, connected %s, without %s, on the way %s%n  %s%n", hotm[0], hotm[1], x.tokens(), m(x.gain()),
					TREE.connected(x.levels()).equals(x.levels()), without, x.levels().keySet().stream().filter(n -> !USEFUL.contains(n) && !FORCED.contains(n)).toList(),
					HotmCode.write(TREE, x.levels())));
		}
		Best max = one.get(25);
		Map<String, Long> full = TREE.spent(max.levels());
		out.append("\nfull one tree costs ").append(full).append("\nyour spawning tree costs ").append(TREE.spent(SPAWN_NOW)).append("\nyour shaft tree costs ")
				.append(TREE.spent(SHAFT_NOW)).append('\n');
		b.connect(10, true);
		for (double share : new double[] {0.5, 0.25, 0.1, 0.03}) {
			Map<String, Long> powder = new HashMap<>();
			for (String k : List.of("mithril", "gemstone", "glacite")) powder.put(k, (long) (full.get(k) * share));
			Best x = b.best(Use.ONE, 10, 25, powder);
			Map<String, Integer> even = b.even(max.levels(), powder);
			Map<String, Integer> oneByOne = b.oneByOne(max.levels(), powder);
			out.append(String.format(Locale.ROOT, "%n%.0f%% of that powder %s: %s against full. Every perk equally far %s, one perk after the other %s%n  %s%n  %s%n", share * 100,
					powder, m(x.gain() - max.gain()), m(b.gain(Use.ONE, even) - max.gain()), m(b.gain(Use.ONE, oneByOne) - max.gain()), b.show(x.levels()),
					HotmCode.write(TREE, x.levels())));
		}
		for (double share : new double[] {0.5, 0.1}) {
			Map<String, Long> powder = new HashMap<>();
			for (String k : List.of("mithril", "gemstone", "glacite")) powder.put(k, (long) (full.get(k) * share));
			out.append(String.format(Locale.ROOT, "%nbest trade of levels at %.0f%%: %s", share * 100, b.trade(b.best(Use.ONE, 10, 25, powder).levels(), powder)));
		}
		Map<String, Integer> extra = new LinkedHashMap<>(max.levels());
		extra.put("Gifts from the Departed", 100);
		extra.put("No Stone Unturned", 50);
		out.append("\nwith Gifts and No Stone Unturned maxed ").append(TREE.spent(extra)).append("  ").append(HotmCode.write(TREE, extra)).append('\n');
		out.append("\nSteady Hand at half its value: ");
		Map<String, Integer> half = new LinkedHashMap<>(max.levels());
		half.put("Steady Hand", 50);
		Map<String, Integer> none = new LinkedHashMap<>(max.levels());
		List.of("Steady Hand", "Keep It Cool", "Powder Buff").forEach(none::remove);
		out.append(m(max.gain() - b.gain(Use.ONE, half))).append(" of ").append(m(max.gain() - b.gain(Use.ONE, none))).append(", still connected without it ")
				.append(TREE.connected(none).size() == none.size()).append('\n');
		return out.toString();
	}
}
