package dev.skysurveyor.calc;

import java.util.function.Predicate;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.calc.YourNumbers.Mixed;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.calc.YourNumbers.StateNum;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.money.ShaftValue;

// Fortune and Pristine only raise this part of Coins per spawn, Glossy and Refined Minerals have their own
final class SpawnGems {
	private SpawnGems() {
	}

	private record Coins(double gems, double all, int spawns) {
		static final Coins NONE = new Coins(0, 0, 0);

		Coins plus(Coins other, double weight) {
			return new Coins(gems + weight * other.gems, all + weight * other.all, spawns + other.spawns);
		}

		double share() {
			return all > 0 ? Math.clamp(gems / all, 0, 1) : 1;
		}
	}

	static double share(Learner.Input in, YourNumbers numbers, GameData data) {
		if (numbers.num(NumberId.COINS_PER_SPAWN).source() == Source.START) return 1;
		State now = numbers.fiesta().now();
		if (now == null) return coins(in, entry -> true, null, null, data).share();
		StateNum num = numbers.fiesta().of(NumberId.COINS_PER_SPAWN).get(now);
		if (num.pool()) return coins(in, entry -> entry.fiesta() == null, null, null, data).share();
		MissedFlasks flasks = numbers.fiesta().flasks();
		Coins own = coins(in, entry -> entry.fiesta() != null && flasks.stateOf(entry) == now, now, now, data);
		Coins others = Coins.NONE;
		for (State from : num.from()) {
			others = others.plus(coins(in, entry -> entry.fiesta() != null && flasks.stateOf(entry) == from, from, now, data), 1);
		}
		Mixed mix = num.num().mixed();
		// Coins per spawn only counts other states for as many spawns as this one still misses
		return own.plus(others, mix == null || others.spawns() == 0 ? 1 : (double) mix.counts() / others.spawns()).share();
	}

	private static Coins coins(Learner.Input in, Predicate<JournalEntry> counts, State from, State to, GameData data) {
		Learner.Tracked found = Learner.anyCoinsPerSpawn(in, counts, in.outside());
		if (found == null) return Coins.NONE;
		double glossy = Learner.anyCoinsPerSpawn(in, counts, Learner.only(ShaftValue.GLOSSY, in.outside())).value();
		double mineral = Learner.anyCoinsPerSpawn(in, counts, Learner.only(FiestaScale.MINERAL, in.outside())).value();
		double gems = Math.max(0, found.value() - glossy - mineral);
		double all = found.value();
		if (from != to) {
			gems = FiestaScale.byFortune(gems, from, to, data);
			all = FiestaScale.coinsPerSpawn(all, glossy, mineral, from, to, Learner.perks(in.typed(), data), data);
		}
		return Double.isFinite(gems) && Double.isFinite(all) ? new Coins(gems * found.covered(), all * found.covered(), found.covered()) : Coins.NONE;
	}
}
