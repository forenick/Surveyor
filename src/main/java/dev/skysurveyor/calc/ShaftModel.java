package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

import dev.skysurveyor.journal.GemYield;

// a shaft's gain = its coins minus what its time makes in the best loop: spawning, skipping, and mining
// every shaft that lifts coins per hour. both sides use the same prices
public final class ShaftModel {
	public static final int MAX_CORPSES = 4;

	private ShaftModel() {
	}

	public record Shaft(double seconds, double fine, double gems, double other, double gain, Double campfire, double extraSecond,
			double pristine, double away, double route) {
		public double coins() {
			return gems + other;
		}
	}

	// lapis = a cell per corpse you open, metal ones too when the guide counts them
	public record Row(GameData.Gem gem, double ticks, double boostTicks, Double perFine, List<Shaft> lapis, Integer mineFrom, double chance) {
		public Integer campfireFrom(ToDoubleFunction<Shaft> atLeast) {
			for (int k = 0; k < lapis.size(); k++) {
				Double campfire = lapis.get(k).campfire();
				if (campfire != null && campfire >= atLeast.applyAsDouble(lapis.get(k))) return k;
			}
			return null;
		}

		public double insidePerHour() {
			Shaft none = lapis.getFirst();
			return none.coins() / none.seconds() * 3600;
		}
	}

	// coins per second: leaving = the best loop, every gain is against it, greenOnly = without the yellow shafts,
	// skipAll = only spawning
	public record Guide(double leaving, double greenOnly, double skipAll, double minedShare, double closeShare, double freeze,
			double campfire, double yellowUpTo, List<Row> rows, Map<String, Row> layouts, double[] chance, Double campfireCost, double keyLoot,
			Map<String, Double> keyCosts, double keyBand, double away, List<Step> walk, MetalCorpses metal) {
		public Double keyGain(Row row, int lapis, String type) {
			Double key = keyCosts.get(type);
			if (key == null || row.perFine() == null) return null;
			return row.lapis().get(lapis).pristine() + keyLoot - key;
		}

		public Double keyGainSkipped(String type) {
			Double key = keyCosts.get(type);
			return key == null ? null : keyLoot - key;
		}

		public double band(Shaft shaft) {
			return ShaftModel.band(yellowUpTo, shaft.coins());
		}

		public double perHour(double perSecond) {
			return perSecond * 3600;
		}

		public Row row(String code) {
			return rows.stream().filter(r -> r.gem().code().equals(code)).findFirst().orElse(null);
		}

		public Row row(String code, String variant) {
			Row layout = variant == null ? null : layouts.get(code + "_" + variant);
			return layout != null ? layout : row(code);
		}
	}

	public record Step(String code, String layout, int lapis, double rate, double chance, double seconds, double loop) {
	}

	public static Guide run(YourNumbers n, Map<String, Double> prices, Double campfireCost, GameData data) {
		return run(n, prices, campfireCost, Map.of(), false, data);
	}

	private record Pace(GameData.Gem gem, double ticks, double boostTicks, double blocksPerSecond) {
	}

	private record Time(double inside, double mining, double away, double campfire, double route) {
	}

	private record Variant(String layout, double weight, Pace pace, Time time) {
	}

	private record Loop(double otherPerSecond, double perTier, double perCorpse, double yellowUpTo, Double campfireCost, double leaving) {
	}

	public static Guide run(YourNumbers n, Map<String, Double> prices, Double campfireCost, Map<String, Double> keyCosts, boolean openMetal,
			GameData data) {
		double freeze = n.get(NumberId.FREEZE);
		double campfireSeconds = n.get(NumberId.CAMPFIRE);
		double perTier = GemYield.RECIPE;
		double perCorpse = n.get(NumberId.PRISTINE_PER_CORPSE);
		double otherPerSecond = n.get(NumberId.OTHER) / 60;
		MetalCorpses metal = openMetal ? MetalCorpses.of(n.get(NumberId.KEY_LOOT), keyCosts, data) : MetalCorpses.NONE;
		double[] chance = metal.opened() ? corpseChance(n, data) : lapisChance(n, data);
		double yellowUpTo = n.get(NumberId.CLOSE_CALL);

		Map<GameData.Gem, List<Variant>> variants = new LinkedHashMap<>();
		for (GameData.Gem gem : data.gems()) variants.put(gem, variants(n, gem, data));

		List<Option> options = new ArrayList<>();
		variants.forEach((gem, list) -> {
			Double perFine = prices.get(gem.code());
			if (perFine == null) return;
			double type = typeChance(n, gem.code(), data);
			for (Variant variant : list) {
				double[] fine = fine(n, variant.pace(), variant.time().mining(), perTier, perCorpse);
				for (int k = metal.least(); k <= MAX_CORPSES; k++) {
					double coins = fine[k] * perFine + otherPerSecond * variant.time().inside();
					options.add(new Option(gem.code(), variant.layout(), k, coins / variant.time().away(), type * variant.weight() * chance[k],
							variant.time().away()));
				}
			}
		});
		// assumes you open the same corpses in a shaft you skip. Vanguard shafts have none of them
		double loot = n.get(NumberId.LAPIS_LOOT) * expected(lapisChance(n, data)) + (metal.opened() ? metal.worth() * expectedMetal(n, data) : 0);
		double base = n.get(NumberId.COINS_PER_SPAWN) + loot * (1 - vanguardChance(n, data));
		double cycle = Math.max(1, n.get(NumberId.SPAWN) + n.get(NumberId.NOT_MINING));
		List<Step> walk = walk(options, base, cycle);
		double leaving = base / cycle;
		for (Step step : walk) leaving = Math.max(leaving, step.loop());

		Loop loop = new Loop(otherPerSecond, perTier, perCorpse, yellowUpTo, campfireCost, leaving);
		List<Row> rows = new ArrayList<>();
		Map<String, Row> layouts = new LinkedHashMap<>();
		double minedShare = 0;
		double closeShare = 0;
		List<Option> green = new ArrayList<>();
		for (Map.Entry<GameData.Gem, List<Variant>> entry : variants.entrySet()) {
			GameData.Gem gem = entry.getKey();
			Double perFine = prices.get(gem.code());
			double type = typeChance(n, gem.code(), data);
			List<Row> own = new ArrayList<>();
			for (Variant variant : entry.getValue()) {
				Row row = row(n, variant.pace(), variant.time(), perFine, type * variant.weight(), loop);
				own.add(row);
				if (variant.layout() != null) layouts.put(variant.layout(), row);
			}
			Row row = mix(own, entry.getValue(), type, yellowUpTo, perFine != null);
			rows.add(row);
			if (perFine == null) continue;
			for (int k = 0; k <= MAX_CORPSES; k++) {
				// each layout gets its own verdict, like on the HUD. the cell's colour is their average
				for (Row layout : own) {
					Shaft shaft = layout.lapis().get(k);
					double share = layout.chance() * chance[k];
					if (shaft.gain() >= band(yellowUpTo, shaft.coins())) {
						minedShare += share;
						green.add(new Option(gem.code(), null, k, shaft.coins() / shaft.away(), share, shaft.away()));
					} else if (shaft.gain() >= 0) {
						closeShare += share;
					}
				}
			}
		}
		double greenOnly = rate(green, base, cycle);
		double away = Math.max(1, freeze + n.get(NumberId.BACK_MINED) - n.get(NumberId.NOT_MINING));
		// a loop, not DoubleStream.sum(): Java adds that with a correction term, the website's build doesn't
		double chances = 0;
		double weighted = 0;
		for (Option option : green) {
			chances += option.chance();
			weighted += option.chance() * option.seconds();
		}
		if (chances > 0) away = weighted / chances;
		return new Guide(leaving, greenOnly, base / cycle, minedShare, closeShare, freeze, campfireSeconds, yellowUpTo, List.copyOf(rows),
				Collections.unmodifiableMap(layouts), chance, campfireCost, n.get(NumberId.KEY_LOOT), Map.copyOf(keyCosts),
				n.get(NumberId.KEY_CLOSE_CALL), away, List.copyOf(walk), metal);
	}

	private static List<Variant> variants(YourNumbers n, GameData.Gem gem, GameData data) {
		List<Variant> out = new ArrayList<>();
		double total = 0;
		for (GameData.Layout layout : data.layoutsOf(gem.code())) {
			YourNumbers.LayoutNum num = n.layouts().get(layout.id());
			if (num != null) total += num.weight();
		}
		if (total <= 0) {
			Pace pace = pace(n, gem, n.get(NumberId.EFFICIENCY), data);
			return List.of(new Variant(null, 1, pace, time(n, pace, 0)));
		}
		for (GameData.Layout layout : data.layoutsOf(gem.code())) {
			YourNumbers.LayoutNum num = n.layouts().get(layout.id());
			if (num == null) continue;
			Pace pace = pace(n, gem, num.efficiency().value(), data);
			out.add(new Variant(layout.id(), num.weight() / total, pace, time(n, pace, num.route().value())));
		}
		return out;
	}

	private static Time time(YourNumbers n, Pace pace, double route) {
		double freeze = n.get(NumberId.FREEZE);
		double setup = Math.min(n.get(NumberId.SETUP), freeze);
		double mining = freeze - setup;
		double inside = freeze;
		double campfire = n.get(NumberId.CAMPFIRE);
		double own = pace.blocksPerSecond() / (1 + n.get(NumberId.SPREAD));
		double routeSeconds = Double.POSITIVE_INFINITY;
		if (route > 0 && own > 0) {
			routeSeconds = route / own;
			campfire = Math.max(0, Math.min(campfire, routeSeconds - mining));
			if (routeSeconds < mining) {
				mining = routeSeconds;
				inside = setup + mining;
			}
		}
		// the loop has the time per skip for every shaft, a mined one swaps it for its longer way back
		return new Time(inside, mining, Math.max(1, inside + n.get(NumberId.BACK_MINED) - n.get(NumberId.NOT_MINING)), campfire, routeSeconds);
	}

	private static Row mix(List<Row> rows, List<Variant> variants, double chance, double yellowUpTo, boolean priced) {
		Row first = rows.getFirst();
		List<Shaft> lapis = new ArrayList<>();
		Integer mineFrom = null;
		for (int k = 0; k <= MAX_CORPSES; k++) {
			double[] sum = new double[8];
			boolean campfire = true;
			for (int i = 0; i < rows.size(); i++) {
				Shaft shaft = rows.get(i).lapis().get(k);
				double w = variants.get(i).weight();
				double[] parts = {shaft.seconds(), shaft.fine(), shaft.gems(), shaft.other(), shaft.gain(), shaft.campfire() == null ? 0 : shaft.campfire(),
						shaft.extraSecond(), shaft.pristine()};
				for (int j = 0; j < parts.length; j++) sum[j] += w * parts[j];
				if (shaft.campfire() == null) campfire = false;
			}
			double away = 0;
			double route = 0;
			for (int i = 0; i < rows.size(); i++) {
				double w = variants.get(i).weight();
				away += w * rows.get(i).lapis().get(k).away();
				// a layout without a route limit is infinite, times a weight of 0 that's NaN
				if (w > 0) route += w * rows.get(i).lapis().get(k).route();
			}
			lapis.add(new Shaft(sum[0], sum[1], sum[2], sum[3], sum[4], campfire ? sum[5] : null, sum[6], sum[7], away, route));
			if (priced && sum[4] >= band(yellowUpTo, sum[2] + sum[3]) && mineFrom == null) mineFrom = k;
		}
		return new Row(first.gem(), first.ticks(), first.boostTicks(), first.perFine(), List.copyOf(lapis), mineFrom, chance);
	}

	private static Pace pace(YourNumbers n, GameData.Gem gem, double share, GameData data) {
		double ticks = n.get(YourNumbers.ticksOf(gem.strength()));
		double boostTicks = boostTicks(n, gem.strength(), ticks, data);
		return new Pace(gem, ticks, boostTicks, share * (1 + n.get(NumberId.SPREAD)) * perfect(n, ticks, boostTicks));
	}

	private static double[] fine(YourNumbers n, Pace pace, double mining, double perTier, double perCorpse) {
		double[] perLapis = new double[MAX_CORPSES + 1];
		for (int k = 0; k <= MAX_CORPSES; k++) {
			double flawed = n.get(NumberId.FLAWED) + perCorpse / 100 * k;
			perLapis[k] = pace.blocksPerSecond() * mining * n.get(NumberId.GEMS_PER_BLOCK) * (1 + (perTier - 1) * flawed) / (perTier * perTier);
		}
		return perLapis;
	}

	private static Row row(YourNumbers n, Pace pace, Time time, Double perFine, double chance, Loop loop) {
		double[] fine = fine(n, pace, time.mining(), loop.perTier(), loop.perCorpse());
		double fineDrops = loop.perTier() * loop.perTier();
		List<Shaft> lapis = new ArrayList<>();
		Integer mineFrom = null;
		for (int k = 0; k <= MAX_CORPSES; k++) {
			double gems = perFine == null ? 0 : fine[k] * perFine;
			double other = loop.otherPerSecond() * time.inside();
			double gain = gems + other - time.away() * loop.leaving();
			double extraRate = time.mining() <= 0 ? 0 : gems / time.mining() + loop.otherPerSecond();
			Double campfire = loop.campfireCost() == null ? null : time.campfire() * (extraRate - loop.leaving()) - loop.campfireCost();
			double blocks = pace.blocksPerSecond() * time.mining();
			double pristine = perFine == null ? 0
					: blocks * n.get(NumberId.GEMS_PER_BLOCK) * (loop.perTier() - 1) * loop.perCorpse() / 100 / fineDrops * perFine;
			lapis.add(new Shaft(time.inside(), fine[k], gems, other, gain, campfire, extraRate - loop.leaving(), pristine, time.away(), time.route()));
			if (perFine != null && gain >= band(loop.yellowUpTo(), gems + other) && mineFrom == null) mineFrom = k;
		}
		return new Row(pace.gem(), pace.ticks(), pace.boostTicks(), perFine, List.copyOf(lapis), mineFrom, chance);
	}

	public static double band(double yellowUpTo, double coins) {
		return NumberId.isShare(yellowUpTo) ? yellowUpTo * coins : yellowUpTo;
	}

	static double perfect(YourNumbers n, double ticks, double boostTicks) {
		double boost = n.get(NumberId.BOOST);
		return boost * 20 / boostTicks + (1 - boost) * 20 / ticks;
	}

	static double boostTicks(YourNumbers n, int strength, double ticks, GameData data) {
		return data.boostTicks(n.get(NumberId.BOOST_TICKS), strength, ticks);
	}

	public static double[] lapisChance(YourNumbers n, GameData data) {
		double lapis = n.get(NumberId.LAPIS_SHARE);
		double[] corpses = corpseChance(n, data);
		double[] chance = new double[corpses.length];
		for (int count = 0; count < corpses.length; count++) {
			for (int k = 0; k <= count; k++) {
				chance[k] += corpses[count] * choose(count, k) * Math.pow(lapis, k) * Math.pow(1 - lapis, count - k);
			}
		}
		return chance;
	}

	static double[] corpseChance(YourNumbers n, GameData data) {
		double extra = n.get(NumberId.EXTRA_CORPSE);
		double third = data.value("third_corpse");
		int base = (int) data.value("corpses_base");
		double[] corpses = new double[MAX_CORPSES + 1];
		corpses[base] = (1 - third) * (1 - extra);
		corpses[base + 1] = third * (1 - extra) + (1 - third) * extra;
		corpses[base + 2] = third * extra;
		return corpses;
	}

	static double expectedMetal(YourNumbers n, GameData data) {
		return expected(corpseChance(n, data)) - expected(lapisChance(n, data));
	}

	public static double expected(double[] chance) {
		double expected = 0;
		for (int k = 0; k < chance.length; k++) expected += k * chance[k];
		return expected;
	}

	static double typeChance(YourNumbers n, String code, GameData data) {
		double last = n.spawnShare(code);
		return last * n.get(NumberId.SPAWN_GEM) + (1 - last) * otherTypeChance(n, data);
	}

	public static double vanguardChance(YourNumbers n, GameData data) {
		return otherTypeChance(n, data);
	}

	private static double otherTypeChance(YourNumbers n, GameData data) {
		double types = data.value("shaft_types");
		if (n.spawnGem() == null) return 1 / types;
		return (1 - n.get(NumberId.SPAWN_GEM)) / (types - 1);
	}

	private record Option(String code, String layout, int lapis, double rate, double chance, double seconds) {
	}

	private static List<Step> walk(List<Option> options, double base, double cycle) {
		List<Option> sorted = new ArrayList<>(options);
		sorted.sort(Comparator.comparingDouble((Option o) -> -o.rate()));
		double coins = base;
		double time = cycle;
		List<Step> walk = new ArrayList<>();
		for (Option option : sorted) {
			coins += option.rate() * option.chance() * option.seconds();
			time += option.chance() * option.seconds();
			walk.add(new Step(option.code(), option.layout(), option.lapis(), option.rate(), option.chance(), option.seconds(), coins / time));
		}
		return walk;
	}

	private static double rate(List<Option> mined, double base, double cycle) {
		double coins = base;
		double time = cycle;
		for (Option option : mined) {
			coins += option.rate() * option.chance() * option.seconds();
			time += option.chance() * option.seconds();
		}
		return coins / time;
	}

	private static double choose(int n, int k) {
		double result = 1;
		for (int i = 1; i <= k; i++) result = result * (n - k + i) / i;
		return result;
	}
}
