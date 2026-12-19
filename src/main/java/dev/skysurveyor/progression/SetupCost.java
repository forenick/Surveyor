package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.Upgrades.On;
import dev.skysurveyor.progression.Upgrades.Part;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.progression.Valued.Have;

public final class SetupCost {
	public record Worth(double coins, int uncounted) {
		public static final Worth NONE = new Worth(0, 0);
	}

	public record Point(ProgressionList.Row row, double cost, double coinsPerHour) {
		public boolean now() {
			return row == null;
		}
	}

	private SetupCost() {
	}

	public static Worth worth(List<Plain> owned, Upgrades all, Function<String, Owned.State> state, Map<String, Double> prices) {
		Tally tally = new Tally(prices);
		List<Plain> second = new ArrayList<>();
		Set<String> onMain = new HashSet<>();
		for (Plain p : owned) {
			Upgrade u = p.upgrade();
			if (p.tier() < 0 || p.tier() >= u.tiers().size()) {
				tally.uncounted++;
				continue;
			}
			if (u.on().second()) {
				second.add(p);
				continue;
			}
			List<Part> without = new ArrayList<>();
			for (Map.Entry<String, Integer> e : u.tiers().get(p.tier()).comesWith().entrySet()) {
				Upgrade part = all.get(e.getKey());
				if (part == null || e.getValue() < 0 || e.getValue() >= part.tiers().size()) continue;
				without.addAll(listed(part, e.getValue()));
				without.addAll(part.unlock());
				if (state.apply(e.getKey()) == Owned.State.NOT_SEEN) tally.uncounted++;
			}
			if (listed(u, p.tier()).isEmpty()) tally.uncounted++;
			List<Part> parts = parts(u, p.tier(), without, prices);
			for (Part part : parts) onMain.add(reads(u.on(), part.key()));
			tally.add(parts);
		}
		boolean drill = false;
		Map<String, Part> reforges = new LinkedHashMap<>();
		for (Plain p : second) {
			On on = p.upgrade().on();
			for (Part part : parts(p.upgrade(), p.tier(), List.of(), prices)) {
				if (part.key() == null || on.items().contains(part.id())) {
					if (!drill) tally.add(List.of(part));
				} else if (!onMain.contains(reads(on, part.key()))) {
					reforges.putIfAbsent(part.key(), part); // may be the main drill's
				}
			}
			drill = true;
		}
		for (Part part : reforges.values()) tally.add(List.of(part));
		return new Worth(tally.coins, tally.uncounted);
	}

	public static List<Point> points(Worth worth, double now, List<PlanStep> plan) {
		if (plan.isEmpty()) return List.of();
		List<Point> out = new ArrayList<>();
		out.add(new Point(null, worth.coins(), now));
		for (PlanStep step : plan) out.add(new Point(step.row(), worth.coins() + step.spent(), step.then()));
		return List.copyOf(out);
	}

	private static String reads(On on, String key) {
		return on.slot() + "/" + on.value() + "/" + key;
	}

	private static List<Part> parts(Upgrade u, int tier, List<Part> without, Map<String, Double> prices) {
		Map<String, Double> free = new HashMap<>(prices);
		for (Part p : without) {
			if (p.key() != null) free.put(p.key(), 0.0);
		}
		List<Part> bill = Valued.bill(u, tier, Have.NONE, free, Map.of(), false);
		List<Part> out = new ArrayList<>(bill != null ? bill : listed(u, tier));
		out.addAll(u.unlock());
		return minus(out, without);
	}

	private static List<Part> listed(Upgrade u, int tier) {
		if (!u.steps()) {
			Upgrades.Tier t = u.tiers().get(tier);
			return t.buy().isEmpty() ? t.forge() : t.buy();
		}
		List<Part> out = new ArrayList<>();
		for (int t = 0; t <= tier; t++) out.addAll(u.tiers().get(t).buy());
		return out;
	}

	private static List<Part> minus(List<Part> parts, List<Part> without) {
		Map<String, Double> left = new HashMap<>();
		for (Part w : without) {
			if (w.key() != null) left.merge(w.key(), w.count(), Double::sum);
		}
		List<Part> out = new ArrayList<>();
		for (Part p : parts) {
			double take = p.key() == null ? 0 : Math.min(p.count(), left.getOrDefault(p.key(), 0.0));
			if (take > 0) left.merge(p.key(), -take, Double::sum);
			if (p.count() > take) out.add(take == 0 ? p : new Part(p.kind(), p.id(), p.count() - take, p.rarity(), p.level()));
		}
		return out;
	}

	private static final class Tally {
		private final Map<String, Double> prices;
		double coins;
		int uncounted;

		Tally(Map<String, Double> prices) {
			this.prices = prices;
		}

		void add(List<Part> parts) {
			boolean missing = false;
			for (Part p : parts) {
				if (p.kind() == Part.Kind.COINS) {
					coins += p.count();
					continue;
				}
				Double each = prices.get(p.key());
				if (each == null) missing = true;
				else coins += each * p.count();
			}
			if (missing) uncounted++;
		}
	}
}
