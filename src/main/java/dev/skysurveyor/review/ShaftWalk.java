package dev.skysurveyor.review;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.review.ReviewData.Mined;
import dev.skysurveyor.review.ReviewData.Opened;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewData.Stay;

// walks a shaft's gain from an average shaft to this one, a fact at a time, so the steps add up to the gain
final class ShaftWalk {
	private static final List<Line> MINED_STEPS = List.of(Line.TIME, Line.SETUP, Line.BOOST, Line.SPEED, Line.EFFICIENCY, Line.KEYS, Line.PET,
			Line.PRISTINE, Line.GEMS_PER_BLOCK);
	// under this share of the usual time inside, a shaft worth mining counts as left early. our pick
	private static final double EARLY = 0.6;

	private record Corpses(double coins, double opened) {
	}

	private record Staying(double gain, double coins) {
	}

	private final Usual usual;
	private final Map<String, Double> gemPrices;
	private final GameData data;
	private final double yellowUpTo;

	ShaftWalk(Usual usual, Map<String, Double> gemPrices, GameData data, double yellowUpTo) {
		this.usual = usual;
		this.gemPrices = gemPrices;
		this.data = data;
		this.yellowUpTo = yellowUpTo;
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
		double skip = skipping(corpses);
		Staying stay = data.gem(type) == null ? new Staying(skip, 0) : staying(type, corpses);
		double dealt = Math.max(stay.gain(), skip);
		double chosen = shaft.stayed() ? stay.gain() : skip;
		double yours = counted(dealt - chosen, ShaftModel.band(yellowUpTo, stay.coins()));
		lines.put(Line.SPAWN_GEM, expected);
		lines.put(Line.TYPES, typed - expected);
		lines.put(Line.CORPSES, dealt - typed);
		lines.put(Line.CHOICE, (chosen - dealt) * yours);
		lines.put(Line.CLOSE_CALLS, (chosen - dealt) * (1 - yours));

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
			lines.put(rest(shaft, mining, chosen > skip), usual.gain(shaft) - chosen - (opened - usualCorpses.coins()));
		}
		return lines;
	}

	private Line rest(Shaft shaft, boolean mining, boolean worthMining) {
		if (shaft.stay() == Stay.UNMEASURED) return Line.NOT_MEASURED;
		if (shaft.stay() == Stay.FULL_SACK) return Line.FULL_SACK;
		// mined metal has no usual to compare with
		if (!mining) return shaft.stayed() && Ladder.metalOf(shaft.type()) != null ? Line.NOT_MEASURED : Line.SKIP_TIME;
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
		int ownOpened = CorpseCounts.looted(shaft.corpses());
		// a corpse you open adds Pristine: how many is your choice, how much each adds is your pet, the rest is dice
		double opened = changed.contains(Line.KEYS) ? ownOpened : usualOpened;
		double perCorpse = changed.contains(Line.PET) ? shaft.flawedPerCorpse() : usual.flawedPerCorpse;
		double dice = changed.contains(Line.PRISTINE) ? own.flawed() - usual.mined.flawed() - shaft.flawedPerCorpse() * ownOpened : 0;
		Mined speed = changed.contains(Line.SPEED) ? own : base;
		Mined mixed = new Mined((changed.contains(Line.TIME) ? own : base).seconds(), (changed.contains(Line.SETUP) ? own : base).setup(),
				(changed.contains(Line.BOOST) ? own : base).boost(), speed.ticks(), speed.boostTicks(),
				(changed.contains(Line.EFFICIENCY) ? own : base).efficiency(), (changed.contains(Line.PRISTINE) ? own : base).spread(),
				(changed.contains(Line.GEMS_PER_BLOCK) ? own : base).gems(), usual.mined.flawed() + perCorpse * opened + dice);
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

	// how much of a worse choice counts as yours: none inside the band, all from two bands on. it grows in
	// between, else a tiny change in one shaft moves all its coins from one line to another
	static double counted(double gap, double band) {
		return band <= 0 ? 1 : Math.clamp((gap - band) / band, 0, 1);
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
