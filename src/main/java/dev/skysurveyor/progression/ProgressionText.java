package dev.skysurveyor.progression;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.skysurveyor.util.Format;

public final class ProgressionText {
	public static final String GOLD = "§6";
	public static final String GAIN = "§a";
	public static final String LOSS = "§c";
	public static final String NONE = "§8-";

	private static final Map<String, String[]> STATS = new LinkedHashMap<>();

	static {
		STATS.put("pristine", new String[] {"Pristine", "§5"});
		STATS.put("mining_fortune", new String[] {"Mining Fortune", GOLD});
		STATS.put("gemstone_fortune", new String[] {"Gemstone Fortune", GOLD});
		STATS.put("fortune_per_cold", new String[] {"Mining Fortune per Cold", GOLD});
		STATS.put("mining_speed", new String[] {"Mining Speed", GOLD});
		STATS.put("gem_speed", new String[] {"Mining Speed on gems", GOLD});
		STATS.put("gemstone_spread", new String[] {"Gemstone Spread", "§e"});
		STATS.put("cold_resistance", new String[] {"Cold Resistance", "§b"});
		STATS.put("cold_saved", new String[] {"Cold from mobs saved", "§f"});
		STATS.put("msb_level", new String[] {"Ability level", GAIN});
		STATS.put("cooldown_reduction", new String[] {"Ability cooldown", GAIN});
		STATS.put("shaft_chance", new String[] {"Shaft chance", "§f"});
		STATS.put("extra_corpse_chance", new String[] {"Extra corpse chance", "§f"});
	}

	private static final Map<String, String> RARITY = Map.of("COMMON", "§f", "UNCOMMON", "§a", "RARE", "§9", "EPIC", "§5", "LEGENDARY", "§6", "MYTHIC",
			"§d", "DIVINE", "§b", "SPECIAL", "§c", "VERY_SPECIAL", "§c");

	private static final Map<String, String> POWDER = Map.of("mithril", "§2", "gemstone", "§d", "glacite", "§b");

	private ProgressionText() {
	}

	public static String powderColour(String powder) {
		return POWDER.getOrDefault(powder, "§f");
	}

	public static String powder(String powder, double amount) {
		return powderColour(powder) + (amount < 999.5 ? Long.toString(Math.round(amount)) : two(amount));
	}

	public static String powderName(String powder) {
		return Character.toUpperCase(powder.charAt(0)) + powder.substring(1) + " Powder";
	}

	public static String two(double coins) {
		double a = Math.abs(coins);
		if (a >= 995e6) return digits(a / 1e9) + "B";
		if (a >= 995e3) return digits(a / 1e6) + "M";
		if (a >= 999.5) return digits(a / 1e3) + "k";
		return String.format(Locale.ROOT, "%.1fk", a / 1e3);
	}

	private static String digits(double x) {
		return new BigDecimal(x).round(new MathContext(2)).stripTrailingZeros().toPlainString();
	}

	public static String price(double coins) {
		if (coins >= 999_950_000) return Format.decimal(coins / 1e9) + "B";
		if (coins >= 999_500) return Format.decimal(coins / 1e6) + "M";
		if (coins >= 999.5) return Math.round(coins / 1e3) + "k";
		return Long.toString(Math.round(coins));
	}

	public static String priceText(Double coins) {
		return coins == null ? NONE : GOLD + (coins == 0 ? "Free" : price(coins));
	}

	// under 50 coins the text says 0.0k, and that is no loss
	public static String gain(double coins) {
		return (coins <= -50 ? LOSS + "-" : GAIN + "+") + two(coins);
	}

	public static String perMillion(Valued v) {
		return v.perMillion() == null || v.gain() <= 0 ? NONE : GAIN + "+" + two(v.perMillion());
	}

	public static String payback(Valued v) {
		return v.payback() == null || v.payback() == 0 ? NONE : "§f" + hours(v.payback());
	}

	public static String hours(double h) {
		if (h < 1) return Math.max(1, Math.round(h * 60)) + "m";
		if (h < 10) {
			long m = Math.round(h * 6) * 10;
			return m % 60 == 0 ? m / 60 + "h" : m / 60 + "h " + m % 60 + "m";
		}
		return String.format(Locale.ROOT, "%,d", new BigDecimal(h).round(new MathContext(2)).longValue()) + "h";
	}

	public static String lasts(double minutes) {
		return "§f" + hours(minutes / 60);
	}

	public static String each(double coins) {
		if (coins == 0) return "Free";
		if (coins >= 999_950) return Format.decimal(coins / 1e6) + "M";
		if (coins >= 999.5) return digits(coins / 1e3) + "k";
		return Long.toString(Math.round(coins));
	}

	public static String points(double x) {
		double a = Math.abs(x);
		if (Math.abs(a - Math.rint(a)) < 1e-9) return Long.toString(Math.round(a));
		return new BigDecimal(a).round(new MathContext(2)).stripTrailingZeros().toPlainString();
	}

	public static String target(Rules.Rule rule, double total) {
		return "to " + points(total) + " " + statName(rule.of());
	}

	public static String statName(String stat) {
		Rules.Rule rule = rule(stat);
		if (rule != null) return rule.name() + " level";
		String[] s = STATS.get(stat);
		return s == null ? stat : s[0];
	}

	private static Rules.Rule rule(String stat) {
		return stat.startsWith(Rules.LEVEL) ? Upgrades.current().rule(stat.substring(Rules.LEVEL.length())) : null;
	}

	public static String statColour(String stat) {
		Rules.Rule rule = rule(stat);
		if (rule != null) return statColour(Upgrades.name(rule.gives().keySet().iterator().next()));
		String[] s = STATS.get(stat);
		return s == null ? "§f" : s[1];
	}

	public static String stat(String stat, double points) {
		String colour = statColour(stat);
		if (stat.equals("cooldown_reduction")) return colour + (points > 0 ? "-" : "+") + points(points) + "% " + statName(stat);
		String unit = stat.equals("shaft_chance") || stat.equals("extra_corpse_chance") || stat.equals("cold_saved") ? "%" : "";
		return colour + (points < 0 ? "-" : "+") + points(points) + unit + " " + statName(stat);
	}

	public record Gives(String stat, double points, double gain, Double pointPrice) {
	}

	public static List<Gives> gives(Valued v) {
		List<Gives> out = new ArrayList<>();
		for (Valued.StatPart p : v.parts()) out.add(new Gives(p.stat(), p.points(), p.gain(), p.pointPrice()));
		out.sort(Comparator.comparingDouble((Gives g) -> Math.abs(g.gain())).reversed());
		return out;
	}

	public record Extra(String stat, double points, String rule) {
	}

	public static List<Extra> extras(Valued v) {
		List<Extra> out = new ArrayList<>();
		v.derived().forEach((key, x) -> {
			if (x == 0) return;
			String from = "";
			for (Rules.Rule r : Upgrades.current().rules()) {
				if (r.gives().containsKey(key)) from = r.name();
			}
			out.add(new Extra(Upgrades.name(key), x, from));
		});
		return out;
	}

	public static String rarity(String tier) {
		String c = tier == null ? null : RARITY.get(tier);
		return c == null ? "§f" : c;
	}

	public static String chipColour(ProgressionList.Chip chip) {
		return statColour(chip.stats().getFirst());
	}

	public static String tree(String name) {
		return name.startsWith("Heart of the Mountain") ? "HOTM" + name.substring("Heart of the Mountain".length()) : name;
	}
}
