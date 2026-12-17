package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.util.Stats;

// shafts saved w/o a flask that had one, the timer missed the drink (report JZWT, fixed 0.30.0-alpha.98)
// a pristine drop grows w/ mining fortune: 36, 46, 54 gems for nick w/o fiesta, w/ it, w/ a flask, 32, 40, 48 in JZWT
// calc only, the journal keeps what was saved
// shafts = enteredAt of each
public record MissedFlasks(Set<Long> shafts) {
	// all display choices
	static final int MIN_PROCS = 100;
	static final int MIN_KNOWN = 3;
	static final int NEAREST = 5;
	// older = maybe other gear. an upgrade of ~10% fortune w/ no known shaft since still fools it
	static final long KNOWN_MILLIS = 3 * 86_400_000L;
	// a flask is 60m
	static final long FLASK_MILLIS = 3_600_000;

	static final MissedFlasks NONE = new MissedFlasks(Set.of());

	private record Known(long at, double flaskSize) {
	}

	// every shaft, any order
	static MissedFlasks find(List<JournalEntry> entries, GameData data) {
		List<Known> known = new ArrayList<>();
		List<JournalEntry> cole = new ArrayList<>();
		for (JournalEntry entry : entries) {
			State state = Fiesta.of(entry.fiesta(), entry.flaskMillis(), entry.durationMillis());
			if (state == State.COLE) cole.add(entry);
			else if (state != null && entry.pristineProcs() >= MIN_PROCS) {
				known.add(new Known(entry.enteredAt(), FiestaScale.byFortune(size(entry), state, State.FLASK, data)));
			}
		}
		// halfway fiesta and flask
		double halfway = Math.sqrt(FiestaScale.byFortune(1, State.FLASK, State.COLE, data));
		List<JournalEntry> missed = new ArrayList<>();
		List<JournalEntry> unsure = new ArrayList<>();
		for (JournalEntry entry : cole) {
			Double flask = entry.pristineProcs() < MIN_PROCS ? null : flaskSize(known, entry.enteredAt());
			if (flask == null) unsure.add(entry);
			else if (size(entry) > flask * halfway) missed.add(entry);
		}
		Set<Long> out = new HashSet<>();
		for (JournalEntry entry : missed) out.add(entry.enteredAt());
		// skips say nothing themself, the same flask may have run
		for (JournalEntry entry : unsure) {
			if (missed.stream().anyMatch(m -> sameFlask(m, entry.enteredAt()))) out.add(entry.enteredAt());
		}
		return new MissedFlasks(Set.copyOf(out));
	}

	// one flask over all of m could still run at that time
	private static boolean sameFlask(JournalEntry m, long at) {
		return at >= m.endedAt() - FLASK_MILLIS && at <= m.enteredAt() + FLASK_MILLIS;
	}

	// null = not enough known shafts near it
	private static Double flaskSize(List<Known> known, long at) {
		List<Double> near = known.stream().filter(k -> Math.abs(k.at() - at) <= KNOWN_MILLIS)
				.sorted(Comparator.comparingLong(k -> Math.abs(k.at() - at))).limit(NEAREST).map(Known::flaskSize).toList();
		return near.size() < MIN_KNOWN ? null : Stats.median(near);
	}

	private static double size(JournalEntry entry) {
		return (double) entry.pristineItems().values().stream().mapToLong(Long::longValue).sum() / entry.pristineProcs();
	}

	// null = counts for no state, like a flask that ran out halfway
	State stateOf(JournalEntry entry) {
		return shafts.contains(entry.enteredAt()) ? null : Fiesta.of(entry.fiesta(), entry.flaskMillis(), entry.durationMillis());
	}
}
