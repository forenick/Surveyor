package dev.skysurveyor.web;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.calc.ColdModel;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.FiestaScale;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.progression.Rules;
import dev.skysurveyor.progression.StatMap;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.progression.Valued;
import dev.skysurveyor.web.WebSets.Measured;
import dev.skysurveyor.web.WebSets.PerState;

// picked gear to the Calculator's table: the measured numbers, moved by what the picked gear gives more or less
public final class WebCalc {
	// Fortune and Pristine don't give more of these
	private static final Set<String> NOT_GEMS = Set.of("GLOSSY_GEMSTONE", "REFINED_MINERAL");
	private static final String GOLEM = "glacite_golem_pet";

	private final Upgrades upgrades;
	private final WebSets sets;
	private final GameData data;
	private final Map<String, Double> measuredStats;
	private final double spreadPerPoint;

	public WebCalc(Upgrades upgrades, WebSets sets) {
		this.upgrades = upgrades;
		this.sets = sets;
		this.data = GameData.of(sets.measured().fractionalTicks());
		this.measuredStats = GearStats.of(upgrades, sets.measured().gear());
		Map<String, Double> without = Rules.expand(Valued.step(measuredStats, Map.of()), rules());
		double listed = -without.getOrDefault("gemstone_spread", 0.0) - without.getOrDefault(Upgrades.SHAFT + "gemstone_spread", 0.0);
		this.spreadPerPoint = 100 * sets.measured().numbers().get(NumberId.SPREAD) / listed;
	}

	// sold = coins you get for one, by Hypixel's id. one that's missing counts at the file's own price
	public ShaftModel.Guide guide(WebGear gear, Fiesta.State state, Map<String, Double> sold, Map<NumberId, Double> typed) {
		return ShaftModel.run(numbers(gear, state, sold, typed), gemPrices(sold), null, data);
	}

	public YourNumbers numbers(WebGear gear, Fiesta.State state, Map<String, Double> sold, Map<NumberId, Double> typed) {
		Map<String, Double> step = Valued.step(measuredStats, GearStats.of(upgrades, gear));
		step.values().removeIf(x -> Math.abs(x) < 1e-9);
		Map<String, Double> expanded = Rules.expand(step, rules());
		// a point of spread gives less than its 1%. at 1% each, gear with little of it would end up under zero
		expanded.replaceAll((stat, x) -> Upgrades.name(stat).equals("gemstone_spread") ? x * spreadPerPoint : x);
		YourNumbers moved = StatMap.apply(measured(state, sold), expanded, context(state, sold), upgrades.game(), data);
		// the Pristine per looted corpse isn't in the pet's stats
		if (gear.tier(GOLEM) < upgrades.get(GOLEM).tiers().size() - 1) moved = moved.withNum(NumberId.PRISTINE_PER_CORPSE, num(0));
		return typed(moved, typed);
	}

	public YourNumbers measured(Fiesta.State state, Map<String, Double> sold) {
		Measured m = sets.measured();
		PerState s = m.states().get(state);
		Map<NumberId, Num> nums = new EnumMap<>(NumberId.class);
		m.numbers().forEach((id, value) -> nums.put(id, num(value)));
		nums.put(NumberId.GEMS_PER_BLOCK, num(s.gemsPerBlock()));
		nums.put(NumberId.COINS_PER_SPAWN, num(coins(s.spawnItems(), sold)));
		nums.put(NumberId.OTHER, num(coins(s.otherItems(), sold)));
		nums.put(NumberId.LAPIS_LOOT, num(coins(m.lapisItems(), sold)));
		nums.put(NumberId.CAMPFIRE, num(ColdModel.campfireSeconds(m.numbers().get(NumberId.FREEZE), 1)));
		// key corpses aren't on the site
		nums.put(NumberId.KEY_LOOT, num(0));
		nums.put(NumberId.KEY_CLOSE_CALL, num(0));
		Map<String, LayoutNum> layouts = new LinkedHashMap<>();
		m.layouts().forEach((id, l) -> layouts.put(id, new LayoutNum(num(l.efficiency()), num(l.route()), l.weight(), 0, 0, null)));
		return new YourNumbers(nums, m.spawnGem(), YourNumbers.PerState.NONE, layouts, null, null, m.spawnShare());
	}

	public Map<String, Double> gemPrices(Map<String, Double> sold) {
		Map<String, Double> out = new LinkedHashMap<>();
		for (GameData.Gem gem : data.gems()) out.put(gem.code(), price(gemId(gem), sold) / GemYield.RECIPE);
		return out;
	}

	public static String gemId(GameData.Gem gem) {
		return "FLAWLESS_" + gem.name().toUpperCase(Locale.ROOT) + "_GEM";
	}

	private StatMap.Context context(Fiesta.State state, Map<String, Double> sold) {
		Measured m = sets.measured();
		PerState s = m.states().get(state);
		StatMap.Context start = upgrades.game().start();
		return start.withBoost(upgrades.game().boostLevel(measuredStats.getOrDefault("msb_level", 0.0)), start.boostGemSpeed()).withFiesta(FiestaScale.fortune(state, data))
				.withTunnel(m.coldShaft(), m.coldTunnel(), s.tunnelGemsPerBlock(), 1 - m.boostTunnel(), null, m.boostTunnel(), null).withGemShare(gemShare(s, sold));
	}

	private double gemShare(PerState s, Map<String, Double> sold) {
		Map<String, Double> gems = new LinkedHashMap<>(s.spawnItems());
		gems.keySet().removeAll(NOT_GEMS);
		return coins(gems, sold) / coins(s.spawnItems(), sold);
	}

	private Rules.State rules() {
		Map<String, Integer> levels = new LinkedHashMap<>();
		for (Rules.Rule rule : upgrades.rules()) levels.put(rule.id(), (int) Math.round(measuredStats.getOrDefault(rule.levelStat(), 0.0)));
		return new Rules.State(upgrades.rules(), Map.of(Upgrades.SHAFT + "cold_resistance", sets.measured().coldResistance()), levels, List.of());
	}

	private YourNumbers typed(YourNumbers n, Map<NumberId, Double> typed) {
		YourNumbers out = n;
		for (Map.Entry<NumberId, Double> e : typed.entrySet()) out = out.withNum(e.getKey(), num(e.getValue()));
		Double efficiency = typed.get(NumberId.EFFICIENCY);
		if (efficiency == null) return out;
		// the table goes by each layout's own efficiency, so those move along
		double times = efficiency / n.get(NumberId.EFFICIENCY);
		Map<String, LayoutNum> layouts = new LinkedHashMap<>();
		n.layouts().forEach((id, l) -> layouts.put(id,
				new LayoutNum(num(Math.min(1, l.efficiency().value() * times)), l.route(), l.weight(), l.seen(), l.gemShafts(), l.preset())));
		return out.withLayouts(layouts);
	}

	private double coins(Map<String, Double> items, Map<String, Double> sold) {
		double sum = 0;
		for (Map.Entry<String, Double> e : items.entrySet()) sum += e.getValue() * price(e.getKey(), sold);
		return sum;
	}

	private double price(String id, Map<String, Double> sold) {
		Double price = sold.get(id);
		if (price == null) price = sets.prices().get(id);
		if (price == null) throw new IllegalArgumentException("no price for " + id);
		return price;
	}

	private static Num num(double value) {
		return new Num(value, Source.CALCULATED, null, 0, null);
	}
}
