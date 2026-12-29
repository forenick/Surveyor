package dev.skysurveyor.web;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.progression.Upgrades.Tier;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.progression.Valued;

// what picked gear gives, each part by itself: a piece without the gems and reforge its listed stats include
public final class GearStats {
	// the nine gems of a Relic of Power that give nothing for mining. not in the upgrade file: released versions would list it
	public static final String RELIC_GEMS = "relic_other_gems";
	private static final String RELIC = "POWER_RELIC";
	private static final String DRILL_REFORGE = "drill_lustrous";

	private GearStats() {
	}

	public static Map<String, Double> of(Upgrades all, WebGear gear) {
		Map<String, Double> sum = new LinkedHashMap<>();
		for (Upgrade u : all.list()) sum = Valued.merge(sum, of(all, u, gear));
		for (Upgrades.Perk perk : all.perks()) sum = Valued.merge(sum, perk.at(gear.perks().getOrDefault(perk.id(), 0)));
		return sum;
	}

	// what these upgrades add where they sit, the perks left out
	static Map<String, Double> only(Upgrades all, WebGear gear, Iterable<String> ids) {
		Map<String, Double> sum = new LinkedHashMap<>();
		for (String id : ids) {
			if (!id.equals(RELIC_GEMS)) sum = Valued.merge(sum, of(all, all.get(id), gear));
		}
		return sum;
	}

	private static Map<String, Double> of(Upgrades all, Upgrade u, WebGear gear) {
		int tier = gear.tier(u.id());
		String other = gear.other().get(u.id());
		if (tier < 0 && other == null || !counts(all, u, gear)) return Map.of();
		if (tier >= u.tiers().size()) throw new IllegalArgumentException(u.id() + " has no tier " + tier);
		if (u.on().items().isEmpty()) {
			Tier t = u.tiers().get(tier);
			return t.bare() != null ? t.bare() : t.stats();
		}
		Upgrade piece = piece(all, u);
		if (piece == null || gear.tier(piece.id()) < 0) return Map.of();
		Tier on = piece.tiers().get(gear.tier(piece.id()));
		boolean recombed = recombed(all, piece, gear);
		String item = on.items().stream().filter(u.on().items()::contains).findFirst().orElse(null);
		if (item == null) {
			Upgrades.Reforge own = tier < 0 ? null : on.reforges().get(u.tiers().get(tier).is());
			return own == null ? Map.of() : recombed && own.recomb() != null ? own.recomb() : own.stats();
		}
		int rarity = u.on().rarityOn(item, recombed) + (item.equals(RELIC) && allPerfect(all, gear) ? 1 : 0);
		return tier >= 0 ? u.stats(tier, rarity) : replaced(u, other, rarity);
	}

	// with all 12 gems Perfect a Relic of Power is a rarity higher, so its gems give more
	private static boolean allPerfect(Upgrades all, WebGear gear) {
		return gear.tier(RELIC_GEMS) >= 0 && all.list().stream().filter(u -> u.on().gem() != null && u.on().items().contains(RELIC))
				.allMatch(u -> gear.tier(u.id()) >= 0 && "PERFECT".equals(u.tiers().get(gear.tier(u.id())).quality()));
	}

	private static Map<String, Double> replaced(Upgrade u, String name, int rarity) {
		for (Upgrades.Replace r : u.replaces()) {
			if (r.is().equals(name)) return r.stats(rarity);
		}
		throw new IllegalArgumentException(u.id() + " doesn't replace " + name);
	}

	private static boolean counts(Upgrades all, Upgrade u, WebGear gear) {
		for (String id : u.requires()) {
			if (gear.tier(id) < 0) return false;
		}
		// a second drill only adds something next to a main one with the other reforge
		if (u.on().second()) {
			Upgrade reforge = all.get(DRILL_REFORGE);
			String main = gear.tier(DRILL_REFORGE) >= 0 ? reforge.tiers().get(gear.tier(DRILL_REFORGE)).is() : gear.other().get(DRILL_REFORGE);
			return u.on().main().equals(main);
		}
		return !u.swap();
	}

	private static boolean recombed(Upgrades all, Upgrade piece, WebGear gear) {
		for (Upgrade u : all.list()) {
			if (!u.boosts().isEmpty() && gear.tier(u.id()) >= 0 && piece(all, u) == piece) return true;
		}
		return false;
	}

	public static Upgrade piece(Upgrades all, Upgrade u) {
		for (Upgrade w : all.list()) {
			if (!w.on().item() || !Objects.equals(w.on().slot(), u.on().slot())) continue;
			for (Tier t : w.tiers()) {
				if (t.items().stream().anyMatch(u.on().items()::contains)) return w;
			}
		}
		return null;
	}
}
