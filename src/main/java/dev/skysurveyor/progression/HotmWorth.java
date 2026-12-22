package dev.skysurveyor.progression;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.FiestaScale;
import dev.skysurveyor.calc.GameData;

public record HotmWorth(Gain adds, Map<String, Gain> changed, Map<String, Gain> next) {
	public static final HotmWorth NONE = new HotmWorth(null, Map.of(), Map.of());

	public record Gain(double coins, boolean unsure) {
	}

	static Valued.Player player(ProgressionRows.Snapshot s) {
		GameData data = GameData.defaults();
		Upgrades.Game game = s.all().game();
		Fiesta.State fiesta = s.numbers().fiesta() == null ? null : s.numbers().fiesta().now();
		StatMap.Context start = game.start().withBoost(ProgressionList.boostLevel(s.all(), s.shaft()), game.start().boostGemSpeed());
		StatMap.Context context = ProgressionRows.tracked(start.withFiesta(fiesta == null ? 1 : FiestaScale.fortune(fiesta, data)), s.tunnel(), s.ability());
		return new Valued.Player(s.numbers(), context, s.gems(), game, data, ProgressionRows.rules(s.all(), s.shaft(), s.tunnel(), s.numbers()));
	}

	static HotmWorth of(Valued.Player player, Upgrades list, Gear.Trees trees, String tree, HotmPlan plan) {
		if (!tree.equals(trees.shaft()) && !tree.equals(trees.tunnels())) return NONE;
		String side = trees.shaft().equals(trees.tunnels()) ? null : tree.equals(trees.shaft()) ? Upgrades.SHAFT : Upgrades.TUNNEL;
		Map<String, Upgrades.Perk> known = new HashMap<>();
		for (Upgrades.Perk p : list.perks()) known.put(p.name(), p);
		HotmNow now = plan.now();
		Map<String, Double> whole = new LinkedHashMap<>();
		Map<String, Gain> changed = new HashMap<>();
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
			changed.put(p.name(), new Gain(player.gain(step), guess));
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
		return new HotmWorth(new Gain(adds, unsure), Map.copyOf(changed), Map.copyOf(next));
	}
}
