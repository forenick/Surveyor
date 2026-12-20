package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.progression.Upgrades.Part;
import dev.skysurveyor.progression.Upgrades.Upgrade;

public record Valued(double gain, Double price, Double perMillion, Double payback, Map<String, Double> step, List<StatPart> parts,
		Map<String, Double> derived) {
	public record StatPart(String stat, double points, double gain, Double pointPrice) {
	}

	public record Have(int tier, int rarity, boolean unlocked, Map<String, Double> stats) {
		public static final Have NONE = new Have(-1, -1, false, null);

		public Have(int tier) {
			this(tier, -1, true, null);
		}

		public Map<String, Double> statsOf(Upgrade u) {
			return stats != null ? stats : tier >= 0 ? u.stats(tier, rarity) : Map.of();
		}
	}

	public static final class Player {
		private final YourNumbers numbers;
		private final StatMap.Context context;
		private final Map<String, Double> gemPrices;
		private final Upgrades.Game game;
		private final GameData data;
		private final double leaving;
		private final Rules.State rules;

		public Player(YourNumbers numbers, StatMap.Context context, Map<String, Double> gemPrices, Upgrades.Game game, GameData data) {
			this(numbers, context, gemPrices, game, data, Rules.State.NONE);
		}

		public Player(YourNumbers numbers, StatMap.Context context, Map<String, Double> gemPrices, Upgrades.Game game, GameData data, Rules.State rules) {
			this.rules = rules;
			this.numbers = numbers;
			this.context = context;
			this.gemPrices = Map.copyOf(gemPrices);
			this.game = game;
			this.data = data;
			this.leaving = run(numbers);
		}

		public double leaving() {
			return leaving;
		}

		public YourNumbers numbers() {
			return numbers;
		}

		public Rules.State rules() {
			return rules;
		}

		public YourNumbers with(Map<String, Double> stats) {
			return StatMap.apply(numbers, Rules.expand(stats, rules), context, game, data);
		}

		public Player after(Map<String, Double> stats) {
			int level = context.boostLevel() + (int) Math.round(StatMap.split(stats).shaft("msb_level"));
			StatMap.Context next = game.hasLevel(level) ? context.withBoost(level, context.boostGemSpeed()) : context;
			Map<String, Double> expanded = Rules.expand(stats, rules);
			return new Player(StatMap.apply(numbers, expanded, context, game, data), next.afterFortune(expanded, game), gemPrices, game, data, rules.after(stats));
		}

		public double gain(Map<String, Double> stats) {
			return run(with(stats)) - leaving;
		}

		public Player off(Map<String, Double> stats, double share) {
			double part = Math.min(1, share);
			if (!(part > 0)) return this;
			Rules.State off = rules.off(stats, part);
			Map<String, Double> minus = new LinkedHashMap<>();
			stats.forEach((key, x) -> {
				if (!key.startsWith(Rules.LEVEL)) minus.put(key, -x * part);
			});
			Rules.moved(rules, off).forEach((key, x) -> minus.merge(key, x, Double::sum));
			return new Player(StatMap.apply(numbers, minus, context, game, data), context, gemPrices, game, data, off);
		}

		public double point(String stat) {
			return gain(Map.of(stat, 1.0));
		}

		private double run(YourNumbers n) {
			return ShaftModel.run(n, gemPrices, null, data).leaving() * 3600;
		}
	}

	public static Valued of(Player player, Map<String, Double> step, Double price) {
		return of(player::gain, step, price, Rules.derived(step, player.rules()));
	}

	private static Valued of(ToDoubleFunction<Map<String, Double>> gainOf, Map<String, Double> step, Double price, Map<String, Double> derived) {
		double gain = gainOf.applyAsDouble(step);
		Set<String> names = new LinkedHashSet<>();
		for (String key : step.keySet()) names.add(Upgrades.name(key));
		List<double[]> raw = new ArrayList<>();
		double positive = 0;
		for (String name : names) {
			Map<String, Double> alone = new LinkedHashMap<>();
			step.forEach((key, x) -> {
				if (Upgrades.name(key).equals(name)) alone.put(key, x);
			});
			double part = names.size() == 1 ? gain : gainOf.applyAsDouble(alone);
			StatMap.Sides sides = StatMap.split(alone);
			double points = sides.shaft(name) != 0 ? sides.shaft(name) : sides.tunnel(name);
			raw.add(new double[] {points, part});
			if (part > 0) positive += part;
		}
		List<StatPart> parts = new ArrayList<>();
		int i = 0;
		for (String name : names) {
			double points = raw.get(i)[0];
			double part = raw.get(i)[1];
			i++;
			Double pointPrice = price == null || price <= 0 || part <= 0 || points == 0 ? null : price * part / positive / Math.abs(points);
			parts.add(new StatPart(name, points, part, pointPrice));
		}
		Double perMillion = price == null || price <= 0 ? null : gain / (price / 1e6);
		Double payback = price == null || gain <= 0 ? null : price / gain;
		return new Valued(gain, price, perMillion, payback, Map.copyOf(step), List.copyOf(parts), Map.copyOf(derived));
	}

	public static Valued of(Player player, Upgrades all, Upgrade upgrade, int tier, Function<String, Have> mine, Map<String, Double> prices) {
		return of(player, step(all, upgrade, tier, mine), price(upgrade, tier, mine.apply(upgrade.id()), prices));
	}

	public static Map<String, Double> step(Upgrades all, Upgrade upgrade, int tier, Function<String, Have> mine) {
		Have have = mine.apply(upgrade.id());
		if (!upgrade.boosts().isEmpty()) return recomb(all, upgrade, mine);
		return step(have.statsOf(upgrade), upgrade.stats(tier, have.rarity()));
	}

	private static Map<String, Double> recomb(Upgrades all, Upgrade upgrade, Function<String, Have> mine) {
		Map<String, Double> out = new LinkedHashMap<>();
		for (String id : upgrade.boosts()) {
			Upgrade row = all.get(id);
			Have have = mine.apply(id);
			if (row == null || have.tier() < 0) continue;
			Map<String, Double> up = row.recombStats(have.tier(), have.rarity());
			if (up == null) continue;
			step(row.stats(have.tier(), have.rarity()), up).forEach((key, x) -> out.merge(key, x, Double::sum));
		}
		return out;
	}

	public static Map<String, Double> step(Map<String, Double> from, Map<String, Double> to) {
		Map<String, Double> out = new LinkedHashMap<>();
		Set<String> keys = new LinkedHashSet<>(to.keySet());
		keys.addAll(from.keySet());
		for (String key : keys) {
			double a = from.getOrDefault(key, 0.0);
			double b = to.getOrDefault(key, 0.0);
			double x = Upgrades.name(key).equals("cooldown_reduction") ? 100 * (1 - (1 - b / 100) / (1 - a / 100)) : b - a;
			if (x != 0) out.put(key, x);
		}
		return out;
	}

	public static Map<String, Double> merge(Map<String, Double> a, Map<String, Double> b) {
		Map<String, Double> out = new LinkedHashMap<>(a);
		b.forEach((key, x) -> out.merge(key, x,
				(one, two) -> Upgrades.name(key).equals("cooldown_reduction") ? 100 * (1 - (1 - one / 100) * (1 - two / 100)) : one + two));
		return out;
	}

	public static Double price(Upgrade upgrade, int tier, Have have, Map<String, Double> prices) {
		return price(upgrade, tier, have, prices, Map.of(), false);
	}

	static Double price(Upgrade upgrade, int tier, Have have, Map<String, Double> prices, Map<String, Double> paid, boolean keep) {
		List<Part> bill = bill(upgrade, tier, have, prices, paid, keep);
		if (bill == null) return null;
		double total = cost(bill, prices);
		Double back = soldBack(upgrade, tier, have, prices);
		if (back != null) total = Math.max(0, total - back);
		if (!have.unlocked() && !upgrade.unlock().isEmpty()) {
			Double unlock = sum(upgrade.unlock(), prices);
			if (unlock == null) return null;
			total += unlock;
		}
		return total;
	}

	static List<Part> bill(Upgrade upgrade, int tier, Have have, Map<String, Double> prices, Map<String, Double> paid, boolean keep) {
		if (upgrade.anvil()) return anvil(upgrade, tier, have.tier(), prices);
		if (!upgrade.steps()) return route(upgrade, tier, have.tier(), prices, paid, keep);
		List<Part> out = new ArrayList<>();
		for (int t = Math.max(0, have.tier() + 1); t <= tier; t++) {
			List<Part> buy = upgrade.tiers().get(t).buy();
			if (sum(buy, prices) == null) return null;
			out.addAll(buy);
		}
		return out;
	}

	private static List<Part> route(Upgrade upgrade, int tier, int from, Map<String, Double> prices, Map<String, Double> paid, boolean keep) {
		Upgrades.Tier target = upgrade.tiers().get(tier);
		List<Part> buy = keep || sum(target.buy(), prices) == null ? null : target.buy();
		List<Part> forge = new ArrayList<>();
		List<Part> parts = less(target.forge(), paid);
		for (Part p : parts) {
			int at = from < 0 ? -1 : upgrade.tierOf(p.id());
			if (at >= 0 && at == from) continue;
			List<Part> made = at > from && at < tier ? route(upgrade, at, from, prices, paid, keep) : List.of(p);
			if (made == null || sum(made, prices) == null && !made.isEmpty()) return buy;
			forge.addAll(made);
		}
		if (parts.isEmpty()) return buy;
		return buy != null && cost(buy, prices) <= cost(forge, prices) ? buy : forge;
	}

	private static List<Part> anvil(Upgrade upgrade, int tier, int from, Map<String, Double> prices) {
		List<List<Part>> books = new ArrayList<>();
		for (int t = 0; t <= tier; t++) {
			List<Part> buy = upgrade.tiers().get(t).buy();
			books.add(cheaper(sum(buy, prices) == null ? null : buy, t == 0 ? null : join(books.get(t - 1), books.get(t - 1)), prices));
		}
		if (from < 0 || from >= tier) return books.get(tier);
		List<Part> up = List.of();
		for (int t = from + 1; t <= tier; t++) up = cheaper(books.get(t), join(up, books.get(t - 1)), prices);
		return up;
	}

	private static List<Part> join(List<Part> a, List<Part> b) {
		if (a == null || b == null) return null;
		Map<String, Part> out = new LinkedHashMap<>();
		for (Part p : a) out.merge(p.id(), p, Valued::both);
		for (Part p : b) out.merge(p.id(), p, Valued::both);
		return List.copyOf(out.values());
	}

	private static Part both(Part a, Part b) {
		return new Part(a.kind(), a.id(), a.count() + b.count(), a.rarity(), a.level());
	}

	private static List<Part> cheaper(List<Part> a, List<Part> b, Map<String, Double> prices) {
		if (a == null) return b;
		if (b == null) return a;
		return cost(b, prices) < cost(a, prices) ? b : a;
	}

	private static double cost(List<Part> parts, Map<String, Double> prices) {
		Double total = sum(parts, prices);
		return total == null ? 0 : total;
	}

	public static Double soldBack(Upgrade upgrade, int tier, Have have, Map<String, Double> prices) {
		if (upgrade.steps() || have.tier() < 0 || have.tier() >= tier || have.stats() != null) return null;
		String sold = sold(upgrade, have.tier());
		return sold == null || sold.equals(sold(upgrade, tier)) ? null : prices.get(sold);
	}

	static String sold(Upgrade upgrade, int tier) {
		Upgrades.Tier t = upgrade.tiers().get(tier);
		if (t.held() != null) return t.held();
		return t.rarity() == null || t.buy().isEmpty() ? null : t.buy().getFirst().key();
	}

	static List<Part> less(List<Part> parts, Map<String, Double> paid) {
		if (paid.isEmpty()) return parts;
		List<Part> out = new ArrayList<>();
		for (Part p : parts) {
			double left = p.count() - (p.id() == null ? 0 : paid.getOrDefault(p.id(), 0.0));
			if (left > 0) out.add(new Part(p.kind(), p.id(), left, p.rarity(), p.level()));
		}
		return out;
	}

	static Double sum(List<Part> parts, Map<String, Double> prices) {
		if (parts.isEmpty()) return null;
		double total = 0;
		for (Part part : parts) {
			if (part.kind() == Part.Kind.COINS) {
				total += part.count();
				continue;
			}
			Double each = prices.get(part.key());
			if (each == null) return null;
			total += each * part.count();
		}
		return total;
	}
}
