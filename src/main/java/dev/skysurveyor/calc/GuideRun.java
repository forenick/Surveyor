package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Valuer;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;

public final class GuideRun {
	static final String GLOSSY = "GLOSSY_GEMSTONE";

	private GuideRun() {
	}

	public record Setup(Map<String, Double> typed, KeyLoot keyLoot, StatsRange range, int minedShafts, String spawnGem, Fiesta.State fiesta,
			long millis, long patchStart, AverageSpawn averageSpawn, LeftOut leftOut, Boolean fractionalTicks, Boolean openMetal) {
		public Setup {
			// null = a report from before this setting, the calculator always used the middle then
			if (averageSpawn == null) averageSpawn = AverageSpawn.MIDDLE;
			if (leftOut == null) leftOut = LeftOut.NONE;
			// null = a report from before this setting, ticks were always whole then
			if (fractionalTicks == null) fractionalTicks = false;
			if (openMetal == null) openMetal = false;
		}
	}

	public record Result(Learner.Input input, YourNumbers learned, YourNumbers numbers, ShaftModel.Guide guide, TunnelNumbers tunnel) {
		public Redraw.Table table() {
			return new Redraw.Table(learned, numbers, guide);
		}
	}

	public static Result run(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, Setup setup,
			Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside, PriceRules rules) {
		Learner.Input input = input(entries, mining, breaks, setup, values, outside, rules);
		Redraw.Table table = table(input, setup.keyLoot(), setup.openMetal(), rules);
		return new Result(input, table.learned(), table.numbers(), table.guide(),
				TunnelNumbers.of(input, input.data()).withGemShare(SpawnGems.share(input, table.learned(), input.data())));
	}

	private static Learner.Input input(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, Setup setup,
			Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside, PriceRules rules) {
		List<JournalStats.SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks);
		// pick the range first, or Last 5 sessions fills a left out session's place with an older one
		List<JournalStats.SessionSummary> inRange = setup.leftOut().keptSessions(setup.range().sessions(sessions, setup.millis()));
		return new Learner.Input(inRange, values, outside, setup.typed(), setup.patchStart(),
				TextPatterns.defaults(), setup.fiesta(), rules == null ? null : rules.sell(ShaftValue.Part.GLOSSY, GLOSSY), setup.leftOut().keptEntries(entries),
				setup.minedShafts(), setup.spawnGem(), setup.averageSpawn(), Set.copyOf(setup.leftOut().shafts()), setup.fractionalTicks());
	}

	public static Redraw.Table beforeNewest(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, Setup setup,
			Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside, PriceRules rules) {
		JournalEntry newest = entries.stream().max(Comparator.comparingLong(JournalEntry::enteredAt)).orElse(null);
		if (newest == null || entries.size() < 2) return null;
		long until = newest.enteredAt();
		try {
			return table(input(entries.stream().filter(entry -> entry != newest).toList(), mining.stream().filter(entry -> entry.at() <= until).toList(),
					breaks.stream().filter(entry -> entry.from() <= until).toList(), setup, values, outside, rules), setup.keyLoot(), setup.openMetal(), rules);
		} catch (IllegalStateException e) {
			return null;
		}
	}

	static Redraw.Table table(Learner.Input input, KeyLoot keyLoot, boolean openMetal, PriceRules rules) {
		YourNumbers learned = Learner.learn(input, input.data());
		YourNumbers numbers = rules == null ? learned : withKeyLoot(learned, rules, keyLoot);
		ShaftModel.Guide guide = guide(numbers, keyLoot, openMetal, rules);
		if (guide != null) check(guide, numbers);
		return new Redraw.Table(learned, numbers, guide);
	}

	// a NaN gain would show as a red cell, so fail the build instead
	static void check(ShaftModel.Guide guide, YourNumbers numbers) {
		String bad = firstBad(guide);
		if (bad != null) throw new IllegalStateException("Calculator gave " + bad + ", inputs not finite: " + notFinite(guide, numbers));
	}

	private static String firstBad(ShaftModel.Guide guide) {
		// keys that cost more than their loot can make the whole loop a loss
		if (!Double.isFinite(guide.leaving())) return "leaving " + guide.leaving();
		if (!Double.isFinite(guide.skipAll())) return "skip all " + guide.skipAll();
		if (!Double.isFinite(guide.greenOnly())) return "green only " + guide.greenOnly();
		if (!coins(guide.keyLoot())) return "key loot " + guide.keyLoot();
		for (Map.Entry<String, Double> key : new TreeMap<>(guide.keyCosts()).entrySet()) {
			if (!coins(key.getValue())) return key.getKey() + " key price " + key.getValue();
		}
		if (guide.campfireCost() != null && !coins(guide.campfireCost())) return "campfire cost " + guide.campfireCost();
		for (ShaftModel.Row row : guide.rows()) {
			String bad = firstBad(row.gem().name(), row);
			if (bad != null) return bad;
		}
		for (Map.Entry<String, ShaftModel.Row> layout : guide.layouts().entrySet()) {
			String bad = firstBad(layout.getKey(), layout.getValue());
			if (bad != null) return bad;
		}
		return null;
	}

	private static String firstBad(String name, ShaftModel.Row row) {
		for (int k = 0; k < row.lapis().size(); k++) {
			ShaftModel.Shaft shaft = row.lapis().get(k);
			String cell = name + " " + GuideText.lapis(k) + " ";
			if (!coins(shaft.coins())) return cell + "coins " + shaft.coins();
			if (!Double.isFinite(shaft.away())) return cell + "away " + shaft.away();
			if (!Double.isFinite(shaft.gain())) return cell + "gain " + shaft.gain();
			if (shaft.campfire() != null && !Double.isFinite(shaft.campfire())) return cell + "campfire gain " + shaft.campfire();
			if (!Double.isFinite(shaft.pristine())) return cell + "key gain " + shaft.pristine();
		}
		return null;
	}

	private static boolean coins(double value) {
		return Double.isFinite(value) && value >= 0;
	}

	private static String notFinite(ShaftModel.Guide guide, YourNumbers numbers) {
		List<String> out = new ArrayList<>();
		new TreeMap<>(numbers.numbers()).forEach((id, num) -> {
			if (!Double.isFinite(num.value())) out.add(id + " " + num.value() + " (" + num.source() + ")");
		});
		numbers.layouts().forEach((layout, num) -> {
			if (!Double.isFinite(num.efficiency().value())) out.add(layout + " efficiency " + num.efficiency().value());
			if (!Double.isFinite(num.route().value())) out.add(layout + " route " + num.route().value());
			if (!Double.isFinite(num.weight())) out.add(layout + " weight " + num.weight());
		});
		for (ShaftModel.Row row : guide.rows()) {
			if (row.perFine() != null && !Double.isFinite(row.perFine())) out.add(row.gem().name() + " price " + row.perFine());
		}
		return out.isEmpty() ? "none" : String.join(", ", out);
	}

	static Double made(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, long breakAfter, SessionBook ends, StatsRange range,
			long millis, SessionMoney money) {
		return money.of(range.sessions(JournalStats.sessions(entries, mining, breaks, breakAfter, ends), millis)).perHour();
	}

	static Valuer valuer(Function<JournalEntry, ShaftValue> value, Function<MiningEntry, Double> total) {
		return Valuer.ofNets(entry -> MoneyStats.net(value.apply(entry)), entry -> {
			ShaftValue worth = value.apply(entry);
			return worth == null ? null : worth.rare();
		}, total);
	}

	static ShaftModel.Guide guide(YourNumbers numbers, KeyLoot keyLoot, boolean openMetal, PriceRules rules) {
		if (rules == null) return null;
		Map<String, Double> prices = new HashMap<>();
		for (GameData.Gem gem : GameData.defaults().gems()) {
			Double perFine = rules.gemPerFine(ShaftValue.Part.MINED, gem.name());
			if (perFine != null) prices.put(gem.code(), perFine);
		}
		if (prices.isEmpty()) return null;
		Map<String, Double> keys = new HashMap<>();
		for (CorpseType type : CorpseType.KEY_LOOT) {
			Double key = rules.key(CorpseType.key(type.label()));
			if (key != null) keys.put(type.label(), key);
		}
		MetalCorpses metal = openMetal ? MetalCorpses.of(loopLoot(numbers, keyLoot, rules), keys, numbers.data()) : MetalCorpses.NONE;
		return ShaftModel.run(numbers, prices, rules.campfireCost(), keys, metal, numbers.data());
	}

	// Pristine only is about the shaft you're in. in the loop it makes every key a loss, so most shafts go green
	private static double loopLoot(YourNumbers numbers, KeyLoot choice, PriceRules rules) {
		YourNumbers.Num own = numbers.num(NumberId.KEY_LOOT);
		if (choice != KeyLoot.PRISTINE_ONLY || own.source() == YourNumbers.Source.SET) return own.value();
		return wiki(rules, numbers.get(NumberId.EXTRA_ROLL), false);
	}

	static YourNumbers withKeyLoot(YourNumbers numbers, PriceRules rules, KeyLoot choice) {
		YourNumbers.Num own = numbers.num(NumberId.KEY_LOOT);
		if (own.source() == YourNumbers.Source.SET) return numbers;
		if (choice == KeyLoot.OWN && own.source() == YourNumbers.Source.TRACKED) return numbers;
		double value = choice == KeyLoot.PRISTINE_ONLY ? 0 : wiki(rules, numbers.get(NumberId.EXTRA_ROLL), choice == KeyLoot.COMMON);
		return numbers.withNum(NumberId.KEY_LOOT, new YourNumbers.Num(value, YourNumbers.Source.CALCULATED, own.tracked(), own.basis(), own.basisText(), null,
				choice == KeyLoot.OWN ? own.rejected() : null));
	}

	public static double meterInKeyLoot(YourNumbers.Source source, PriceRules rules, KeyLoot choice) {
		if (rules == null) return 0;
		return switch (source) {
			case CALCULATED -> choice == KeyLoot.PRISTINE_ONLY ? 0 : rules.meterCoins(CorpseType.UMBER.label());
			case TRACKED -> rules.settings().rareAtAvg() ? rules.meterCoins(CorpseType.UMBER.label()) : 0;
			default -> 0;
		};
	}

	public static double wiki(PriceRules rules, double extraRoll, boolean common) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(CorpseType.UMBER.label());
		return CorpseLootTable.value(table, row -> {
			if (common && table.rare(row)) return 0.0;
			return rules.loot(row.name(), row.id());
		}, extraRoll).worth() + rules.meterCoins(CorpseType.UMBER.label());
	}
}
