package dev.skysurveyor.money;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.GemTier;

// mining outside shafts, same item prices as a shafts other drops. unpriced items count 0
public final class MiningValue {
	private MiningValue() {
	}

	public static double coins(MiningEntry entry, ShaftValue.Prices prices, MoneySettings settings, ItemIds ids,
			TextPatterns patterns) {
		PriceRules rules = new PriceRules(prices, settings, ids, patterns);
		double coins = 0;
		for (Map.Entry<String, Long> item : entry.items().entrySet()) {
			Double each = rules.each(item.getKey());
			if (each != null) coins += each * item.getValue();
		}
		return coins;
	}

	// every id any gem tier could use, so settings can change later
	public static Map<String, ItemPrice> snapshot(MiningEntry entry, ShaftValue.Prices prices, MoneySettings settings,
			ItemIds ids, TextPatterns patterns) {
		Set<String> used = new HashSet<>();
		ShaftValue.Prices recording = id -> {
			used.add(id);
			return prices.get(id);
		};
		for (GemTier tier : GemTier.values()) {
			coins(entry, recording, settings.withGemTier(tier).withIronman(false), ids, patterns);
		}
		Map<String, ItemPrice> saved = new HashMap<>();
		for (String id : used) {
			ItemPrice price = prices.get(id);
			if (price != null) saved.put(id, price);
		}
		return saved;
	}
}
