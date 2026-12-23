package dev.skysurveyor.calc;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;

public final class LearnerInputBuilder {
	private final List<SessionSummary> sessions;
	private Function<JournalEntry, ShaftValue> values = e -> null;
	private Function<MiningEntry, Double> outside = e -> null;
	private Map<String, Double> typed = Map.of();
	private long patchStart;
	private State state;
	private Double glossy;
	private List<JournalEntry> allTime;
	private int minedShafts;
	private String spawnGem;
	private AverageSpawn averageSpawn = AverageSpawn.AVERAGE;
	private boolean fractionalTicks;

	private LearnerInputBuilder(List<SessionSummary> sessions) {
		this.sessions = sessions;
	}

	public static LearnerInputBuilder input(List<SessionSummary> sessions) {
		return new LearnerInputBuilder(sessions);
	}

	public static LearnerInputBuilder input(SessionSummary session) {
		return input(List.of(session));
	}

	public Learner.Input build() {
		return new Learner.Input(sessions, values, outside, typed, patchStart, TextPatterns.defaults(), state, glossy, allTime, minedShafts, spawnGem,
				averageSpawn, Set.of(), fractionalTicks);
	}

	public YourNumbers learn() {
		return Learner.learn(build(), GameData.of(fractionalTicks));
	}

	public LearnerInputBuilder values(Function<JournalEntry, ShaftValue> value) {
		values = value;
		return this;
	}

	public LearnerInputBuilder outside(Function<MiningEntry, Double> value) {
		outside = value;
		return this;
	}

	public LearnerInputBuilder outside(double each) {
		return outside(e -> each);
	}

	public LearnerInputBuilder typed(Map<String, Double> value) {
		typed = value;
		return this;
	}

	public LearnerInputBuilder patchStart(long value) {
		patchStart = value;
		return this;
	}

	public LearnerInputBuilder state(State value) {
		state = value;
		return this;
	}

	public LearnerInputBuilder glossy(Double value) {
		glossy = value;
		return this;
	}

	public LearnerInputBuilder allTime(List<JournalEntry> value) {
		allTime = value;
		return this;
	}

	public LearnerInputBuilder minedShafts(int value) {
		minedShafts = value;
		return this;
	}

	public LearnerInputBuilder spawnGem(String value) {
		spawnGem = value;
		return this;
	}

	public LearnerInputBuilder fractionalTicks() {
		fractionalTicks = true;
		return this;
	}

	public LearnerInputBuilder averageSpawn(AverageSpawn value) {
		averageSpawn = value;
		return this;
	}
}
