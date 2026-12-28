package dev.skysurveyor.money;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Matcher;

import com.google.gson.Gson;

import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.SkyblockItems;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.TextPatterns;

// every corpse fills the Frozen Corpse RNG meter a bit, so it's worth that share of the picked item
// item null = never picked one. boost = the percent the Pity X attribute adds
// stored, selected null = not seen in the menu yet. selected false = item is the last pick, reset since
public record RngMeter(String item, double need, Map<String, Double> xp, double boost, Double stored, Boolean selected) {
	public static final String FILE = "rng-meter.json";
	public static final RngMeter NONE = new RngMeter(null, 0, Map.of(), 0);
	private static final Gson GSON = new Gson();

	public RngMeter(String item, double need, Map<String, Double> xp, double boost) {
		this(item, need, xp, boost, null, null);
	}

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
			return new RngMeter(item, need, xp, on ? Double.parseDouble(m.group("percent")) : 0, stored, selected);
		}
		for (String line : lines) {
			Matcher m = patterns.match("meter.stored", line);
			if (m != null) return new RngMeter(item, need, xp, boost, (double) TextPatterns.number(m.group("xp")), selected);
		}
		return this;
	}

	private RngMeter readMeter(TextPatterns patterns, List<String> lines) {
		Map<String, Double> each = new HashMap<>();
		String picked = null;
		double full = 0;
		Double now = stored;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			Matcher m = patterns.match("meter.xp", line);
			if (m != null) {
				for (String type : m.group("types").split("/")) each.put(type, (double) TextPatterns.number(m.group("xp")));
			} else if (patterns.matches("meter.picked", line) && i + 1 < lines.size()) {
				picked = lootName(lines.get(i + 1).replaceFirst("^\\p{Co}\\s*", ""));
			} else if ((m = patterns.match("meter.progress", line)) != null) {
				Double amount = VanguardSales.amount(m.group("need"));
				full = amount == null ? 0 : amount;
				now = (double) TextPatterns.number(m.group("now"));
			}
		}
		if (each.isEmpty()) return this;
		// the last pick stays after a reset, the meter keeps filling and players put the drop back later
		if (picked != null && full > 0) return new RngMeter(picked, full, each, boost, now, true);
		// the same drop without its XP is a line we can't read, not a reset
		return new RngMeter(item, need, each, boost, now, picked != null && picked.equals(item) ? selected : Boolean.FALSE);
	}

	// other meters show a picked book by its enchant alone, a corpse drops it as Enchanted Book (...)
	private static String lootName(String picked) {
		String book = "Enchanted Book (" + picked + ")";
		return CorpseLootTable.defaults().id(book) == null ? picked : book;
	}

	// opening the menu corrects this: the reset is the rule of the other RNG meters, unconfirmed for corpses
	RngMeter looted(CorpseLoot loot) {
		if (stored == null) return this;
		double now = stored;
		boolean dropped = loot.items().stream().anyMatch(drop -> drop.item().equals(item));
		if (dropped && Boolean.TRUE.equals(selected)) now = now >= need ? now - need : 0;
		return new RngMeter(item, need, xp, boost, now + each(loot.type()), selected);
	}

	public double each(String corpseType) {
		return xp.getOrDefault(corpseType, 0.0) * (1 + boost / 100);
	}

	public Double share() {
		return stored == null || item == null || need <= 0 ? null : stored / need;
	}

	// 100% only when it's really full
	public static String percent(double share) {
		double percent = Math.round(share * 1000) / 10.0;
		return String.format(Locale.ROOT, "%.1f%%", share < 1 ? Math.min(99.9, percent) : percent);
	}

	public boolean off() {
		return Boolean.FALSE.equals(selected);
	}

	public boolean vanguardOnly() {
		String id = rowId();
		return id != null && CorpseType.ORDER.stream().filter(type -> !type.equals(CorpseType.VANGUARD.label()))
				.noneMatch(type -> CorpseLootTable.defaults().of(type).rows().stream().anyMatch(row -> row.id().equals(id)));
	}

	MeterSwitch.Pace pace(Map<String, Integer> looted, double extraRoll) {
		if (item == null || need <= 0 || !vanguardOnly()) return null;
		String vanguard = CorpseType.VANGUARD.label();
		double others = looted.entrySet().stream().filter(type -> !type.getKey().equals(vanguard)).mapToDouble(type -> each(type.getKey()) * type.getValue()).sum();
		int vanguards = Math.max(1, looted.getOrDefault(vanguard, 0));
		return new MeterSwitch.Pace(each(vanguard) / need, others / vanguards / need, odds(vanguard), rolls(vanguard, extraRoll));
	}

	// null = this corpse doesn't have the item, or the wiki has no weight for it
	Double chance(String corpseType, double extraRoll) {
		Double share = share();
		if (share == null || odds(corpseType) <= 0) return null;
		if (!off() && share >= 1) return 1.0;
		return MeterSwitch.atLeastOne(odds(corpseType) * (off() ? 1 : MeterSwitch.boost(share)), rolls(corpseType, extraRoll));
	}

	private double odds(String corpseType) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(corpseType);
		return table.rows().stream().filter(row -> row.id().equals(rowId())).mapToDouble(CorpseLootTable.Row::weight).sum() / table.totalWeight();
	}

	private static double rolls(String corpseType, double extraRoll) {
		return CorpseLootTable.defaults().of(corpseType).averageRolls() + extraRoll;
	}

	// stored XP moves with every corpse and changes no coins, so the value caches stay
	boolean sameCoins(RngMeter other) {
		return Objects.equals(item, other.item) && need == other.need && boost == other.boost && xp.equals(other.xp);
	}

	double coins(String corpseType, PriceRules rules) {
		if (item == null || need <= 0) return 0;
		Double price = rules.loot(item, rowId());
		return price == null ? 0 : each(corpseType) / need * price;
	}

	// the meter XP these coins stand for, null without a price
	public Double xpOf(double coins, PriceRules rules) {
		Double price = item == null || rules == null ? null : rules.loot(item, rowId());
		return price == null || price <= 0 ? null : coins * need / price;
	}

	boolean picked(String id) {
		String row = rowId();
		if (row != null) return id.equals(row);
		SkyblockItems.Info known = SkyblockItems.defaults().get(item);
		return known != null && id.equals(known.id());
	}

	// null = not in a loot table, like the Frostbitten Dye
	private String rowId() {
		return CorpseLootTable.defaults().id(item);
	}

	static RngMeter fromJson(String text) {
		RngMeter read = GSON.fromJson(text, RngMeter.class);
		return read == null ? NONE : read;
	}

	String toJson() {
		return GSON.toJson(this);
	}
}
