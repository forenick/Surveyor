package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import dev.skysurveyor.progression.Upgrades.Part;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.progression.Valued.Have;

// the gems in the Power accessories, Talisman to Relic: they give more the rarer the accessory is
final class PowerGems {
	static final String RELIC = "POWER_RELIC";
	static final String PERFECT = "PERFECT";
	// the Relic's slots without mining stats. with all 12 gems Perfect it's a rarity higher
	static final List<String> OTHER_SLOTS = List.of("RUBY_0", "SAPPHIRE_0", "AMETHYST_0", "JASPER_0", "OPAL_0", "ONYX_0", "PERIDOT_0", "CITRINE_0", "AQUAMARINE_0");
	static final List<String> SLOTS = Stream.concat(Stream.of("JADE_0", "AMBER_0", "TOPAZ_0"), OTHER_SLOTS.stream()).toList();
	static final List<String> QUALITIES = List.of("ROUGH", "FLAWED", "FINE", "FLAWLESS", PERFECT);

	// no upgrade has these gems, so the price list and the setup cost take them from here
	static final List<Part> OTHER_GEMS = OTHER_SLOTS.stream()
			.map(slot -> new Part(Part.Kind.BAZAAR, PERFECT + "_" + slot.substring(0, slot.indexOf('_')) + "_GEM", 1, null, null)).toList();

	private PowerGems() {
	}

	static boolean isRelic(Upgrade u, int tier) {
		return tier >= 0 && tier < u.tiers().size() && u.tiers().get(tier).items().contains(RELIC);
	}

	static boolean is(Upgrade u) {
		return u != null && u.on().gem() != null && "accessory".equals(u.on().slot());
	}

	static Have have(Upgrades all, Map<String, Owned.Answer> answers, Map<String, Have> bought, Upgrade u) {
		Owned.Answer a = ProgressionList.answer(answers, u.id());
		Have h = bought.getOrDefault(u.id(), a.have());
		Upgrade on = ProgressionList.piece(all, u);
		if (on == null) return h;
		Owned.Answer said = ProgressionList.answer(answers, on.id());
		Function<String, Have> mine = id -> bought.getOrDefault(id, ProgressionList.answer(answers, id).have());
		Have piece = mine.apply(on.id());
		int rarity = ProgressionList.rarity(u, on, piece);
		if (rarity < 0) return h;
		int seen = h.rarity() < 0 ? -1 : h.rarity() - (a.recombed() ? 1 : 0);
		int tier = h.tier();
		if (!bought.containsKey(u.id()) && "mark".equals(said.from()) && !"mark".equals(a.from()) && seen < rarity) {
			tier = Math.max(tier, on.tiers().get(piece.tier()).comesWith().getOrDefault(u.id(), -1));
		}
		if (ProgressionList.recombed(all, on, mine)) rarity++;
		if (full(all, answers, on, mine, null)) rarity++;
		return new Have(tier, rarity, true, h.stats());
	}

	// the last gem that isn't Perfect: every gem in the Relic goes up with it
	static boolean fills(Upgrades all, Map<String, Owned.Answer> answers, Upgrade u, int tier, Function<String, Have> mine) {
		if (!is(u) || !perfect(u, tier) || perfect(u, mine.apply(u.id()).tier())) return false;
		Upgrade on = ProgressionList.piece(all, u);
		return on != null && full(all, answers, on, mine, u);
	}

	static Map<String, Have> filled(Upgrades all, Upgrade u, int tier, Function<String, Have> mine) {
		Map<String, Have> out = new LinkedHashMap<>();
		for (Upgrade gem : in(all, ProgressionList.piece(all, u))) {
			Have h = mine.apply(gem.id());
			out.put(gem.id(), new Have(gem == u ? tier : h.tier(), h.rarity() + 1, true, null));
		}
		return out;
	}

	static List<String> had(Upgrades all, Map<String, Owned.Answer> answers, String id, int tier) {
		Upgrade u = all.get(id);
		if (u == null || tier < 0 || tier >= u.tiers().size() || !ProgressionList.carries(u, tier)) return null;
		List<String> out = new ArrayList<>();
		u.tiers().get(tier).comesWith().forEach((gem, with) -> {
			if (have(all, answers, Map.of(), all.get(gem)).tier() >= with) out.add(gem);
		});
		return List.copyOf(out);
	}

	// forging keeps a recomb, for the crafted steps before the relic that's unconfirmed
	static Map<String, Have> carried(Upgrades all, Upgrade u, int tier, Function<String, Have> mine) {
		Map<String, Have> out = new LinkedHashMap<>();
		int up = ProgressionList.recombed(all, u, mine) ? 1 : 0;
		u.tiers().get(tier).comesWith().forEach((id, with) -> {
			Upgrade gem = all.get(id);
			if (gem == null) return;
			out.put(id, new Have(Math.max(mine.apply(id).tier(), with), ProgressionList.rarity(gem, u, new Have(tier)) + up, true, null));
		});
		return out;
	}

	private static List<Upgrade> in(Upgrades all, Upgrade accessory) {
		return all.list().stream().filter(u -> is(u) && ProgressionList.piece(all, u) == accessory).toList();
	}

	// all 12 gems Perfect, with skip as if it already is
	private static boolean full(Upgrades all, Map<String, Owned.Answer> answers, Upgrade accessory, Function<String, Have> mine, Upgrade skip) {
		int piece = mine.apply(accessory.id()).tier();
		if (!isRelic(accessory, piece)) return false;
		List<Upgrade> gems = in(all, accessory);
		return gems.stream().anyMatch(gem -> ProgressionList.answer(answers, gem.id()).otherGems())
				&& gems.stream().allMatch(gem -> gem == skip || perfect(gem, mine.apply(gem.id()).tier()));
	}

	private static boolean perfect(Upgrade gem, int tier) {
		return tier >= 0 && PERFECT.equals(gem.tiers().get(tier).quality());
	}
}
