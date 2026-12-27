package dev.skysurveyor.money;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;

import com.google.gson.Gson;

import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ShaftValue.Part;

// every corpse fills the Frozen Corpse RNG meter a bit, so it's worth that share of the picked item
// item null = never picked one. boost = the percent the Pity X attribute adds
public record RngMeter(String item, double need, Map<String, Double> xp, double boost) {
	public static final String FILE = "rng-meter.json";
	public static final RngMeter NONE = new RngMeter(null, 0, Map.of(), 0);
	private static final Gson GSON = new Gson();

	public RngMeter {
		// sorted, so the file reads back the same and isn't taken for a broken one
		xp = Collections.unmodifiableMap(xp == null ? new TreeMap<>() : new TreeMap<>(xp));
	}

	static boolean isMenu(TextPatterns patterns, String title) {
		String clean = TextPatterns.clean(title);
		return patterns.matches("meter.screen", clean) || patterns.matches("gear.attributes_screen", clean);
	}

	RngMeter read(TextPatterns patterns, String name, List<String> lore) {
		List<String> lines = lore.stream().map(line -> TextPatterns.clean(line).strip()).toList();
		if (patterns.matches("meter.item", TextPatterns.clean(name))) return readMeter(patterns, lines);
		for (String line : lines) {
			Matcher m = patterns.match("meter.boost", line);
			if (m == null) continue;
			boolean on = lines.stream().anyMatch(l -> patterns.matches("meter.boost_on", l));
			return new RngMeter(item, need, xp, on ? Double.parseDouble(m.group("percent")) : 0);
		}
		return this;
	}

	private RngMeter readMeter(TextPatterns patterns, List<String> lines) {
		Map<String, Double> each = new HashMap<>();
		String picked = null;
		double full = 0;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			Matcher m = patterns.match("meter.xp", line);
			if (m != null) {
				for (String type : m.group("types").split("/")) each.put(type, (double) TextPatterns.number(m.group("xp")));
			} else if (patterns.matches("meter.picked", line) && i + 1 < lines.size()) {
				picked = lines.get(i + 1).replaceFirst("^\\p{Co}\\s*", "");
			} else if ((m = patterns.match("meter.progress", line)) != null) {
				Double amount = VanguardSales.amount(m.group("need"));
				full = amount == null ? 0 : amount;
			}
		}
		if (each.isEmpty()) return this;
		// the last pick stays after a reset, the meter keeps filling and players put the drop back later
		return picked == null || full <= 0 ? new RngMeter(item, need, each, boost) : new RngMeter(picked, full, each, boost);
	}

	double coins(String corpseType, PriceRules rules) {
		Double each = xp.get(corpseType);
		if (item == null || need <= 0 || each == null) return 0;
		Double price = price(rules);
		return price == null ? 0 : each * (1 + boost / 100) / need * price;
	}

	private Double price(PriceRules rules) {
		Double price = rules.each(Part.CORPSES, item);
		return price != null ? price : rules.sell(Part.CORPSES, rowId());
	}

	boolean picked(String id) {
		return item != null && id.equals(rowId());
	}

	// null = not in a loot table, like the Frostbitten Dye
	private String rowId() {
		return CorpseType.ORDER.stream().flatMap(type -> CorpseLootTable.defaults().of(type).rows().stream()).filter(row -> row.name().equals(item))
				.map(CorpseLootTable.Row::id).findFirst().orElse(null);
	}

	static RngMeter fromJson(String text) {
		RngMeter read = GSON.fromJson(text, RngMeter.class);
		return read == null ? NONE : read;
	}

	String toJson() {
		return GSON.toJson(this);
	}
}
