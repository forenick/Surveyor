package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Rejected;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.Stats;

public final class Layouts {
	public static final int MIN_SHAFTS = 1;
	public static final int LAST_SHAFTS = 5;
	// display choice: own layout odds count in full from here, mixed with even odds until then
	public static final int FULL_GEM_SHAFTS = 20;
	// config keys, never rename
	private static final Pattern KEY = Pattern.compile("^" + NumberId.EFFICIENCY.key() + "_([A-Z]{4}_\\w)$");

	private static final String ROUTE = "route";
	private static final Pattern ROUTE_KEY = Pattern.compile("^" + ROUTE + "_([A-Z]{4}(_\\w)?)$");
	// not 1 or 2: leaving early out of boredom would cut a route short
	public static final int MIN_ROUTE_SHAFTS = 3;
	public static final double ROUTE_FLOOR = 0.7;
	static final int ROUTE_COLD = -90;
	private static final double MAX_ROUTE = 100_000;

	private Layouts() {
	}

	public static String routeGroup(GameData.Layout layout) {
		return crystalGroup(layout) ? "CRYS" : layout.id();
	}

	public static String routeKey(GameData.Layout layout) {
		return ROUTE + "_" + routeGroup(layout);
	}

	public static String routeName(ShaftNames names, GameData.Layout layout) {
		return crystalGroup(layout) ? "Crystal" : name(names, layout);
	}

	public static boolean isRouteKey(String key) {
		return ROUTE_KEY.matcher(key).matches();
	}

	public static boolean validRoute(double value) {
		return Double.isFinite(value) && value >= 0 && value <= MAX_ROUTE;
	}

	public static Double parseRoute(String text) {
		String t = NumberId.commas(text.strip().replace(" ", ""));
		if (t == null || t.isEmpty()) return null;
		try {
			double value = Double.parseDouble(t);
			return validRoute(value) ? value : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public static String formatRoute(double blocks) {
		return blocks <= 0 ? "0" : Format.number(Math.round(blocks));
	}

	static boolean routeDone(JournalEntry entry) {
		Shaft.ExitReason exit = entry.exitReason();
		return (exit == Shaft.ExitReason.BYE || exit == Shaft.ExitReason.WARP) && entry.coldAtExit() != null && entry.coldAtExit() > ROUTE_COLD
				&& entry.mining() != null && entry.mining().blocks() > 0;
	}

	private static boolean coldEnded(JournalEntry entry) {
		Shaft.ExitReason exit = entry.exitReason();
		return exit == Shaft.ExitReason.DEATH || entry.coldAtExit() != null && entry.coldAtExit() <= ROUTE_COLD;
	}

	public static String typedKey(GameData.Layout layout) {
		return NumberId.EFFICIENCY.key() + "_" + layout.group();
	}

	public static String movedCrystalKey(String key) {
		String id = layoutOf(key);
		GameData.Layout layout = id == null ? null : GameData.defaults().layout(id);
		return layout == null || !crystalGroup(layout) ? null : typedKey(layout);
	}

	public static boolean crystalGroup(GameData.Layout layout) {
		return !layout.group().equals(layout.id());
	}

	public static String layoutOf(String key) {
		Matcher m = KEY.matcher(key);
		return m.matches() ? m.group(1) : null;
	}

	public static String format(double efficiency) {
		return Format.decimal(efficiency * 100) + "%";
	}

	public static String groupName(ShaftNames names, GameData.Layout layout, GameData data) {
		return crystalGroup(layout) ? "BP" + data.gem(layout.gem()).breakingPower() + " crystal" : name(names, layout);
	}

	public static String name(ShaftNames names, GameData.Layout layout) {
		return names.shaftName(layout.gem(), layout.variant());
	}

	public static Double preset(YourNumbers n, GameData.Layout layout, GameData data) {
		GameData.Gem gem = data.gem(layout.gem());
		GameData.Card card = layout.card();
		if (gem == null || card == null) return null;
		double ticks = n.get(YourNumbers.ticksOf(gem.strength()));
		double boostTicks = ShaftModel.boostTicks(n, gem.strength(), ticks, data);
		double b = n.get(NumberId.BOOST);
		double close = n.get(NumberId.STEP_CLOSE);
		double move = n.get(NumberId.STEP_MOVES) * card.moves();
		double made = b / (boostTicks + close * card.closeBoost() + move) + (1 - b) / (ticks + close * card.close() + move);
		return made / (b / boostTicks + (1 - b) / ticks);
	}

	private static Map<String, Double> presets(YourNumbers n, GameData data) {
		Map<String, Double> out = new HashMap<>();
		for (GameData.Layout layout : data.layouts()) out.put(layout.id(), preset(n, layout, data));
		return out;
	}

	static Double presetMean(YourNumbers n, GameData data) {
		return presetMean(presets(n, data), data);
	}

	private static Double presetMean(Map<String, Double> presets, GameData data) {
		Map<String, Double> perRoute = new LinkedHashMap<>();
		for (GameData.Layout layout : data.layouts()) {
			Double preset = presets.get(layout.id());
			if (preset != null) perRoute.putIfAbsent(routeGroup(layout), preset);
		}
		return perRoute.isEmpty() ? null : perRoute.values().stream().mapToDouble(Double::doubleValue).average().orElseThrow();
	}

	// the cards hold one player's step times. level = your efficiency against theirs, it scales every route
	private static Num level(YourNumbers n, Learner.MinedShafts mined, Map<String, Double> presets, Double mean, GameData data) {
		if (mean == null || mean <= 0) return null;
		if (n.num(NumberId.EFFICIENCY).source() == Source.SET) return new Num(n.get(NumberId.EFFICIENCY) / mean, Source.SET, null, 0, null);
		Function<JournalEntry, Double> ofRoute = entry -> {
			Double efficiency = Valid.efficiency(entry.mining(), data);
			GameData.Layout layout = data.layout(entry.shaftId());
			Double preset = layout == null ? null : presets.get(layout.id());
			return efficiency != null && preset != null && preset > 0 ? efficiency / preset : null;
		};
		Learner.Picked picked = mined.pick(entry -> Learner.teaches(ofRoute.apply(entry)));
		int count = picked.shafts().size();
		if (count == 0) return new Num(1, Source.START, null, 0, null);
		double own = Stats.median(picked.shafts().stream().map(ofRoute).toList());
		return new Num(own, Source.TRACKED, own, count, "shafts", null, null, picked.older());
	}

	static Double scaled(Double preset, Num level) {
		if (preset == null) return null;
		return level == null ? preset : Math.min(1, preset * level.value());
	}

	static double blend(double tracked, int basis, double preset) {
		return Learner.mix(tracked, basis, LAST_SHAFTS, preset);
	}

	static YourNumbers learn(YourNumbers n, Learner.MinedShafts mined, List<JournalEntry> allTime,
			Map<String, Double> typed, GameData data) {
		boolean typedLevel = n.num(NumberId.EFFICIENCY).source() == Source.SET;
		Map<String, List<Double>> own = new HashMap<>();
		Map<String, List<Double>> cut = new HashMap<>();
		Map<String, List<Double>> routes = new HashMap<>();
		Map<String, List<Double>> cold = new HashMap<>();
		for (JournalEntry entry : mined.ever()) {
			Double efficiency = Valid.measured(entry.mining(), data);
			GameData.Layout layout = data.layout(entry.shaftId());
			if (layout == null) continue;
			if (routeDone(entry) && !(layout.route() > 0 && entry.mining().blocks() < ROUTE_FLOOR * layout.route())) {
				routes.computeIfAbsent(routeGroup(layout), id -> new ArrayList<>()).add((double) entry.mining().blocks());
			} else if (coldEnded(entry)) {
				cold.computeIfAbsent(routeGroup(layout), id -> new ArrayList<>()).add((double) entry.mining().blocks());
			}
			if (efficiency == null) continue;
			(NumberId.EFFICIENCY.validTracked(efficiency) ? own : cut).computeIfAbsent(layout.group(), id -> new ArrayList<>()).add(efficiency);
		}
		own.replaceAll((group, list) -> last(list));
		cut.replaceAll((group, list) -> last(list));
		routes.replaceAll((group, list) -> last(list));
		cold.replaceAll((group, list) -> last(list));

		Map<String, Integer> seen = new HashMap<>();
		Map<String, Integer> perGem = new HashMap<>();
		for (JournalEntry entry : allTime) {
			GameData.Layout layout = data.layout(entry.shaftId());
			if (layout == null) continue;
			seen.merge(layout.id(), 1, Integer::sum);
			perGem.merge(layout.gem(), 1, Integer::sum);
		}

		Map<String, Double> presets = presets(n, data);
		Num level = level(n, mined, presets, presetMean(presets, data), data);
		Map<String, LayoutNum> out = new LinkedHashMap<>();
		for (GameData.Layout layout : data.layouts()) {
			GameData.Gem gem = data.gem(layout.gem());
			if (gem == null) continue;
			List<Double> mine = own.get(layout.group());
			List<Double> over = mine == null ? cut.get(layout.group()) : null;
			Rejected rejected = over == null ? null : new Rejected(Stats.median(over), over.size(), "shafts");
			Double tracked = mine == null ? null : Stats.median(mine);
			int basis = mine == null ? 0 : mine.size();
			String unit = mine == null ? null : "shafts";
			Double set = typed.get(typedKey(layout));
			Double preset = presets.get(layout.id());
			Double route = scaled(preset, level);
			Num num;
			if (set != null && NumberId.EFFICIENCY.valid(set)) {
				num = new Num(set, Source.SET, tracked, basis, unit);
			} else if (!typedLevel && basis >= MIN_SHAFTS) {
				num = new Num(route == null ? tracked : blend(tracked, basis, route), Source.TRACKED, tracked, basis, unit);
			} else if (route != null) {
				num = new Num(route, Source.CALCULATED, tracked, basis, unit);
			} else {
				num = new Num(n.get(NumberId.EFFICIENCY), Source.CALCULATED, tracked, basis, unit);
			}
			int ofGem = perGem.getOrDefault(layout.gem(), 0);
			int here = seen.getOrDefault(layout.id(), 0);
			// unconfirmed: that a gem's layouts are equally likely
			double even = 1.0 / data.layoutsOf(layout.gem()).size();
			double weight = ofGem == 0 ? even : Learner.mix((double) here / ofGem, ofGem, FULL_GEM_SHAFTS, even);
			out.put(layout.id(), new LayoutNum(num.withRejected(typedLevel ? null : rejected), route(layout, routes.get(routeGroup(layout)), cold.get(routeGroup(layout)), typed), weight, here, ofGem, preset));
		}
		return n.withLayouts(out, level);
	}

	private static List<Double> last(List<Double> oldestFirst) {
		return oldestFirst.subList(Math.max(0, oldestFirst.size() - LAST_SHAFTS), oldestFirst.size());
	}

	private static Num route(GameData.Layout layout, List<Double> left, List<Double> cold, Map<String, Double> typed) {
		Double tracked = left == null ? null : Stats.median(left);
		int basis = left == null ? 0 : left.size();
		// the cold ended these before the route was done, so the route is at least that long
		if (basis >= MIN_ROUTE_SHAFTS && cold != null) tracked = Math.max(tracked, Collections.max(cold));
		String unit = left == null ? null : "shafts";
		Double set = typed.get(routeKey(layout));
		if (set != null && validRoute(set)) return new Num(set, Source.SET, tracked, basis, unit);
		if (basis >= MIN_ROUTE_SHAFTS) return new Num(tracked, Source.TRACKED, tracked, basis, unit);
		if (layout.route() <= 0) return new Num(layout.route(), Source.START, tracked, basis, unit);
		double most = Math.max(left == null ? 0 : Collections.max(left), cold == null ? 0 : Collections.max(cold));
		return new Num(Math.max(layout.route(), most), Source.CALCULATED, tracked, basis, unit);
	}
}
