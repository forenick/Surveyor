package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.Stats;

// efficiency per shaft layout (calculator-design.md, research/17)
public final class Layouts {
	// from the 1st shaft, like the one efficiency (nick 11-26). 1 shaft is off by 2 to 2.5 pts (research/17 s1)
	public static final int MIN_SHAFTS = 1;
	// own layout odds per gem from this many shafts of it. display choice
	public static final int MIN_GEM_SHAFTS = 10;
	// config.json keys, never rename: efficiency_PERI_2, efficiency_CRYS_9 (crystals per bp since alpha.19)
	private static final Pattern KEY = Pattern.compile("^" + NumberId.EFFICIENCY.key() + "_([A-Z]{4}_\\w)$");

	private Layouts() {
	}

	public static String typedKey(GameData.Layout layout) {
		return NumberId.EFFICIENCY.key() + "_" + layout.group();
	}

	public static boolean crystalGroup(GameData.Layout layout) {
		return !layout.group().equals(layout.id());
	}

	// null = not a layout key
	public static String layoutOf(String key) {
		Matcher m = KEY.matcher(key);
		return m.matches() ? m.group(1) : null;
	}

	// 1 decimal, layouts are 1 to 5 pts apart
	public static String format(double efficiency) {
		return Format.decimal(efficiency * 100) + "%";
	}

	// "Peridot 2", "BP9 crystal"
	public static String groupName(ShaftNames names, GameData.Layout layout, GameData data) {
		return crystalGroup(layout) ? "BP" + data.gem(layout.gem()).breakingPower() + " crystal" : name(names, layout);
	}

	// "Peridot 2", "Peridot crystal"
	public static String name(ShaftNames names, GameData.Layout layout) {
		return names.name(layout.gem()) + " " + (layout.variant().equals(ShaftNames.CRYSTAL) ? "crystal" : layout.variant());
	}

	// n = every other number, ticks + lost ticks in. mined = in range, allTime = every shaft
	// per group (a layout, crystals per bp): typed, tracked from MIN_SHAFTS on it, else ur level
	// a typed Efficiency is the level + beats tracked layouts
	static Map<String, LayoutNum> learn(YourNumbers n, List<JournalEntry> mined, List<JournalEntry> allTime, Map<String, Double> typed,
			GameData data) {
		boolean typedLevel = n.num(NumberId.EFFICIENCY).source() == Source.SET;
		// level = share of the time mining, so gems w/ other ticks compare
		List<Double> levels = new ArrayList<>();
		Map<String, List<Double>> own = new HashMap<>();
		for (JournalEntry entry : mined) {
			Double efficiency = Efficiency.shown(entry.mining());
			GameData.Gem gem = data.gem(entry.shaftType());
			if (efficiency == null || !Double.isFinite(efficiency) || gem == null) continue;
			GameData.Layout layout = data.layout(entry.shaftId());
			levels.add(efficiency * ShaftModel.toShare(n, gem.strength(), data));
			if (layout != null) own.computeIfAbsent(layout.group(), id -> new ArrayList<>()).add(efficiency);
		}
		double level = typedLevel || levels.isEmpty() ? ShaftModel.timeMining(n, data) : Stats.median(levels);

		Map<String, Integer> seen = new HashMap<>();
		Map<String, Integer> perGem = new HashMap<>();
		for (JournalEntry entry : allTime) {
			GameData.Layout layout = data.layout(entry.shaftId());
			if (layout == null) continue;
			seen.merge(layout.id(), 1, Integer::sum);
			perGem.merge(layout.gem(), 1, Integer::sum);
		}

		Map<String, LayoutNum> out = new LinkedHashMap<>();
		for (GameData.Layout layout : data.layouts()) {
			GameData.Gem gem = data.gem(layout.gem());
			if (gem == null) continue;
			List<Double> mine = own.get(layout.group());
			Double tracked = mine == null ? null : Stats.median(mine);
			int basis = mine == null ? 0 : mine.size();
			String unit = mine == null ? null : "shafts";
			Double set = typed.get(typedKey(layout));
			Num num;
			if (set != null && NumberId.EFFICIENCY.valid(set)) {
				num = new Num(set, Source.SET, tracked, basis, unit);
			} else if (!typedLevel && basis >= MIN_SHAFTS) {
				num = new Num(tracked, Source.TRACKED, tracked, basis, unit);
			} else {
				num = new Num(level / ShaftModel.toShare(n, gem.strength(), data), Source.CALCULATED, tracked, basis, unit);
			}
			int ofGem = perGem.getOrDefault(layout.gem(), 0);
			int here = seen.getOrDefault(layout.id(), 0);
			// even till MIN_GEM_SHAFTS, variant odds unconfirmed
			double weight = ofGem >= MIN_GEM_SHAFTS ? (double) here / ofGem : 1.0 / data.layoutsOf(layout.gem()).size();
			out.put(layout.id(), new LayoutNum(num, weight, here, ofGem));
		}
		return out;
	}
}
