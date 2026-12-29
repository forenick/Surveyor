package dev.skysurveyor.progression;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import dev.skysurveyor.calc.ColdModel;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.journal.GemYield;

public final class StatMap {
	private StatMap() {
	}

	// null = not measured, the player's shaft numbers stand in
	// carry = leftover break time goes to the next block, else whole ticks. lost = keep the ticks lost per block
	public record Context(boolean carry, double fiesta, Double coldShaft, double coldTunnel, Double gpbTunnel, double gemShare, Double handShare,
			Double speedTunnel, double pityBlock, double chance, int boostLevel, double boostGemSpeed, Double flawedTunnel, Double boostTunnel,
			Double boostRate, boolean lost, double wholeX) {
		static final Context START = new Context(true, 1, null, 0, null, 1, null, null, 0, 0, 1, 0, null, null, null, true, 0);

		Context withStart(double coldTunnel, double pityBlock, double chance, int boostLevel, double boostGemSpeed) {
			return new Context(carry, fiesta, coldShaft, coldTunnel, gpbTunnel, gemShare, handShare, speedTunnel, pityBlock, chance, boostLevel, boostGemSpeed,
					flawedTunnel, boostTunnel, boostRate, lost, wholeX);
		}

		public Context withBoost(int level, double gemSpeed) {
			return new Context(carry, fiesta, coldShaft, coldTunnel, gpbTunnel, gemShare, handShare, speedTunnel, pityBlock, chance, level, gemSpeed,
					flawedTunnel, boostTunnel, boostRate, lost, wholeX);
		}

		public Context withFiesta(double value) {
			return new Context(carry, value, coldShaft, coldTunnel, gpbTunnel, gemShare, handShare, speedTunnel, pityBlock, chance, boostLevel, boostGemSpeed,
					flawedTunnel, boostTunnel, boostRate, lost, wholeX);
		}

		public Context withTunnel(Double coldShaft, double coldTunnel, Double gpbTunnel, Double handShare, Double speedTunnel, Double boostTunnel,
				Double boostRate) {
			return new Context(carry, fiesta, coldShaft, coldTunnel, gpbTunnel, gemShare, handShare, speedTunnel, pityBlock, chance, boostLevel, boostGemSpeed,
					flawedTunnel, boostTunnel, boostRate, lost, wholeX);
		}

		public Context withGemShare(double value) {
			return new Context(carry, fiesta, coldShaft, coldTunnel, gpbTunnel, value, handShare, speedTunnel, pityBlock, chance, boostLevel, boostGemSpeed,
					flawedTunnel, boostTunnel, boostRate, lost, wholeX);
		}

		Context afterGems(YourNumbers before, Map<String, Double> stats, Upgrades.Game game) {
			Sides s = split(stats);
			double gems = moreGems(before, s, this, game);
			double gpb = perBlock(before, this) * byFortune(before, s, this, game);
			return new Context(carry, fiesta, coldShaft, coldTunnel, gpb, gemShare * gems / (1 + gemShare * (gems - 1)), handShare, speedTunnel, pityBlock,
					chance, boostLevel, boostGemSpeed + s.shaft("gem_speed"), flawedTunnel, boostTunnel, boostRate, lost, wholeX);
		}

		public Context withTicks(boolean carry, boolean lost, double wholeX) {
			return new Context(carry, fiesta, coldShaft, coldTunnel, gpbTunnel, gemShare, handShare, speedTunnel, pityBlock, chance, boostLevel, boostGemSpeed,
					flawedTunnel, boostTunnel, boostRate, lost, wholeX);
		}
	}

	record Sides(Map<String, Double> shaft, Map<String, Double> tunnel) {
		double shaft(String stat) {
			return shaft.getOrDefault(stat, 0.0);
		}

		double tunnel(String stat) {
			return tunnel.getOrDefault(stat, 0.0);
		}
	}

	static Sides split(Map<String, Double> stats) {
		Map<String, Double> shaft = new LinkedHashMap<>();
		Map<String, Double> tunnel = new LinkedHashMap<>();
		stats.forEach((key, x) -> {
			String name = Upgrades.name(key);
			if (!key.startsWith(Upgrades.TUNNEL)) shaft.merge(name, x, Double::sum);
			if (!key.startsWith(Upgrades.SHAFT)) tunnel.merge(name, x, Double::sum);
		});
		return new Sides(shaft, tunnel);
	}

	public static YourNumbers apply(YourNumbers n, Map<String, Double> stats, Context c, Upgrades.Game game, GameData data) {
		Sides s = split(stats);
		Map<NumberId, Double> v = new EnumMap<>(NumberId.class);
		for (NumberId id : NumberId.values()) {
			if (n.num(id) != null) v.put(id, n.get(id));
		}
		Map<NumberId, Double> old = new EnumMap<>(v);
		int strongest = data.strengths().getFirst();
		double minTicks = data.value("min_ticks");

		double coldShaft = c.coldShaft() == null ? meanCold(n) : c.coldShaft();
		v.put(NumberId.GEMS_PER_BLOCK, v.get(NumberId.GEMS_PER_BLOCK) + game.baseDrops() * fortune(s.shaft(), coldShaft, c) / 100);
		v.put(NumberId.COINS_PER_SPAWN, v.get(NumberId.COINS_PER_SPAWN) * (1 + c.gemShare() * (moreGems(n, s, c, game) - 1)));
		v.put(NumberId.FLAWED, Math.max(0, v.get(NumberId.FLAWED) + s.shaft("pristine") / 100));
		// unconfirmed: 1 Gemstone Spread taken as 1% more blocks
		v.put(NumberId.SPREAD, Math.max(0, v.get(NumberId.SPREAD) + s.shaft("gemstone_spread") / 100));
		double exposure = ColdModel.exposure(v.get(NumberId.FREEZE));
		double perPoint = (ColdModel.perCold(1) - ColdModel.perCold(0)) * ColdModel.FREEZE_COLD;
		exposure += perPoint * s.shaft("cold_resistance") + exposure / 100 * s.shaft("cold_saved");
		v.put(NumberId.FREEZE, ColdModel.seconds(exposure));
		v.put(NumberId.CAMPFIRE, ColdModel.campfireSeconds(v.get(NumberId.FREEZE), 1));
		double ds = s.shaft("mining_speed");
		double dg = s.shaft("gem_speed");
		double boostTicks = realBoostTicks(v, strongest, c, game, minTicks);
		if (ds != 0 || dg != 0) {
			for (int strength : data.strengths()) {
				NumberId ticks = YourNumbers.ticksOf(strength);
				v.put(ticks, faster(v.get(ticks), strength, ds + dg, c.carry(), minTicks));
			}
			boostTicks = faster(boostTicks, strongest, game.boostX(c.boostLevel()) * ds + dg, c.carry(), 0);
			v.put(NumberId.BOOST_TICKS, Math.max(minTicks, boostTicks));
		}
		int level = c.boostLevel();
		int up = (int) s.shaft("msb_level");
		double boostTunnel = c.boostTunnel() == null ? v.get(NumberId.BOOST) : c.boostTunnel();
		double boostTunnel2 = boostTunnel;
		double ratio = c.boostRate() == null ? tunnelBoostRate(old, s, c, game, data) : c.boostRate();
		if (up != 0 && game.hasLevel(level + up)) {
			double more = game.boostSeconds(level + up) / game.boostSeconds(level);
			boostTunnel2 = Math.min(1, boostTunnel2 * more);
			v.put(NumberId.BOOST, Math.min(1, v.get(NumberId.BOOST) * more));
			double gemSpeed = c.boostGemSpeed() + dg;
			double stat = (speedOf(strongest, boostTicks) - gemSpeed) / game.boostX(level);
			boostTicks = speedOf(strongest, stat * game.boostX(level + up) + gemSpeed);
			v.put(NumberId.BOOST_TICKS, Math.max(minTicks, boostTicks));
		}
		double cut = s.shaft("cooldown_reduction") / 100;
		if (cut != 0) {
			v.put(NumberId.BOOST, Math.min(1, v.get(NumberId.BOOST) / (1 - cut)));
			boostTunnel2 = Math.min(1, boostTunnel2 / (1 - cut));
		}
		v.put(NumberId.EXTRA_CORPSE, Math.min(1, v.get(NumberId.EXTRA_CORPSE) + s.tunnel("extra_corpse_chance") / 100));

		YourNumbers out = n;
		Map<String, LayoutNum> layouts = n.layouts();
		if (c.lost() && paceMoved(old, v)) {
			v.put(NumberId.EFFICIENCY, rebase(old.get(NumberId.EFFICIENCY), old, v, strongest, data));
			layouts = rebase(layouts, old, v, data);
		}
		double spawn = v.get(NumberId.SPAWN);
		double dt = s.tunnel("mining_speed") + s.tunnel("gem_speed");
		if (dt != 0) spawn *= spawnFactor(dt, old, v, c, strongest);
		if (boostTunnel2 != boostTunnel) spawn *= (boostTunnel * ratio + 1 - boostTunnel) / (boostTunnel2 * ratio + 1 - boostTunnel2);
		double chance = s.tunnel("shaft_chance");
		if (chance != 0) {
			double blocks = blocksToPortal(c.chance() + chance / 100, c.pityBlock(), game) / blocksToPortal(c.chance(), c.pityBlock(), game);
			spawn *= blocks;
			// fewer blocks to the portal also means fewer gems mined on the way
			v.put(NumberId.COINS_PER_SPAWN, v.get(NumberId.COINS_PER_SPAWN) * blocks);
		}
		v.put(NumberId.SPAWN, spawn);

		for (Map.Entry<NumberId, Double> e : v.entrySet()) {
			if (!e.getValue().equals(old.get(e.getKey()))) out = out.withNum(e.getKey(), with(n.num(e.getKey()), e.getValue()));
		}
		return out.withLayouts(layouts);
	}

	private static boolean paceMoved(Map<NumberId, Double> old, Map<NumberId, Double> now) {
		for (NumberId id : new NumberId[] {NumberId.TICKS_4000, NumberId.TICKS_3500, NumberId.TICKS_3000, NumberId.TICKS_2500, NumberId.BOOST_TICKS,
				NumberId.BOOST}) {
			if (!now.get(id).equals(old.get(id))) return true;
		}
		return false;
	}

	// how much faster a boost mines in the tunnels, where shaft only speed doesn't count
	private static double tunnelBoostRate(Map<NumberId, Double> old, Sides s, Context c, Upgrades.Game game, GameData data) {
		double ds = s.tunnel("mining_speed");
		double dg = s.tunnel("gem_speed");
		double ticks = old.get(NumberId.TICKS_4000);
		if (ds == 0 && dg == 0) return ticks / old.get(NumberId.BOOST_TICKS);
		int strongest = data.strengths().getFirst();
		double minTicks = data.value("min_ticks");
		double boosted = faster(realBoostTicks(old, strongest, c, game, minTicks), strongest, game.boostX(c.boostLevel()) * ds + dg, c.carry(), 0);
		return faster(ticks, strongest, ds + dg, c.carry(), minTicks) / Math.max(minTicks, boosted);
	}

	private static double spawnFactor(double moreSpeed, Map<NumberId, Double> old, Map<NumberId, Double> now, Context c, int strongest) {
		double hand = c.handShare() == null ? 1 - now.get(NumberId.BOOST) : c.handShare();
		double speed = c.speedTunnel() == null ? speedOf(strongest, old.get(NumberId.TICKS_4000)) : c.speedTunnel();
		double x = c.carry() ? moreSpeed / speed : c.wholeX();
		return 1 - hand * x / (1 + x);
	}

	private static Map<String, LayoutNum> rebase(Map<String, LayoutNum> layouts, Map<NumberId, Double> old, Map<NumberId, Double> now, GameData data) {
		Map<String, LayoutNum> moved = new LinkedHashMap<>();
		layouts.forEach((id, layout) -> {
			GameData.Layout l = data.layout(id);
			GameData.Gem gem = l == null ? null : data.gem(l.gem());
			if (gem == null) {
				moved.put(id, layout);
				return;
			}
			double eff = rebase(layout.efficiency().value(), old, now, gem.strength(), data);
			moved.put(id, new LayoutNum(with(layout.efficiency(), eff), layout.route(), layout.weight(), layout.seen(), layout.gemShafts(), layout.preset()));
		});
		return moved;
	}

	private static double byFortune(YourNumbers n, Sides s, Context c, Upgrades.Game game) {
		return 1 + game.baseDrops() * fortune(s.tunnel(), c.coldTunnel(), c) / 100 / perBlock(n, c);
	}

	private static double perBlock(YourNumbers n, Context c) {
		return c.gpbTunnel() == null ? n.get(NumberId.GEMS_PER_BLOCK) : c.gpbTunnel();
	}

	// how many times the gems of a spawn, in Rough
	private static double moreGems(YourNumbers n, Sides s, Context c, Upgrades.Game game) {
		double flawed = c.flawedTunnel() == null ? n.get(NumberId.FLAWED) : c.flawedTunnel();
		double tiers = GemYield.RECIPE - 1;
		return byFortune(n, s, c, game) * (1 + tiers * s.tunnel("pristine") / 100 / (1 + tiers * flawed));
	}

	private static double fortune(Map<String, Double> side, double cold, Context c) {
		return (side.getOrDefault("mining_fortune", 0.0) + side.getOrDefault("fortune_per_cold", 0.0) * cold) * c.fiesta()
				+ side.getOrDefault("gemstone_fortune", 0.0);
	}

	static double meanCold(YourNumbers n) {
		double sum = 0;
		double[] colds = colds(n);
		for (double cold : colds) sum += cold;
		return sum / colds.length;
	}

	// Cold over a shaft mined at an even pace until you freeze
	private static double[] colds(YourNumbers n) {
		double freeze = n.get(NumberId.FREEZE);
		double setup = Math.min(n.get(NumberId.SETUP), freeze);
		double perCold = ColdModel.exposure(freeze) / ColdModel.FREEZE_COLD;
		double[] out = new double[400];
		for (int i = 0; i < out.length; i++) out[i] = ColdModel.exposure(setup + (freeze - setup) * (i + 0.5) / out.length) / perCold;
		return out;
	}

	// stretched to the tracked average, which leaving early lowers and a campfire raises. the Cold you start
	// mining at stays, or a long setup would hand out blocks at a Cold you never mined at
	static double[] shaftColds(YourNumbers n, Context c) {
		double[] out = colds(n);
		if (c.coldShaft() == null) return out;
		double mean = meanCold(n);
		double start = Math.min(out[0], c.coldShaft());
		double stretch = mean > out[0] ? (c.coldShaft() - start) / (mean - out[0]) : 0;
		double first = out[0];
		for (int i = 0; i < out.length; i++) out[i] = start + (out[i] - first) * stretch;
		return out;
	}

	// at the cap a boost is faster than it shows, so read it from the normal ticks: less gear can slow it down
	private static double realBoostTicks(Map<NumberId, Double> v, int strongest, Context c, Upgrades.Game game, double minTicks) {
		double shown = v.get(NumberId.BOOST_TICKS);
		if (shown > minTicks) return shown;
		double stat = speedOf(strongest, v.get(NumberId.TICKS_4000)) - c.boostGemSpeed();
		return Math.min(shown, speedOf(strongest, stat * game.boostX(c.boostLevel()) + c.boostGemSpeed()));
	}

	// works both ways: the speed for these ticks, or the ticks at this speed
	static double speedOf(int strength, double ticks) {
		return strength * 30.0 / ticks;
	}

	// not rounded like the Calculator's ticks: a reading can be 0.25 off, and near a half
	// the rounding would make 1 Mining Speed worth 4%
	static double faster(double ticks, int strength, double speed, boolean carry, double floor) {
		if (speed == 0) return ticks;
		double raw = strength * 30.0 / (speedOf(strength, ticks) + speed);
		return Math.max(floor, carry ? raw : Math.floor(raw + 0.5));
	}

	// a block's chance is chance / pity left, added up over all blocks that comes to this
	static double blocksToPortal(double chance, double pityBlock, Upgrades.Game game) {
		return game.pityFull() / (chance + pityBlock);
	}

	private static double share(Map<NumberId, Double> v, int strength, double lost, GameData data) {
		double t = v.get(YourNumbers.ticksOf(strength));
		double bt = boostTicks(v, strength, data);
		double b = v.get(NumberId.BOOST);
		return (b / (bt + lost) + (1 - b) / (t + lost)) / (b / bt + (1 - b) / t);
	}

	private static double boostTicks(Map<NumberId, Double> v, int strength, GameData data) {
		return data.boostTicks(v.get(NumberId.BOOST_TICKS), strength, v.get(YourNumbers.ticksOf(strength)));
	}

	// finds the lost ticks per block that give the old efficiency, then the efficiency at the new speed with those
	static double rebase(double eff, Map<NumberId, Double> old, Map<NumberId, Double> now, int strength, GameData data) {
		double lo = 0;
		double hi = 200;
		for (int i = 0; i < 60; i++) {
			double mid = (lo + hi) / 2;
			if (share(old, strength, mid, data) > eff) lo = mid;
			else hi = mid;
		}
		return share(now, strength, lo, data);
	}

	private static Num with(Num num, double value) {
		return new Num(value, num.source(), num.tracked(), num.basis(), num.basisText(), num.detail(), num.rejected());
	}
}
