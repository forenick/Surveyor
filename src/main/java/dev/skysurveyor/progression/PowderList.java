package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PowderList {
	private PowderList() {
	}

	public record PerkRow(Upgrades.Perk perk, String tree, int level, int max, double cost, Map<String, Double> shown, Valued valued, double perMillion,
			double toMax, double toMaxCost, boolean empty, List<ProgressionList.Change> changes, String why) implements ProgressionList.Picked {
		@Override
		public String id() {
			return PowderList.id(perk, tree);
		}

		public int next() {
			return level + 1;
		}
	}

	public static String id(Upgrades.Perk perk, String tree) {
		return "hotm:" + perk.id() + (tree == null ? "" : ":" + tree);
	}

	public static List<PerkRow> build(Valued.Player player, Upgrades all, Gear.Trees trees) {
		List<PerkRow> out = new ArrayList<>();
		if (trees.shaft() == null) return List.of();
		boolean one = trees.shaft().equals(trees.tunnels());
		Set<String> names = new LinkedHashSet<>(List.of(trees.shaft(), trees.tunnels()));
		for (String tree : names) {
			String side = one ? null : tree.equals(trees.shaft()) ? Upgrades.SHAFT : Upgrades.TUNNEL;
			Map<String, Gear.Perk> perks = trees.perks().getOrDefault(tree, Map.of());
			for (Upgrades.Perk perk : all.perks()) {
				PerkRow row = row(player, perk, perks.get(perk.name()), one ? null : tree, side);
				if (row != null) out.add(row);
			}
		}
		out.sort(Comparator.comparingDouble(PerkRow::perMillion).thenComparingDouble(r -> r.valued().gain()).reversed());
		return List.copyOf(out);
	}

	static PerkRow row(Valued.Player player, Upgrades.Perk perk, Gear.Perk seen, String tree, String side) {
		if (seen == null || seen.level() <= 0 || !seen.enabled() || seen.max() == 0) return null;
		// the shown level has the +1 of a held drill with a Blue Cheese omelette, the level it offers to buy doesn't
		int level = seen.next() > 0 ? seen.next() - 1 : seen.level();
		int max = seen.max();
		if (level >= max) return null;
		Map<String, Double> shown = Valued.step(perk.at(level), perk.at(level + 1));
		Map<String, Double> step = place(shown, side);
		Valued v = Valued.of(player, step, null);
		double cost = perk.cost(level + 1);
		double toMaxCost = 0;
		for (int l = level + 1; l <= max; l++) toMaxCost += perk.cost(l);
		Map<String, Double> up = place(Valued.step(perk.at(level), perk.at(max)), side);
		double toMax = level + 1 == max ? v.gain() : up.isEmpty() ? 0 : player.gain(up);
		return new PerkRow(perk, tree, level, max, cost, shown, v, v.gain() / (cost / 1e6), toMax, toMaxCost, step.isEmpty(),
				ProgressionList.changes(player, step), ProgressionList.why(step));
	}

	static Map<String, Double> place(Map<String, Double> stats, String side) {
		if (side == null) return stats;
		String other = side.equals(Upgrades.SHAFT) ? Upgrades.TUNNEL : Upgrades.SHAFT;
		Map<String, Double> out = new LinkedHashMap<>();
		stats.forEach((key, x) -> {
			if (key.startsWith(other)) return;
			out.merge(key.startsWith(side) ? key : side + key, x, Double::sum);
		});
		return out;
	}
}
