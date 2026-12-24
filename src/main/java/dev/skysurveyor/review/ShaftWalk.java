package dev.skysurveyor.review;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.review.ReviewData.Mined;
import dev.skysurveyor.review.ReviewData.Opened;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewData.Stay;

// walks a shaft's gain from an average shaft to this one, a fact at a time, so the steps add up to the gain
final class ShaftWalk {
	private static final List<Line> MINED_STEPS = List.of(Line.TIME, Line.SETUP, Line.BOOST, Line.SPEED, Line.EFFICIENCY, Line.KEYS, Line.PRISTINE,
			Line.GEMS_PER_BLOCK);
	// under this share of the usual time inside, a shaft worth mining counts as left early. our pick
	private static final double EARLY = 0.6;

	private record Corpses(double coins, double opened) {
	}

	private record Staying(double gain, double coins) {
	}

	private final Usual usual;
	private final Map<String, Double> gemPrices;
	private final GameData data;

	ShaftWalk(Usual usual, Map<String, Double> gemPrices, GameData data) {
		this.usual = usual;
		this.gemPrices = gemPrices;
		this.data = data;
	}

	Map<Line, Double> average(List<Shaft> shafts) {
		Map<Line, Double> sum = new EnumMap<>(Line.class);
		for (Shaft shaft : shafts) of(shaft).forEach((line, coins) -> sum.merge(line, coins / shafts.size(), Double::sum));
		return sum;
	}

	Map<Line, Double> of(Shaft shaft) {
		Map<Line, Double> lines = new EnumMap<>(Line.class);
		String type = shaft.type();
		Map<String, Double> corpses = new HashMap<>();
		shaft.corpses().forEach((corpse, count) -> corpses.put(corpse, (double) count.total()));
		boolean mining = shaft.stayed() && data.gem(type) != null;

		double expected = expectedHand(shaft.spawnGem());
		double typed = bestHand(type, usual.averageCorpses(type));
		double dealt = hand(type, corpses, shaft.stayed());
		double chosen = mining ? staying(type, corpses).gain() : skipping(corpses);
		lines.put(Line.SPAWN_GEM, expected);
		lines.put(Line.TYPES, typed - expected);
		lines.put(Line.CORPSES, dealt - typed);
		lines.put(Line.CHOICE, chosen - dealt);

		Corpses usualCorpses = corpses(corpses, mining);
		double openedAtAverage = 0;
		double opened = 0;
		for (Opened corpse : shaft.opened()) {
			Double loot = usual.lootOf(corpse.type());
			openedAtAverage += (loot == null ? corpse.loot() : loot) + usual.keyOf(corpse.type());
			opened += corpse.net();
		}
		lines.put(Line.KEYS, openedAtAverage - usualCorpses.coins());
		lines.put(Line.LOOT, opened - openedAtAverage);

		if (shaft.stay() == Stay.MINED) {
			mined(shaft, usualCorpses.opened(), lines);
			lines.put(Line.DROPS, shaft.drops() - shaft.mined().blocks() * usual.dropsPerBlock);
			lines.put(Line.CAMPFIRES, shaft.campfires() - usual.campfires);
		} else {
			lines.put(rest(shaft, mining, chosen > skipping(corpses)), usual.gain(shaft) - chosen - (opened - usualCorpses.coins()));
		}
		return lines;
	}

	private Line rest(Shaft shaft, boolean mining, boolean worthMining) {
		if (shaft.stay() == Stay.FULL_SACK) return Line.FULL_SACK;
		if (!mining) return Line.SKIP_TIME;
		if (shaft.seconds() >= EARLY * (usual.mined.seconds() + usual.mined.setup())) return Line.NOT_MEASURED;
		return worthMining ? Line.EARLY : Line.SKIP_TIME;
	}

	// two changes make more together than apart: forward and backward, averaged, so no step gets all of that
	private void mined(Shaft shaft, double usualOpened, Map<Line, Double> lines) {
		for (List<Line> order : List.of(MINED_STEPS, MINED_STEPS.reversed())) {
			Set<Line> changed = EnumSet.noneOf(Line.class);
			double before = minedGain(shaft, usualOpened, changed);
			for (Line line : order) {
				changed.add(line);
				double after = minedGain(shaft, usualOpened, changed);
				lines.merge(line, (after - before) / 2, Double::sum);
				before = after;
			}
		}
	}

	// the shaft's own numbers for the changed lines, the usual ones for the rest
	private double minedGain(Shaft shaft, double usualOpened, Set<Line> changed) {
		Mined own = shaft.mined();
		Mined base = usualMined(shaft.type(), usualOpened);
		double ownFlawed = usual.mined.flawed() + shaft.flawedPerCorpse() * CorpseCounts.looted(shaft.corpses());
		// a corpse you open adds Pristine, that part is your choice. the rest is the dice
		double flawed = (changed.contains(Line.KEYS) ? ownFlawed : base.flawed()) + (changed.contains(Line.PRISTINE) ? own.flawed() - ownFlawed : 0);
		Mined speed = changed.contains(Line.SPEED) ? own : base;
		Mined mixed = new Mined((changed.contains(Line.TIME) ? own : base).seconds(), (changed.contains(Line.SETUP) ? own : base).setup(),
				(changed.contains(Line.BOOST) ? own : base).boost(), speed.ticks(), speed.boostTicks(),
				(changed.contains(Line.EFFICIENCY) ? own : base).efficiency(), (changed.contains(Line.PRISTINE) ? own : base).spread(),
				(changed.contains(Line.GEMS_PER_BLOCK) ? own : base).gems(), flawed);
		return coins(shaft.type(), mixed) - usual.rate * (mixed.seconds() + mixed.setup());
	}

	private Mined usualMined(String type, double opened) {
		Mined average = usual.mined;
		Usual.Ticks ticks = usual.ticksOf(type);
		return new Mined(average.seconds(), average.setup(), average.boost(), ticks.normal(), ticks.boost(), average.efficiency(), average.spread(),
				average.gems(), average.flawed() + usual.flawedPerCorpse * opened);
	}

	private double coins(String type, Mined mined) {
		return mined.fine() * gemPrices.get(data.gem(type).name()) + mined.blocks() * usual.dropsPerBlock;
	}

	private Corpses corpses(Map<String, Double> corpses, boolean stayed) {
		double coins = 0;
		double opened = 0;
		for (Map.Entry<String, Double> e : corpses.entrySet()) {
			String type = e.getKey();
			Double loot = usual.lootOf(type);
			if (loot == null) continue;
			double count = e.getValue() * usual.openedShare(type, stayed);
			coins += count * (loot + usual.keyOf(type));
			opened += count;
		}
		return new Corpses(coins, opened);
	}

	private Staying staying(String type, Map<String, Double> corpses) {
		Corpses opened = corpses(corpses, true);
		Mined mined = usualMined(type, opened.opened());
		double coins = coins(type, mined);
		return new Staying(coins + usual.campfires + opened.coins() - usual.rate * (mined.seconds() + mined.setup()), coins);
	}

	private double skipping(Map<String, Double> corpses) {
		return usual.skipCoins + corpses(corpses, false).coins() - usual.rate * usual.skipSeconds;
	}

	// a hand is a type with its corpses, worth what the better of mining and skipping makes
	private double bestHand(String type, Map<String, Double> corpses) {
		double skip = skipping(corpses);
		return data.gem(type) == null ? skip : Math.max(staying(type, corpses).gain(), skip);
	}

	// in a close call both are fine, so the hand is worth what the player chose
	private double hand(String type, Map<String, Double> corpses, boolean stayed) {
		double skip = skipping(corpses);
		if (data.gem(type) == null) return skip;
		Staying stay = staying(type, corpses);
		boolean close = Math.abs(stay.gain() - skip) < data.start("close_call") * stay.coins();
		return close ? stayed ? stay.gain() : skip : Math.max(stay.gain(), skip);
	}

	private double expectedHand(String spawnGem) {
		List<String> types = ShaftNames.defaults().codes();
		boolean known = spawnGem != null && usual.spawnGemShare != null;
		double hand = 0;
		for (String type : types) {
			double odds = !known ? 1.0 / types.size() : type.equals(spawnGem) ? usual.spawnGemShare : (1 - usual.spawnGemShare) / (types.size() - 1);
			hand += odds * bestHand(type, usual.averageCorpses(type));
		}
		return hand;
	}
}
