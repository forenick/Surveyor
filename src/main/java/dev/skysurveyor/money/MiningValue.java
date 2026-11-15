package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.GemTier;

// mining outside shafts, same item prices as a shafts other drops. unpriced items count 0
public final class MiningValue {
	private MiningValue() {
	}

	public static double coins(MiningEntry entry, ShaftValue.Prices prices, MoneySettings settings, ItemIds ids,
			TextPatterns patterns) {
		return total(lines(entry, prices, settings, ids, patterns));
	}

	public static double total(List<Line> lines) {
		double coins = 0;
		for (Line line : lines) if (line.coins() != null) coins += line.coins();
		return coins;
	}

	// gems merged per gem in fine (or flawless) like a shafts mined gems, rest per item
	public static List<Line> lines(MiningEntry entry, ShaftValue.Prices prices, MoneySettings settings, ItemIds ids,
			TextPatterns patterns) {
		PriceRules rules = new PriceRules(prices, settings, ids, patterns);
		Map<String, Double> gems = new LinkedHashMap<>();
		List<Line> other = new ArrayList<>();
		for (Map.Entry<String, Long> item : entry.items().entrySet()) {
			Matcher m = patterns.match("gem.item", item.getKey());
			if (m != null) {
				gems.merge(m.group("gem"), GemYield.toFine(m.group("quality"), item.getValue()), Double::sum);
				continue;
			}
			Double each = rules.each(item.getKey());
			Part part = item.getKey().equals(ShaftValue.GLOSSY) ? Part.GLOSSY : Part.OTHER;
			other.add(new Line(part, item.getKey(), item.getValue(), each == null ? null : each * item.getValue()));
		}
		boolean flawless = !settings.isIronman() && settings.gemTier() == GemTier.FLAWLESS;
		List<Line> lines = new ArrayList<>();
		gems.forEach((gem, fine) -> {
			Double perFine = rules.gemPerFine(gem);
			lines.add(new Line(Part.MINED, (flawless ? "Flawless " : "Fine ") + gem + " Gemstone",
					flawless ? fine / GemYield.RECIPE : fine, perFine == null ? null : perFine * fine));
		});
		lines.addAll(other);
		return List.copyOf(lines);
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
