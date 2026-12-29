package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.skysurveyor.progression.ProgressionList.PricePart;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.progression.Valued.Have;

// a 2nd drill is as rare as the main one, or its reforge would look worse than it will be. a bought one comes
// without a Recombobulator, so that goes in the price
final class SecondDrill {
	private SecondDrill() {
	}

	static Have have(Upgrades all, Upgrade u, Have have, Function<String, Have> mine) {
		Upgrade recomb = recomb(all, u);
		if (have.tier() >= 0 || recomb == null || mine.apply(recomb.id()).tier() < 0) return have;
		return new Have(have.tier(), Collections.max(u.on().rarity().values()) + 1, have.unlocked(), have.stats());
	}

	static Double price(Upgrades all, Upgrade u, Have have, Double price, Map<String, Double> prices) {
		if (price == null || !recombed(u, have)) return price;
		Double recomb = Valued.sum(recomb(all, u).tiers().getFirst().buy(), prices);
		return recomb == null ? null : price + recomb;
	}

	static List<PricePart> parts(Upgrades all, Upgrade u, Have have, List<PricePart> parts, Map<String, Double> prices) {
		if (!recombed(u, have)) return parts;
		Upgrades.Tier recomb = recomb(all, u).tiers().getFirst();
		List<PricePart> out = new ArrayList<>(parts);
		out.add(new PricePart(recomb.buy().getFirst().id(), recomb.name(), 1, Valued.sum(recomb.buy(), prices)));
		return List.copyOf(out);
	}

	private static boolean recombed(Upgrade u, Have have) {
		return u.on().second() && have.tier() < 0 && have.rarity() >= 0;
	}

	private static Upgrade recomb(Upgrades all, Upgrade u) {
		for (Upgrade r : all.list()) {
			if (!r.boosts().isEmpty() && u.on().slot().equals(r.on().slot())) return r;
		}
		return null;
	}
}
