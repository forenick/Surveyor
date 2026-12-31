package dev.skysurveyor.review;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.mining.MiningMeter;

// before = every earlier session, oldest first. gemPrices = coins per Fine by gem name
public record ReviewData(Session session, List<Session> before, Map<String, Double> gemPrices) {
	// rareLuck = what rare corpse drops gave above their average. the shafts have them at the average
	public record Session(long id, double seconds, double tunnelCoins, double tunnelGlossy, double idle, double spent, double sold,
			double rareLuck, List<Shaft> shafts) {
		double tunnelSeconds() {
			return outside(seconds, shafts) - idle;
		}

		static double outside(double seconds, List<Shaft> shafts) {
			return Math.max(0, seconds - shafts.stream().mapToDouble(Shaft::seconds).sum());
		}

		double made() {
			return tunnelCoins + tunnelGlossy + shafts.stream().mapToDouble(Shaft::net).sum();
		}

		double perHour() {
			return (made() + rareLuck + spent + sold) / seconds * 3600;
		}

		int mined() {
			return (int) shafts.stream().filter(shaft -> shaft.stay() == Stay.MINED).count();
		}

		// the state most shafts had, on a tie the one that came first. null = unknown
		Fiesta.State state() {
			Map<Fiesta.State, Integer> counts = new LinkedHashMap<>();
			for (Shaft shaft : shafts) counts.merge(shaft.state(), 1, Integer::sum);
			Fiesta.State most = null;
			int best = 0;
			for (Map.Entry<Fiesta.State, Integer> e : counts.entrySet()) {
				if (e.getValue() <= best) continue;
				most = e.getKey();
				best = e.getValue();
			}
			return most;
		}
	}

	public enum Stay {
		SKIPPED,
		PART,
		FULL_SACK,
		// stayed, but it began before the session or its mining has no time or coins to measure with
		UNMEASURED,
		MINED
	}

	// drops = everything that isn't a mined gem, a corpse, a key or a campfire. mined = null unless stay is MINED
	// flawedPerCorpse = Flawed share a corpse you open adds in this shaft
	public record Shaft(String type, String layout, Fiesta.State state, Stay stay, double seconds, String spawnGem,
			Map<String, CorpseCount> corpses, List<Opened> opened, double flawedPerCorpse, double gems, double drops, double campfires, Mined mined) {
		double net() {
			return gems + drops + campfires + opened.stream().mapToDouble(Opened::net).sum();
		}

		boolean stayed() {
			return stay != Stay.SKIPPED;
		}
	}

	public record Opened(String type, double loot, double key) {
		double net() {
			return loot + key;
		}
	}

	// shares are 0 to 1, spread = Mining Spread blocks per block, gems = Rough per block without Pristine
	public record Mined(double seconds, double setup, double boost, double ticks, double boostTicks, double efficiency, double spread,
			double gems, double flawed) {
		double blocks() {
			double nonstop = seconds * 1000 / MiningMeter.TICK_MILLIS * (boost / boostTicks + (1 - boost) / ticks);
			return efficiency * nonstop * (1 + spread);
		}

		double fine() {
			return blocks() * gems * (1 + (GemYield.RECIPE - 1) * flawed) / GemYield.countPerFine("Rough");
		}

		boolean finite() {
			return Double.isFinite(blocks()) && Double.isFinite(gems);
		}

		Mined withGems(double gems) {
			return new Mined(seconds, setup, boost, ticks, boostTicks, efficiency, spread, gems, flawed);
		}
	}
}
