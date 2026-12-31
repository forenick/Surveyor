package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Comparator;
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

	public enum Kind {
		START, OWNED, NOW, BUY
	}

	public record Point(Kind kind, ProgressionList.Row row, Plain plain, double price, double cost, double coinsPerHour) {
		public boolean now() {
			return kind == Kind.NOW;
		}
	}

	public record Taken(Plain plain, double price, double after) {
	}

	public record Item(Plain plain, double coins) {
	}

	public record Group(String name, double coins, List<Item> items) {
	}

	public record Count(Worth worth, Map<String, Double> each, Set<String> partial) {
	}

	private static final Map<String, String> KINDS = Map.of("Pet", "Pets", "Pet Item", "Pets", "Attribute", "Attributes", "Consumable", "Consumables",
			"Accessory", "Accessories", "Equipment", "Equipment", "Deployable", "Deployables");

	// everything you own under the item it's on, or under its kind. the item itself comes first
	public static Map<String, List<Plain>> together(List<Plain> owned, Function<Upgrade, Upgrade> piece) {
		Map<Upgrade, Plain> mine = new HashMap<>();
		for (Plain p : owned) mine.put(p.upgrade(), p);
		Set<Upgrade> parents = new HashSet<>();
		for (Plain p : owned) {
			Upgrade on = piece.apply(p.upgrade());
			if (on != null && mine.containsKey(on)) parents.add(on);
		}
		Map<String, List<Plain>> out = new LinkedHashMap<>();
		for (Plain p : owned) {
			Upgrade u = p.upgrade();
			Upgrade on = piece.apply(u);
			String name;
			if (on != null && mine.containsKey(on)) name = mine.get(on).name();
			else if (parents.contains(u)) name = p.name();
			else if (u.group().endsWith("Essence Shop")) name = "Essence perks";
			else name = KINDS.getOrDefault(u.group(), p.name());
			List<Plain> with = out.computeIfAbsent(name, k -> new ArrayList<>());
			if (parents.contains(u)) with.addFirst(p);
			else with.add(p);
		}
		return out;
	}

	public static List<Group> breakdown(List<Plain> owned, Map<String, Double> each, Function<Upgrade, Upgrade> piece) {
		List<Group> out = new ArrayList<>();
		together(owned, piece).forEach((name, parts) -> {
			List<Item> items = new ArrayList<>();
			for (Plain p : parts) if (each.getOrDefault(p.id(), 0.0) > 0) items.add(new Item(p, each.get(p.id())));
			if (items.isEmpty()) return;
			items.sort(Comparator.comparingDouble(Item::coins).reversed());
			out.add(new Group(name, items.stream().mapToDouble(Item::coins).sum(), List.copyOf(items)));
		});
		out.sort(Comparator.comparingDouble(Group::coins).reversed());
		return List.copyOf(out);
	}

	private SetupCost() {
	}

	static Count count(List<Plain> owned, Upgrades all, Function<String, Owned.Answer> answers, Map<String, Double> prices) {
		return count(owned, all, id -> answers.apply(id).state(), id -> answers.apply(id).have(), prices,
				owned.stream().anyMatch(p -> answers.apply(p.id()).otherGems()));
	}

	// fullRelic = the Relic of Power's nine gems without mining stats are all Perfect
	public static Count count(List<Plain> owned, Upgrades all, Function<String, Owned.State> state, Function<String, Have> have, Map<String, Double> prices,
			boolean fullRelic) {
		Tally tally = tally(owned, all, state, have, prices);
		for (Plain p : owned) {
			if (fullRelic && PowerGems.isRelic(p.upgrade(), p.tier())) tally.add(p.id(), PowerGems.OTHER_GEMS, false);
		}
		Set<String> partial = new HashSet<>(tally.unsure);
		partial.retainAll(tally.each.keySet());
		return new Count(new Worth(tally.coins, tally.uncounted), Map.copyOf(tally.each), Set.copyOf(partial));
	}

	static Upgrades.OwnedAs wornAs(Upgrades.Tier tier, String id) {
		if (id == null) return null;
		for (Upgrades.OwnedAs a : tier.ownedAs()) {
			if (a.items().contains(id)) return a;
		}
		return null;
	}

	private static Tally tally(List<Plain> owned, Upgrades all, Function<String, Owned.State> state, Function<String, Have> have, Map<String, Double> prices) {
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
			if (wornAs(u.tiers().get(p.tier()), p.icon()) != null) {
				tally.add(u.id(), List.of(new Part(Part.Kind.ITEM, p.icon(), 1, null, null)), false);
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
			boolean grown = ProgressionList.growing(u, have.apply(u.id()));
			if (grown) parts = parts.stream().map(x -> x.rarity() != null && x.level() != null ? UpgradePrices.anyLevel(x) : x).toList();
			for (Part part : parts) onMain.add(reads(u.on(), part.key()));
			tally.add(u.id(), parts, grown);
		}
		boolean drill = false;
		Map<String, Part> reforges = new LinkedHashMap<>();
		Map<String, String> by = new HashMap<>();
		for (Plain p : second) {
			On on = p.upgrade().on();
			for (Part part : parts(p.upgrade(), p.tier(), List.of(), prices)) {
				if (part.key() == null || on.items().contains(part.id())) {
					// both second drill rows are the same drill, its price counts once
					if (!drill) tally.add(p.id(), List.of(part), false);
				} else if (!onMain.contains(reads(on, part.key()))) {
					if (reforges.putIfAbsent(part.key(), part) == null) by.put(part.key(), p.id());
				}
			}
			drill = true;
		}
		reforges.forEach((key, part) -> tally.add(by.get(key), List.of(part), false));
		return tally;
	}

	public static List<Point> points(Worth worth, double now, List<Taken> down, List<PlanStep> plan) {
		List<Point> out = new ArrayList<>();
		double cost = worth.coins();
		for (Taken t : down) cost -= t.price();
		cost = Math.max(0, cost);
		if (!down.isEmpty()) out.add(new Point(Kind.START, null, null, 0, cost, down.getLast().after()));
		for (int i = down.size() - 1; i >= 0; i--) {
			Taken t = down.get(i);
			cost += t.price();
			if (i > 0) out.add(new Point(Kind.OWNED, null, t.plain(), t.price(), cost, down.get(i - 1).after()));
		}
		out.add(new Point(Kind.NOW, null, down.isEmpty() ? null : down.getFirst().plain(), down.isEmpty() ? 0 : down.getFirst().price(), worth.coins(), now));
		for (PlanStep step : plan) {
			Double price = step.row().valued().price();
			out.add(new Point(Kind.BUY, step.row(), null, price == null ? 0 : price, worth.coins() + step.spent(), step.then()));
		}
		return out.size() < 2 ? List.of() : List.copyOf(out);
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
		final Map<String, Double> each = new LinkedHashMap<>();
		final Set<String> unsure = new HashSet<>();
		double coins;
		int uncounted;

		Tally(Map<String, Double> prices) {
			this.prices = prices;
		}

		void add(String id, List<Part> parts, boolean low) {
			boolean missing = false;
			double sum = 0;
			for (Part p : parts) {
				if (p.kind() == Part.Kind.COINS) {
					sum += p.count();
					continue;
				}
				Double price = prices.get(p.key());
				if (price == null) missing = true;
				else sum += price * p.count();
			}
			coins += sum;
			if (sum != 0) this.each.merge(id, sum, Double::sum);
			if (missing || low) {
				uncounted++;
				unsure.add(id);
			}
		}
	}
}
