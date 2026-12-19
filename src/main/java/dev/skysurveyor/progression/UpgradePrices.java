package dev.skysurveyor.progression;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.progression.Upgrades.Part;
import dev.skysurveyor.progression.Upgrades.Tier;
import dev.skysurveyor.progression.Upgrades.Upgrade;

public record UpgradePrices(Map<String, Double> prices, Set<String> from) {
	public static final UpgradePrices NONE = new UpgradePrices(Map.of(), Set.of());

	public enum Side {
		INSTA_BUY,
		BUY_ORDER
	}

	public static UpgradePrices of(Upgrades all, Function<String, ItemPrice> book, Side side) {
		Map<String, Double> out = new HashMap<>();
		Set<String> from = new HashSet<>();
		for (Upgrade u : all.list()) {
			for (Part p : u.unlock()) add(p, book, side, out, from);
			for (Tier t : u.tiers()) {
				for (Part p : t.buy()) add(p, book, side, out, from);
				for (Part p : t.forge()) add(p, book, side, out, from);
				for (Upgrades.OwnedAs a : t.ownedAs()) {
					for (String id : a.items()) add(new Part(Part.Kind.ITEM, id, 1, null, null), book, side, out, from);
				}
			}
		}
		for (Upgrades.Use u : all.uses()) {
			for (Part p : u.buy()) add(p, book, side, out, from);
		}
		return new UpgradePrices(Map.copyOf(out), Set.copyOf(from));
	}

	private static void add(Part part, Function<String, ItemPrice> book, Side side, Map<String, Double> out, Set<String> from) {
		String key = part.key();
		if (key == null || out.containsKey(key)) return;
		if (part.rarity() != null) {
			pet(part, book, key, out, from);
			return;
		}
		Double price = price(book.apply(part.id()), side);
		if (price != null) out.put(key, price);
	}

	private static void pet(Part part, Function<String, ItemPrice> book, String key, Map<String, Double> out, Set<String> from) {
		int rarity = Owned.RARITY.indexOf(part.rarity());
		if (rarity < 0) return;
		String type = part.id().startsWith("PET_") ? part.id().substring(4) : part.id();
		String base = type + ";" + rarity;
		Double top = part.level() == null ? null : bin(book.apply(base + "+" + part.level()));
		Double low = bin(book.apply(base));
		if (low != null) out.putIfAbsent(anyLevel(part).key(), low);
		if (top != null) {
			out.put(key, top);
			return;
		}
		if (low == null) return;
		out.put(key, low);
		if (part.level() != null && part.level() > 1) from.add(key);
	}

	static Part anyLevel(Part part) {
		return new Part(part.kind(), part.id(), part.count(), part.rarity(), null);
	}

	public static Double price(ItemPrice price, Side side) {
		if (price == null) return null;
		if (price.onBazaar()) return side == Side.BUY_ORDER && price.buyOrder() != null ? price.buyOrder() : price.sellOffer();
		return price.lowestBin();
	}

	private static Double bin(ItemPrice price) {
		return price == null ? null : price.lowestBin();
	}

	public boolean isEmpty() {
		return prices.isEmpty();
	}
}
