package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Arrays;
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
	public static final int MAX_LAPIS = 4;

	private ShaftModel() {
	}

	// metal = the usual number of metal corpses you open next to that many Lapis, keys = their loot minus their keys
	public record Shaft(double seconds, double fine, double gems, double other, double gain, Double campfire, double extraSecond,
			double pristine, double away, double route, double metal, double keys, double pristineSecond) {
		public double coins() {
			return gems + other;
		}
	}

	public record Opened(double coins, double gain, double extraSecond) {
	}

	public record Row(GameData.Gem gem, double ticks, double boostTicks, Double perFine, List<Shaft> lapis, Integer mineFrom, double chance) {
		public Integer campfireFrom(ToDoubleFunction<Shaft> atLeast) {
			for (int k = 0; k < lapis.size(); k++) {
				Double campfire = lapis.get(k).campfire();
				if (campfire != null && campfire >= atLeast.applyAsDouble(lapis.get(k))) return k;
			}
			return null;
		}

		public Opened with(int lapis, double metal, double keys) {
			Shaft usual = this.lapis.get(lapis);
			double more = metal - usual.metal();
			double pristine = more * usual.pristine();
			return new Opened(usual.coins() + pristine, usual.gain() + pristine + (keys - usual.keys()),
					usual.extraSecond() + more * usual.pristineSecond());
		}

		public double insidePerHour() {
			Shaft none = lapis.getFirst();
			return none.coins() / none.seconds() * 3600;
		}
	}

	// coins per second: leaving = the best loop, every gain is against it, greenOnly = without the yellow shafts,
	// skipAll = only spawning
	public record Guide(double leaving, double greenOnly, double skipAll, double minedShare, double closeShare, double freeze,
			double campfire, double yellowUpTo, List<Row> rows, Map<String, Row> layouts, double[] lapisChance, Double campfireCost, double keyLoot,
			Map<String, Double> keyCosts, double keyBand, double away, List<Step> walk, MetalCorpses metal) {
		public Double keyGain(Row row, int lapis, String type) {
			Double key = keyCosts.get(type);
			if (key == null || row.perFine() == null) return null;
			return row.lapis().get(lapis).pristine() + keyLoot - key;
		}

		// with metal corpses a row without a Mine from can still be worth it at some counts
		public boolean skips(Row row) {
			if (row.mineFrom() != null) return false;
			if (!metal.opened()) return true;
			return row.lapis().stream().noneMatch(shaft -> shaft.gain() >= band(shaft)) && row.lapis().stream().anyMatch(shaft -> shaft.gain() < 0);
		}

		public Double keyGainSkipped(String type) {
			Double key = keyCosts.get(type);
			return key == null ? null : keyLoot - key;
		}

		public double band(Shaft shaft) {
			return band(shaft.coins());
		}

		public double band(double coins) {
			return ShaftModel.band(yellowUpTo, coins);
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

	public record Step(String code, String layout, int lapis, List<String> metal, double rate, double chance, double seconds, double loop) {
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

	private record Loop(double otherPerSecond, double perTier, double perCorpse, double yellowUpTo, Double campfireCost, double leaving,
			double[] metal, double eachKey) {
	}

	private record Corpses(int lapis, List<String> metal, double chance) {
	}

	public static Guide run(YourNumbers n, Map<String, Double> prices, Double campfireCost, Map<String, Double> keyCosts, boolean openMetal,
			GameData data) {
		double freeze = n.get(NumberId.FREEZE);
		double campfireSeconds = n.get(NumberId.CAMPFIRE);
		double perTier = GemYield.RECIPE;
		double perCorpse = n.get(NumberId.PRISTINE_PER_CORPSE);
		double otherPerSecond = n.get(NumberId.OTHER) / 60;
		double[] chance = lapisChance(n, data);
		MetalCorpses metal = openMetal ? MetalCorpses.of(n.get(NumberId.KEY_LOOT), keyCosts) : MetalCorpses.NONE;
		List<Corpses> corpses = corpses(n, metal, chance, data);
		double yellowUpTo = n.get(NumberId.CLOSE_CALL);

		Map<GameData.Gem, List<Variant>> variants = new LinkedHashMap<>();
		for (GameData.Gem gem : data.gems()) variants.put(gem, variants(n, gem, data));

		List<Option> options = new ArrayList<>();
		variants.forEach((gem, list) -> {
			Double perFine = prices.get(gem.code());
			if (perFine == null) return;
			double type = typeChance(n, gem.code(), data);
			for (Variant variant : list) {
				for (Corpses c : corpses) {
					double fine = fine(n, variant.pace(), variant.time().mining(), perTier, perCorpse, c.lapis() + c.metal().size());
					double coins = fine * perFine + otherPerSecond * variant.time().inside() + metal.of(c.metal());
					options.add(new Option(gem.code(), variant.layout(), c.lapis(), c.metal(), coins / variant.time().away(),
							type * variant.weight() * c.chance(), variant.time().away()));
				}
			}
		});
		// assumes you loot the Lapis corpses of a shaft you skip too. Vanguard shafts have none
		double base = n.get(NumberId.COINS_PER_SPAWN) + n.get(NumberId.LAPIS_LOOT) * expectedLapis(chance) * (1 - vanguardChance(n, data));
		double cycle = Math.max(1, n.get(NumberId.SPAWN) + n.get(NumberId.NOT_MINING));
		List<Step> walk = walk(options, base, cycle);
		double leaving = base / cycle;
		for (Step step : walk) leaving = Math.max(leaving, step.loop());

		Loop loop = new Loop(otherPerSecond, perTier, perCorpse, yellowUpTo, campfireCost, leaving,
				metal.opened() ? usualMetal(n, data) : new double[MAX_LAPIS + 1], metal.average());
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
			for (Corpses c : corpses) {
				// each layout gets its own verdict, like on the HUD. the cell's colour is their average
				for (Row layout : own) {
					double keys = metal.of(c.metal());
					double seconds = layout.lapis().get(c.lapis()).away();
					Opened shaft = layout.with(c.lapis(), c.metal().size(), keys);
					double share = layout.chance() * c.chance();
					if (shaft.gain() >= band(yellowUpTo, shaft.coins())) {
						minedShare += share;
						green.add(new Option(gem.code(), null, c.lapis(), c.metal(), (shaft.coins() + keys) / seconds, share, seconds));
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

	// with metal corpses a cell can be worse than the one before it, less metal next to more Lapis
	private static Integer mineFrom(List<Shaft> lapis, double yellowUpTo) {
		Integer from = null;
		for (int k = MAX_LAPIS; k >= 0 && lapis.get(k).gain() >= band(yellowUpTo, lapis.get(k).coins()); k--) from = k;
		return from;
	}

	private static Row mix(List<Row> rows, List<Variant> variants, double chance, double yellowUpTo, boolean priced) {
		Row first = rows.getFirst();
		List<Shaft> lapis = new ArrayList<>();
		for (int k = 0; k <= MAX_LAPIS; k++) {
			double[] sum = new double[11];
			boolean campfire = true;
			for (int i = 0; i < rows.size(); i++) {
				Shaft shaft = rows.get(i).lapis().get(k);
				double w = variants.get(i).weight();
				double[] parts = {shaft.seconds(), shaft.fine(), shaft.gems(), shaft.other(), shaft.gain(), shaft.campfire() == null ? 0 : shaft.campfire(),
						shaft.extraSecond(), shaft.pristine(), shaft.metal(), shaft.keys(), shaft.pristineSecond()};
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
			lapis.add(new Shaft(sum[0], sum[1], sum[2], sum[3], sum[4], campfire ? sum[5] : null, sum[6], sum[7], away, route, sum[8], sum[9], sum[10]));
		}
		return new Row(first.gem(), first.ticks(), first.boostTicks(), first.perFine(), List.copyOf(lapis), priced ? mineFrom(lapis, yellowUpTo) : null, chance);
	}

	private static Pace pace(YourNumbers n, GameData.Gem gem, double share, GameData data) {
		double ticks = n.get(YourNumbers.ticksOf(gem.strength()));
		double boostTicks = boostTicks(n, gem.strength(), ticks, data);
		return new Pace(gem, ticks, boostTicks, share * (1 + n.get(NumberId.SPREAD)) * perfect(n, ticks, boostTicks));
	}

	private static double fine(YourNumbers n, Pace pace, double mining, double perTier, double perCorpse, double corpses) {
		double flawed = n.get(NumberId.FLAWED) + perCorpse / 100 * corpses;
		return pace.blocksPerSecond() * mining * n.get(NumberId.GEMS_PER_BLOCK) * (1 + (perTier - 1) * flawed) / (perTier * perTier);
	}

	private static Row row(YourNumbers n, Pace pace, Time time, Double perFine, double chance, Loop loop) {
		double fineDrops = loop.perTier() * loop.perTier();
		List<Shaft> lapis = new ArrayList<>();
		for (int k = 0; k <= MAX_LAPIS; k++) {
			double metal = loop.metal()[k];
			double keys = metal * loop.eachKey();
			double fine = fine(n, pace, time.mining(), loop.perTier(), loop.perCorpse(), k + metal);
			double gems = perFine == null ? 0 : fine * perFine;
			double other = loop.otherPerSecond() * time.inside();
			double gain = gems + other - time.away() * loop.leaving() + keys;
			double extraRate = time.mining() <= 0 ? 0 : gems / time.mining() + loop.otherPerSecond();
			Double campfire = loop.campfireCost() == null ? null : time.campfire() * (extraRate - loop.leaving()) - loop.campfireCost();
			double blocks = pace.blocksPerSecond() * time.mining();
			double pristine = perFine == null ? 0
					: blocks * n.get(NumberId.GEMS_PER_BLOCK) * (loop.perTier() - 1) * loop.perCorpse() / 100 / fineDrops * perFine;
			lapis.add(new Shaft(time.inside(), fine, gems, other, gain, campfire, extraRate - loop.leaving(), pristine, time.away(), time.route(),
					metal, keys, time.mining() <= 0 ? 0 : pristine / time.mining()));
		}
		return new Row(pace.gem(), pace.ticks(), pace.boostTicks(), perFine, List.copyOf(lapis), perFine == null ? null : mineFrom(lapis, loop.yellowUpTo()), chance);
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
		double[][] both = corpseChance(n, data);
		double[] chance = new double[MAX_LAPIS + 1];
		for (int k = 0; k <= MAX_LAPIS; k++) for (double each : both[k]) chance[k] += each;
		return chance;
	}

	// [Lapis][metal]
	static double[][] corpseChance(YourNumbers n, GameData data) {
		double extra = n.get(NumberId.EXTRA_CORPSE);
		double third = data.value("third_corpse");
		double lapis = n.get(NumberId.LAPIS_SHARE);
		int base = (int) data.value("corpses_base");
		double[] corpses = new double[base + 3];
		corpses[base] = (1 - third) * (1 - extra);
		corpses[base + 1] = third * (1 - extra) + (1 - third) * extra;
		corpses[base + 2] = third * extra;
		double[][] chance = new double[MAX_LAPIS + 1][corpses.length];
		for (int count = base; count < corpses.length; count++) {
			for (int k = 0; k <= Math.min(count, MAX_LAPIS); k++) {
				chance[k][count - k] = corpses[count] * choose(count, k) * Math.pow(lapis, k) * Math.pow(1 - lapis, count - k);
			}
		}
		return chance;
	}

	private static List<Corpses> corpses(YourNumbers n, MetalCorpses metal, double[] lapis, GameData data) {
		List<Corpses> out = new ArrayList<>();
		double[][] both = corpseChance(n, data);
		for (int k = 0; k <= MAX_LAPIS; k++) {
			if (!metal.opened()) {
				out.add(new Corpses(k, List.of(), lapis[k]));
				continue;
			}
			for (int m = 0; m < both[k].length; m++) {
				for (int umber = 0; umber <= m && both[k][m] > 0; umber++) {
					out.add(new Corpses(k, MetalCorpses.types(umber, m - umber), both[k][m] * choose(m, umber) * Math.pow(MetalCorpses.UMBER_SHARE, m)));
				}
			}
		}
		return out;
	}

	private static double[] usualMetal(YourNumbers n, GameData data) {
		return Arrays.stream(corpseChance(n, data)).mapToDouble(ShaftModel::mean).toArray();
	}

	// the average count, chance[count] doesn't have to add up to 1
	static double mean(double[] chance) {
		double sum = 0;
		double all = 0;
		for (int count = 0; count < chance.length; count++) {
			sum += count * chance[count];
			all += chance[count];
		}
		return all <= 0 ? 0 : sum / all;
	}

	public static double expectedLapis(double[] chance) {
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

	private record Option(String code, String layout, int lapis, List<String> metal, double rate, double chance, double seconds) {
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
			walk.add(new Step(option.code(), option.layout(), option.lapis(), option.metal(), option.rate(), option.chance(), option.seconds(), coins / time));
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
