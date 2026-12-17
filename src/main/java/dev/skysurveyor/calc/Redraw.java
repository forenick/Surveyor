package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;

public final class Redraw {
	private final Learner.Input input;
	private final KeyLoot keyLoot;
	private final PriceRules rules;
	private final List<JournalEntry> older;

	public record Table(YourNumbers learned, YourNumbers numbers, ShaftModel.Guide guide) {
		public boolean coloured() {
			return guide != null && numbers.own();
		}
	}

	public Redraw(Learner.Input input, KeyLoot keyLoot, PriceRules rules) {
		this.input = input;
		this.keyLoot = keyLoot;
		this.rules = rules;
		Set<Long> inRange = input.sessions().stream().map(SessionSummary::id).collect(Collectors.toSet());
		older = input.allTime() == null ? List.of() : input.allTime().stream().filter(entry -> !inRange.contains(entry.sessionId())).toList();
	}

	public List<SessionSummary> sessions() {
		return input.sessions();
	}

	public List<JournalEntry> mined() {
		return Learner.sample(input, GameData.defaults());
	}

	public Table of(List<SessionSummary> sessions, Set<Long> without) {
		List<SessionSummary> newestFirst = sessions.stream().sorted(Comparator.comparingLong(SessionSummary::start).reversed()).toList();
		List<JournalEntry> allTime = new ArrayList<>(older);
		allTime.addAll(StatsRange.flat(newestFirst, SessionSummary::entries));
		try {
			return GuideRun.table(input.with(newestFirst, allTime, without), keyLoot, rules);
		} catch (IllegalStateException e) {
			return null;
		}
	}
}
