package dev.skysurveyor.progression;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public record HotmWorth(Gain adds, Map<String, Gain> changed, Map<String, Gain> next, Map<String, Double> powder) {
	public static final HotmWorth NONE = new HotmWorth(null, Map.of(), Map.of(), Map.of());

	public record Gain(double coins, boolean unsure) {
	}

	// null = the tree counts in shafts and in the tunnels
	static String side(Gear.Trees trees, String tree) {
		boolean shaft = tree.equals(trees.shaft());
		return shaft == tree.equals(trees.tunnels()) ? null : shaft ? Upgrades.SHAFT : Upgrades.TUNNEL;
	}

	static HotmWorth of(Valued.Player player, Upgrades list, Gear.Trees trees, String tree, HotmPlan plan) {
		if (!tree.equals(trees.shaft()) && !tree.equals(trees.tunnels())) return NONE;
		String side = side(trees, tree);
		Map<String, Upgrades.Perk> known = new HashMap<>();
		for (Upgrades.Perk p : list.perks()) known.put(p.name(), p);
		HotmNow now = plan.now();
		Map<String, Double> whole = new LinkedHashMap<>();
		Map<String, Gain> changed = new HashMap<>();
		Map<String, Double> powder = new HashMap<>();
		boolean unsure = false;
		for (HotmTree.Perk p : plan.table().perks()) {
			int from = now.off().contains(p.name()) ? 0 : now.level(p);
			int to = plan.off(p) ? 0 : plan.level(p);
			if (from == to) continue;
			Upgrades.Perk perk = known.get(p.name());
			if (perk == null) {
				unsure |= p.unknown();
				continue;
			}
			Map<String, Double> step = PowderList.place(Valued.step(perk.at(from), perk.at(to)), side);
			if (step.isEmpty()) continue;
			boolean guess = ProgressionList.why(step) != null;
			unsure |= guess;
			double gain = player.gain(step);
			changed.put(p.name(), new Gain(gain, guess));
			// the token already paid for level 1, the powder only buys the levels after it
			powder.put(p.name(), from > 0 || to < 2 ? gain : player.gain(PowderList.place(Valued.step(perk.at(1), perk.at(to)), side)));
			step.forEach((key, x) -> whole.merge(key, x, Double::sum));
		}
		double adds = whole.isEmpty() ? 0 : player.gain(whole);
		Map<String, Gain> next = new HashMap<>();
		for (HotmTree.Perk p : plan.table().perks()) {
			Upgrades.Perk perk = known.get(p.name());
			int level = plan.level(p);
			if (perk == null || level >= p.max() || plan.off(p)) continue;
			Map<String, Double> step = PowderList.place(Valued.step(perk.at(level), perk.at(level + 1)), side);
			if (!step.isEmpty()) next.put(p.name(), new Gain(player.gain(Valued.merge(whole, step)) - adds, ProgressionList.why(step) != null));
		}
		return new HotmWorth(new Gain(adds, unsure), Map.copyOf(changed), Map.copyOf(next), Map.copyOf(powder));
	}
}
