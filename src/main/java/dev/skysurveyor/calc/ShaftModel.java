package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

// which shafts are worth mining (Docs/calculator-design.md, research/11 sections 3, 4, 17)
// gain = what a shaft makes - the minutes it takes x what ur whole loop makes per minute w/ the best rule
public final class ShaftModel {
	// lapis counts 0 to 4
	public static final int MAX_LAPIS = 4;

	private ShaftModel() {
	}

	// per lapis count. fine = gem fine, coins = gems + other drops. extraSecond = a second past the freeze against leaving
	// pristine = what one more looted corpse adds to the gems, mined from the start
	public record Shaft(double seconds, double blocks, double fine, double gems, double other, double gain, double campfire,
			double extraSecond, double pristine) {
		public double coins() {
			return gems + other;
		}
	}

	// perFine null = no price, its row says so
	public record Row(GameData.Gem gem, double ticks, double boostTicks, Double perFine, List<Shaft> lapis, Integer mineFrom) {
		// first lapis count where mining it gains at least this much over leaving. null = never
		public Integer gainFrom(double atLeast) {
			for (int k = 0; k < lapis.size(); k++) {
				if (lapis.get(k).gain() >= atLeast) return k;
			}
			return null;
		}

		// first lapis count where one campfire gains at least this much, it only goes up w/ lapis. null = never
		public Integer campfireFrom(double atLeast) {
			for (int k = 0; k < lapis.size(); k++) {
				if (lapis.get(k).campfire() >= atLeast) return k;
			}
			return null;
		}

		// coins per hour inside w/ 0 lapis
		public double insidePerHour() {
			Shaft none = lapis.getFirst();
			return none.coins() / none.seconds() * 3600;
		}
	}

	// leaving = coins per second of the whole loop w/ the best rule
	// keyCosts = corpse type -> its key, missing = no price. keyBand = the close call band for a key corpse
	// away = seconds a mined shaft takes out of the loop: inside + the way back after it
	public record Guide(double leaving, double jasperOnly, double minedShare, double freeze, double campfire, double band, List<Row> rows,
			double[] lapisChance, double campfireCost, double keyLoot, Map<String, Double> keyCosts, double keyBand, double away) {
		// a key corpse looted at the start: its loot + the pristine on the whole shaft - the key. null = no key price
		// the same at every lapis count: one more corpse adds the same flawed share whatever was looted before
		public Double keyGain(Row row, int lapis, String type) {
			Double key = keyCosts.get(type);
			if (key == null || row.perFine() == null) return null;
			return row.lapis().get(lapis).pristine() + keyLoot - key;
		}

		// in a shaft u skip theres nothing left to mine: loot - key, no pristine. null = no key price
		public Double keyGainSkipped(String type) {
			Double key = keyCosts.get(type);
			return key == null ? null : keyLoot - key;
		}

		public double perHour(double perSecond) {
			return perSecond * 3600;
		}

		public Row row(String code) {
			return rows.stream().filter(r -> r.gem().code().equals(code)).findFirst().orElse(null);
		}
	}

	// prices: gem code -> coins per fine at the players sell settings. campfire = its cost, null = no price
	public static Guide run(YourNumbers n, Map<String, Double> prices, Double campfireCost, GameData data) {
		return run(n, prices, campfireCost, Map.of(), data);
	}

	public static Guide run(YourNumbers n, Map<String, Double> prices, Double campfireCost, Map<String, Double> keyCosts, GameData data) {
		double freeze = n.get(NumberId.FREEZE);
		double campfireSeconds = n.get(NumberId.CAMPFIRE);
		double setup = Math.min(n.get(NumberId.SETUP), freeze);
		double mining = freeze - setup;
		// the cycle below has NOT_MINING for every shaft: a skipped ones time inside + its short way back. a mined one has
		// its own, longer way back instead
		double away = Math.max(1, freeze + n.get(NumberId.BACK_MINED) - n.get(NumberId.NOT_MINING));
		double share = timeMining(n, data);
		double perTier = data.value("per_tier");
		double fineDrops = perTier * perTier;
		double otherPerSecond = n.get(NumberId.OTHER) / 60;
		double[] chance = lapisChance(n, data);

		record Pace(GameData.Gem gem, double ticks, double boostTicks, double blocksPerSecond) {
		}
		List<Pace> paces = new ArrayList<>();
		for (GameData.Gem gem : data.gems()) {
			double ticks = n.get(YourNumbers.ticksOf(gem.strength()));
			double boostTicks = boostTicks(n, gem.strength(), ticks, data);
			paces.add(new Pace(gem, ticks, boostTicks, share * (1 + n.get(NumberId.SPREAD)) * perfect(n, ticks, boostTicks, n.get(NumberId.LOST_TICKS))));
		}

		// what each shaft makes, lapis 0 to 4
		List<double[]> fine = new ArrayList<>();
		for (Pace pace : paces) {
			double[] perLapis = new double[MAX_LAPIS + 1];
			for (int k = 0; k <= MAX_LAPIS; k++) {
				double flawed = n.get(NumberId.FLAWED) + n.get(NumberId.PER_CORPSE) / 100 * k;
				perLapis[k] = pace.blocksPerSecond() * mining * n.get(NumberId.GEMS_PER_BLOCK) * (1 + (perTier - 1) * flawed) / fineDrops;
			}
			fine.add(perLapis);
		}

		// options: a gem w/ k lapis, its coins per second inside + how often it comes
		record Option(String code, double rate, double chance) {
		}
		List<Option> options = new ArrayList<>();
		for (int i = 0; i < paces.size(); i++) {
			Pace pace = paces.get(i);
			Double perFine = prices.get(pace.gem().code());
			if (perFine == null) continue;
			double type = typeChance(n, pace.gem().code(), data);
			for (int k = 0; k <= MAX_LAPIS; k++) {
				double coins = fine.get(i)[k] * perFine + otherPerSecond * freeze;
				options.add(new Option(pace.gem().code(), coins / away, type * chance[k]));
			}
		}
		double expectedLapis = 0;
		for (int k = 0; k <= MAX_LAPIS; k++) expectedLapis += k * chance[k];
		double base = n.get(NumberId.COINS_PER_SPAWN) + n.get(NumberId.LAPIS_LOOT) * expectedLapis;
		double cycle = n.get(NumberId.SPAWN) + n.get(NumberId.NOT_MINING);
		double leaving = best(options.stream().map(o -> new double[] {o.rate(), o.chance()}).toList(), base, cycle, away);
		List<double[]> jasper = options.stream().filter(o -> o.code().equals("JASP")).map(o -> new double[] {o.rate(), o.chance()}).toList();
		double jasperOnly = rate(jasper, base, cycle, away);

		double band = n.get(NumberId.CLOSE_CALL);
		double campfireCostOr = campfireCost == null ? 0 : campfireCost;
		List<Row> rows = new ArrayList<>();
		double minedShare = 0;
		for (int i = 0; i < paces.size(); i++) {
			Pace pace = paces.get(i);
			Double perFine = prices.get(pace.gem().code());
			List<Shaft> lapis = new ArrayList<>();
			Integer mineFrom = null;
			double type = typeChance(n, pace.gem().code(), data);
			for (int k = 0; k <= MAX_LAPIS; k++) {
				double gems = perFine == null ? 0 : fine.get(i)[k] * perFine;
				double other = otherPerSecond * freeze;
				double gain = gems + other - away * leaving;
				// the extra minutes are all mining, no setup in them (research/11 section 17, v6)
				double extraRate = mining <= 0 ? 0 : gems / mining + otherPerSecond;
				double campfire = campfireSeconds * (extraRate - leaving) - campfireCostOr;
				double blocks = pace.blocksPerSecond() * mining;
				double pristine = perFine == null ? 0
						: blocks * n.get(NumberId.GEMS_PER_BLOCK) * (perTier - 1) * n.get(NumberId.PER_CORPSE) / 100 / fineDrops * perFine;
				lapis.add(new Shaft(freeze, blocks, fine.get(i)[k], gems, other, gain, campfire, extraRate - leaving, pristine));
				if (perFine != null && gain >= band && mineFrom == null) mineFrom = k;
				if (perFine != null && gain >= 0) minedShare += type * chance[k];
			}
			rows.add(new Row(pace.gem(), pace.ticks(), pace.boostTicks(), perFine, List.copyOf(lapis), mineFrom));
		}
		return new Guide(leaving, jasperOnly, minedShare, freeze, campfireSeconds, band, List.copyOf(rows), chance, campfireCostOr,
				n.get(NumberId.KEY_LOOT), Map.copyOf(keyCosts), n.get(NumberId.KEY_CLOSE_CALL), away);
	}

	// blocks a second nonstop: boost time + the rest, each w/ the ticks lost per block on top (research/11 section 17)
	static double perfect(YourNumbers n, double ticks, double boostTicks, double lost) {
		double boost = n.get(NumberId.BOOST);
		return boost * 20 / (boostTicks + lost) + (1 - boost) * 20 / (ticks + lost);
	}

	// efficiency counts blocks against pure ticks. the share of time really mining takes the lost ticks back out
	// measured on the gems u mine most, the strongest w/ a tracked number
	static double timeMining(YourNumbers n, GameData data) {
		int reference = data.strengths().getFirst();
		int basis = -1;
		for (int strength : data.strengths()) {
			YourNumbers.Num ticks = n.num(YourNumbers.ticksOf(strength));
			if (ticks.basis() > basis) {
				basis = ticks.basis();
				reference = strength;
			}
		}
		double ticks = n.get(YourNumbers.ticksOf(reference));
		double boostTicks = boostTicks(n, reference, ticks, data);
		return n.get(NumberId.EFFICIENCY) * perfect(n, ticks, boostTicks, 0) / perfect(n, ticks, boostTicks, n.get(NumberId.LOST_TICKS));
	}

	// boost ticks are for the strongest gems, the rest scale w/ strength. never more than outside boost
	static double boostTicks(YourNumbers n, int strength, double ticks, GameData data) {
		int strongest = data.strengths().getFirst();
		double scaled = Math.max(data.value("min_ticks"), Math.floor(n.get(NumberId.BOOST_TICKS) * strength / strongest + 0.5));
		return Math.min(ticks, scaled);
	}

	// chance of 0 to 4 lapis in a shaft: 2 corpses, 50% a 3rd, the extra corpse perks one more (research/11 section 10)
	public static double[] lapisChance(YourNumbers n, GameData data) {
		double extra = n.get(NumberId.EXTRA_CORPSE);
		double third = data.value("third_corpse");
		double lapis = n.get(NumberId.LAPIS_SHARE);
		int base = (int) data.value("corpses_base");
		double[] corpses = new double[base + 3];
		corpses[base] = (1 - third) * (1 - extra);
		corpses[base + 1] = third * (1 - extra) + (1 - third) * extra;
		corpses[base + 2] = third * extra;
		double[] chance = new double[MAX_LAPIS + 1];
		for (int count = base; count < corpses.length; count++) {
			for (int k = 0; k <= Math.min(count, MAX_LAPIS); k++) {
				chance[k] += corpses[count] * choose(count, k) * Math.pow(lapis, k) * Math.pow(1 - lapis, count - k);
			}
		}
		return chance;
	}

	// ur spawn gem comes this often, every other type shares the rest (last block rule, research/14)
	static double typeChance(YourNumbers n, String code, GameData data) {
		double types = data.value("shaft_types");
		double spawnGem = n.get(NumberId.SPAWN_GEM);
		if (n.spawnGem() == null) return 1 / types;
		return code.equals(n.spawnGem()) ? spawnGem : (1 - spawnGem) / (types - 1);
	}

	// mine every option at or above a rate, the rate that gives the most. options = {rate, chance}
	static double best(List<double[]> options, double base, double cycle, double seconds) {
		List<double[]> sorted = new ArrayList<>(options);
		sorted.sort(Comparator.comparingDouble((double[] o) -> -o[0]));
		double coins = base;
		double time = cycle;
		double best = base / cycle;
		for (double[] option : sorted) {
			coins += option[0] * option[1] * seconds;
			time += option[1] * seconds;
			best = Math.max(best, coins / time);
		}
		return best;
	}

	// mine exactly these
	static double rate(List<double[]> mined, double base, double cycle, double seconds) {
		double coins = base;
		double time = cycle;
		for (double[] option : mined) {
			coins += option[0] * option[1] * seconds;
			time += option[1] * seconds;
		}
		return coins / time;
	}

	private static double choose(int n, int k) {
		double result = 1;
		for (int i = 1; i <= k; i++) result = result * (n - k + i) / i;
		return result;
	}
}
