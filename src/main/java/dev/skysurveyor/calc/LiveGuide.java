package dev.skysurveyor.calc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.Patches;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LiveJournal;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.PriceRules;

// the guide for the entry title + hud, same range as the guide tab. redone when the journal, prices or typed numbers change. client thread
public final class LiveGuide {
	// kept while the game runs, not saved. ur play changes, so recent sessions
	private static StatsRange range = StatsRange.LAST_5_SESSIONS;

	private int entries = -1;
	private JournalEntry firstEntry;
	private int mining = -1;
	private MiningEntry firstMining;
	private int changes = -1;
	private Map<String, Double> typed;
	private StatsRange builtRange;
	private YourNumbers numbers;
	private ShaftModel.Guide guide;

	public static StatsRange range() {
		return range;
	}

	public static void range(StatsRange value) {
		range = value;
	}

	public YourNumbers numbers() {
		update();
		return numbers;
	}

	// null = no prices yet
	public ShaftModel.Guide guide() {
		update();
		return guide;
	}

	private void update() {
		LiveJournal journal = Surveyor.JOURNAL;
		Map<String, Double> nowTyped = Surveyor.SETTINGS.get().calculator().typed();
		int nowChanges = Surveyor.MONEY.changes();
		if (journal.entryCount() == entries && journal.firstEntry() == firstEntry && journal.miningCount() == mining
				&& journal.firstMining() == firstMining && nowChanges == changes && nowTyped.equals(typed) && builtRange == range) {
			return;
		}
		entries = journal.entryCount();
		firstEntry = journal.firstEntry();
		mining = journal.miningCount();
		firstMining = journal.firstMining();
		changes = nowChanges;
		typed = nowTyped;
		builtRange = range;
		List<SessionSummary> sessions = JournalStats.sessions(journal.entries(), journal.mining(0), journal.breaks());
		numbers = learn(range.sessions(sessions, System.currentTimeMillis()), nowTyped);
		guide = run(numbers);
	}

	public static YourNumbers learn(List<SessionSummary> inRange, Map<String, Double> typed) {
		Patches.Patch patch = Patches.defaults().newest();
		return Learner.learn(new Learner.Input(inRange, Surveyor.MONEY::value, Surveyor.MONEY::value, typed,
				patch == null ? 0 : patch.startMillis(), TextPatterns.defaults()), GameData.defaults());
	}

	// null = no prices yet
	public static ShaftModel.Guide run(YourNumbers numbers) {
		PriceRules rules = Surveyor.MONEY.rules();
		if (rules == null) return null;
		Map<String, Double> prices = new HashMap<>();
		for (GameData.Gem gem : GameData.defaults().gems()) {
			Double perFine = rules.gemPerFine(gem.name());
			if (perFine != null) prices.put(gem.code(), perFine);
		}
		return prices.isEmpty() ? null : ShaftModel.run(numbers, prices, rules.campfireCost(), GameData.defaults());
	}
}
