package dev.skysurveyor.calc;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;

public final class GuideRun {
	static final String GLOSSY = "GLOSSY_GEMSTONE";

	private GuideRun() {
	}

	public record Setup(Map<String, Double> typed, KeyLoot keyLoot, StatsRange range, int minedShafts, String spawnGem, Fiesta.State fiesta,
			long millis, long patchStart) {
	}

	public record Result(Learner.Input input, YourNumbers learned, YourNumbers numbers, ShaftModel.Guide guide, TunnelNumbers tunnel) {
	}

	public static Result run(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, Setup setup,
			Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside, PriceRules rules) {
		List<JournalStats.SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks);
		Learner.Input input = new Learner.Input(setup.range().sessions(sessions, setup.millis()), values, outside, setup.typed(), setup.patchStart(),
				TextPatterns.defaults(), setup.fiesta(), rules == null ? null : rules.sell(ShaftValue.Part.GLOSSY, GLOSSY), entries, setup.minedShafts(), setup.spawnGem());
		YourNumbers learned = Learner.learn(input, GameData.defaults());
		YourNumbers numbers = rules == null ? learned : LiveGuide.withKeyLoot(learned, rules, setup.keyLoot());
		return new Result(input, learned, numbers, LiveGuide.run(numbers, rules), TunnelNumbers.of(input, GameData.defaults()));
	}
}
