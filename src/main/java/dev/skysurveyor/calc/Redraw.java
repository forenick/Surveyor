package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
	private final boolean openMetal;
	private final PriceRules rules;
	private final List<JournalEntry> older;
	// not thread safe, in game only the guide worker uses it
	private final Map<Long, Table> withoutShaft = new HashMap<>();

	public record Table(YourNumbers learned, YourNumbers numbers, ShaftModel.Guide guide) {
		public boolean coloured() {
			return guide != null && numbers.own();
		}
	}

	public Redraw(Learner.Input input, KeyLoot keyLoot, boolean openMetal, PriceRules rules) {
		this.input = input;
		this.keyLoot = keyLoot;
		this.openMetal = openMetal;
		this.rules = rules;
		Set<Long> inRange = input.sessions().stream().map(SessionSummary::id).collect(Collectors.toSet());
		older = input.allTime() == null ? List.of() : input.allTime().stream().filter(entry -> !inRange.contains(entry.sessionId())).toList();
	}

	public List<SessionSummary> sessions() {
		return input.sessions();
	}

	public List<JournalEntry> mined() {
		return Learner.sample(input, input.data());
	}

	public Table of(List<SessionSummary> sessions, Set<Long> without) {
		List<SessionSummary> newestFirst = sessions.stream().sorted(Comparator.comparingLong(SessionSummary::start).reversed()).toList();
		List<JournalEntry> allTime = new ArrayList<>(older);
		allTime.addAll(StatsRange.flat(newestFirst, SessionSummary::entries));
		return table(newestFirst, allTime, without);
	}

	public Table without(JournalEntry shaft) {
		return withoutShaft.computeIfAbsent(shaft.enteredAt(), id -> table(input.sessions(), input.allTime(), Set.of(id)));
	}

	public Table without(SessionSummary session) {
		List<JournalEntry> allTime = input.allTime() == null ? null : input.allTime().stream().filter(entry -> entry.sessionId() != session.id()).toList();
		return table(input.sessions().stream().filter(other -> other.id() != session.id()).toList(), allTime, Set.of());
	}

	private Table table(List<SessionSummary> sessions, List<JournalEntry> allTime, Set<Long> without) {
		Set<Long> all = new HashSet<>(input.without());
		all.addAll(without);
		try {
			return GuideRun.table(input.with(sessions, allTime, all), keyLoot, openMetal, rules);
		} catch (IllegalStateException e) {
			return null;
		}
	}

	ShaftModel.Guide guide(YourNumbers numbers) {
		return GuideRun.guide(numbers, keyLoot, openMetal, rules);
	}
}
