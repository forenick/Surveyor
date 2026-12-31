package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.hud.HudFormat;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.AllTime;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.EfficiencyStats;
import dev.skysurveyor.mining.MiningText;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.PristineCoins;
import dev.skysurveyor.money.RngMeter;
import dev.skysurveyor.util.Format;

// what Stats says about its numbers when you point at them
final class StatsText {
	private StatsText() {
	}

	static List<JournalEntry> mined(List<JournalEntry> shafts) {
		return shafts.stream().filter(Learner::mined).toList();
	}

	static long spawning(List<JournalEntry> shafts) {
		return shafts.stream().filter(e -> e.searchMillis() != null).mapToLong(JournalEntry::searchMillis).sum();
	}

	static long inside(List<JournalEntry> shafts) {
		return shafts.stream().mapToLong(JournalEntry::durationMillis).sum();
	}

	static List<String> mined(int shafts) {
		return List.of("§fShafts §7" + shafts, "§7Mined: your gem mined " + Efficiency.RECORD_MILLIS / 60_000 + " minutes or more, like the Calculator",
				"§8Not mined: left soon after entering, metal shafts and shafts from before mining was tracked");
	}

	static List<String> time(long spawning, long inMined) {
		return List.of("§fWhere the time went", "§7Spawning §f" + Format.duration(spawning), "§7Inside mined shafts §f" + Format.duration(inMined),
				"§8The rest: skipped shafts and the way back");
	}

	static List<String> breaks(long breakMillis, long breakAfter) {
		if (breakMillis <= 0) return List.of();
		return List.of("§7Breaks left out: §f" + Format.duration(breakMillis), breakRule(breakAfter));
	}

	static String breakRule(long breakAfter) {
		return "§8After " + minutes(breakAfter) + " without mining, or while paused, time stops counting per hour";
	}

	static String minutes(long millis) {
		long seconds = millis / 1000;
		return seconds % 60 != 0 ? Format.duration(millis) : seconds / 60 + " min";
	}

	static List<String> corpses(AllTime stats) {
		List<String> tip = new ArrayList<>();
		tip.add("§fShafts with a corpse");
		for (String type : stats.corpsesSeen().keySet()) {
			int with = stats.shaftsWithCorpse().getOrDefault(type, 0);
			tip.add(CorpseType.color(type) + type + " §f" + Format.percent(with, stats.shafts()) + " §8" + with + " of " + stats.shafts() + ", "
					+ String.format(Locale.ROOT, "%.2f", stats.corpsesSeen().get(type) / (double) stats.shafts()) + " a shaft");
		}
		return tip;
	}

	static List<String> efficiency(String which, EfficiencyStats.Group shafts) {
		return List.of("§fEfficiency", "§7Blocks you broke against nonstop mining", "§7" + which + (shafts == null ? "" : ", " + shafts(shafts.shafts())),
				"§8From your first gem block, no Gemstone Spread");
	}

	static List<String> efficiency(EfficiencyStats.Type type, ShaftNames names) {
		EfficiencyStats.Group all = type.all();
		List<String> tip = new ArrayList<>();
		tip.add("§f" + names.name(type.type()) + " §7" + Format.percent(all.median()) + " over " + shafts(all.shafts()));
		if (all.ticks() != null) tip.add("§7" + MiningText.ticks(all.ticks()) + " ticks a block");
		if (type.variants().size() > 1) {
			type.variants().forEach((variant, group) -> tip.add(names.coloredName(type.type(), variant) + " §f" + Format.percent(group.median()) + " §8" + group.shafts()));
		}
		return tip;
	}

	static List<String> seen(String type, Map<String, Integer> variants, ShaftNames names) {
		List<String> tip = new ArrayList<>();
		tip.add("§f" + names.name(type) + " shafts §7" + total(variants));
		variants.forEach((variant, count) -> {
			if (!variant.equals(ShaftNames.LITTLEFOOT)) tip.add(names.coloredName(type, variant) + " §f" + count);
		});
		return tip;
	}

	static int total(Map<String, Integer> variants) {
		return variants.values().stream().mapToInt(Integer::intValue).sum();
	}

	static List<String> perHour(long moneyMillis, long breakAfter, boolean excluded) {
		List<String> tip = new ArrayList<>(List.of("§fCoins / h", "§7Coins over " + Format.duration(moneyMillis) + " shafting",
				"§8Breaks past their first " + minutes(breakAfter) + " left out"));
		if (excluded) tip.add("§8Excluded shafts and their time left out");
		return tip;
	}

	static List<String> meter(RngMeter meter, double coins, boolean dropped, Double xpPerHour, Double best) {
		List<String> tip = new ArrayList<>(List.of("§fRNG meter", "§7" + meter.item() + (meter.off() ? ", not picked now" : ""), "§7Adds " + CoinBreakdown.coins(coins) + " §7/ h"));
		if (dropped) tip.add("§7The one that dropped isn't counted on top");
		Double share = meter.share();
		if (share != null) {
			tip.add("§7Filled §f" + Format.number(Math.round(meter.stored())) + " §7of " + brief(meter.need()) + ", §f" + RngMeter.percent(share));
		}
		if (xpPerHour != null) {
			tip.add("§7XP §f" + Format.number(Math.round(xpPerHour)) + " / h");
			if (share != null && share < 1) tip.add("§7Full in §f" + hours(Math.round((meter.need() - meter.stored()) / xpPerHour * 3_600_000)) + " §7of shafting");
		}
		if (best != null) {
			tip.add("§7Take it off at §f" + String.format(Locale.ROOT, "%.2f", best * 100) + "%§7, §f" + Format.number(Math.round(best * meter.need())) + " XP");
		}
		return tip;
	}

	static List<String> pristine(PristineCoins pristine) {
		List<String> tip = new ArrayList<>();
		tip.add("§fPristine from corpses §6" + Coins.format(pristine.coins()));
		tip.add("§7From your Glacite Golem, in " + pristine.shafts() + " mined " + (pristine.shafts() == 1 ? "shaft" : "shafts"));
		boolean first = true;
		for (Map.Entry<String, PristineCoins.Type> type : pristine.byCoins()) {
			String each = first ? " §8" + Coins.format(type.getValue().each()) + " a corpse" : "";
			tip.add(CorpseType.color(type.getKey()) + type.getKey() + " §f" + Coins.format(type.getValue().coins()) + each);
			first = false;
		}
		tip.add("§8Part of Mined gems, not on top");
		return tip;
	}

	static List<Map.Entry<String, MoneyStats.TypeCoins>> bestFirst(MoneyStats mined) {
		return mined.types().entrySet().stream().sorted((a, b) -> Double.compare(b.getValue().each(), a.getValue().each())).toList();
	}

	static String brief(double value) {
		return HudFormat.format(HudValue.Kind.INTEGER, 1, Math.round(value));
	}

	static String hours(long millis) {
		return millis < 3_600_000 ? Format.duration(millis) : Math.round(millis / 3_600_000.0) + "h";
	}

	private static String shafts(int count) {
		return count + (count == 1 ? " shaft" : " shafts");
	}
}
