package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;

public final class GuideRun {
	static final String GLOSSY = "GLOSSY_GEMSTONE";

	private GuideRun() {
	}

	public record Setup(Map<String, Double> typed, KeyLoot keyLoot, StatsRange range, int minedShafts, String spawnGem, Fiesta.State fiesta,
			long millis, long patchStart, AverageSpawn averageSpawn, LeftOut leftOut) {
		public Setup {
			// older reports used the middle
			if (averageSpawn == null) averageSpawn = AverageSpawn.MIDDLE;
			if (leftOut == null) leftOut = LeftOut.NONE;
		}

		public Setup(Map<String, Double> typed, KeyLoot keyLoot, StatsRange range, int minedShafts, String spawnGem, Fiesta.State fiesta,
				long millis, long patchStart, AverageSpawn averageSpawn) {
			this(typed, keyLoot, range, minedShafts, spawnGem, fiesta, millis, patchStart, averageSpawn, LeftOut.NONE);
		}

		public Setup withLeftOut(LeftOut value) {
			return new Setup(typed, keyLoot, range, minedShafts, spawnGem, fiesta, millis, patchStart, averageSpawn, value);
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
		Redraw.Table table = table(input, setup.keyLoot(), rules);
		return new Result(input, table.learned(), table.numbers(), table.guide(), TunnelNumbers.of(input, GameData.defaults()));
	}

	private static Learner.Input input(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, Setup setup,
			Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside, PriceRules rules) {
		List<JournalStats.SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks);
		// range first, order matters
		List<JournalStats.SessionSummary> inRange = setup.leftOut().keptSessions(setup.range().sessions(sessions, setup.millis()));
		return new Learner.Input(inRange, values, outside, setup.typed(), setup.patchStart(),
				TextPatterns.defaults(), setup.fiesta(), rules == null ? null : rules.sell(ShaftValue.Part.GLOSSY, GLOSSY), setup.leftOut().keptEntries(entries),
				setup.minedShafts(), setup.spawnGem(), setup.averageSpawn(), Set.copyOf(setup.leftOut().shafts()));
	}

	public static Redraw.Table beforeNewest(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, Setup setup,
			Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside, PriceRules rules) {
		JournalEntry newest = entries.stream().max(Comparator.comparingLong(JournalEntry::enteredAt)).orElse(null);
		if (newest == null || entries.size() < 2) return null;
		long until = newest.enteredAt();
		try {
			return table(input(entries.stream().filter(entry -> entry != newest).toList(), mining.stream().filter(entry -> entry.at() <= until).toList(),
					breaks.stream().filter(entry -> entry.from() <= until).toList(), setup, values, outside, rules), setup.keyLoot(), rules);
		} catch (IllegalStateException e) {
			return null;
		}
	}

	static Redraw.Table table(Learner.Input input, KeyLoot keyLoot, PriceRules rules) {
		YourNumbers learned = Learner.learn(input, GameData.defaults());
		YourNumbers numbers = rules == null ? learned : LiveGuide.withKeyLoot(learned, rules, keyLoot);
		ShaftModel.Guide guide = LiveGuide.run(numbers, rules);
		if (guide != null) check(guide, numbers);
		return new Redraw.Table(learned, numbers, guide);
	}

	static void check(ShaftModel.Guide guide, YourNumbers numbers) {
		String bad = firstBad(guide);
		if (bad != null) throw new IllegalStateException("Calculator gave " + bad + ", inputs not finite: " + notFinite(guide, numbers));
	}

	private static String firstBad(ShaftModel.Guide guide) {
		if (!coins(guide.leaving())) return "leaving " + guide.leaving();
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
}
