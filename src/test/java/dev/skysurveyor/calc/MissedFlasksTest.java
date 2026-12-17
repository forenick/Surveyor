package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// procs + gems a proc from report JZWT (2026-12-15 + 16) and nicks journal (12-09 to 12-16)
class MissedFlasksTest {
	private static final GameData DATA = GameData.defaults();
	private static final long MINUTE = 60_000;
	private static final long DAY = 24 * 60 * MINUTE;
	private static final long MINED = 11 * MINUTE;

	private static JournalEntry shaft(long at, long millis, Boolean fiesta, long flask, int procs, double size) {
		return EntryBuilder.entry().enteredAt(at).durationMillis(millis).fiesta(fiesta, flask).pristineProcs(procs)
				.pristineItems(procs == 0 ? Map.of() : Map.of("Flawed Peridot Gemstone", Math.round(procs * size))).build();
	}

	private static JournalEntry none(long at, double size) {
		return shaft(at, MINED, false, 0, 450, size);
	}

	private static JournalEntry flask(long at, double size) {
		return shaft(at, MINED, true, MINED, 450, size);
	}

	private static JournalEntry cole(long at, double size) {
		return shaft(at, MINED, true, 0, 450, size);
	}

	private static JournalEntry skip(long at) {
		return shaft(at, 5_000, true, 0, 0, 0);
	}

	// 12:31 = 0
	private static List<JournalEntry> jzwt() {
		List<JournalEntry> out = new ArrayList<>();
		for (double size : new double[]{30.5, 32.4, 32.5, 32.4}) out.add(none(-DAY + out.size() * 15 * MINUTE, size));
		double[] seen = {43.9, 49.2, 50.1, 50.0};
		for (int i = 0; i < seen.length; i++) out.add(flask(i * 14 * MINUTE, seen[i]));
		return out;
	}

	@Test
	void flaskSizedShaftsAndTheSkipsNextToThemCountNowhere() {
		List<JournalEntry> entries = jzwt();
		JournalEntry missed = cole(99 * MINUTE, 49.7);
		JournalEntry weakest = cole(116 * MINUTE, 45.5);
		JournalEntry near = skip(150 * MINUTE);
		// 11 min shaft at 99, one flask cant cover both
		JournalEntry before = skip(45 * MINUTE);
		JournalEntry far = skip(190 * MINUTE);
		entries.addAll(List.of(missed, weakest, near, before, far));
		MissedFlasks flasks = MissedFlasks.find(entries, DATA);
		assertEquals(Set.of(missed.enteredAt(), weakest.enteredAt(), near.enteredAt()), flasks.shafts());
		assertNull(flasks.stateOf(missed));
		assertEquals(State.COLE, flasks.stateOf(far));
		assertEquals(State.FLASK, flasks.stateOf(entries.get(5)));
		assertEquals(State.NONE, flasks.stateOf(entries.get(0)));
	}

	@Test
	void realShaftsWithoutAFlaskStay() {
		List<JournalEntry> entries = jzwt();
		// the 2 where it ran out halfway
		entries.add(cole(99 * MINUTE, 41.1));
		entries.add(cole(116 * MINUTE, 39.9));
		entries.add(skip(130 * MINUTE));
		assertEquals(Set.of(), MissedFlasks.find(entries, DATA).shafts());
		List<JournalEntry> nick = new ArrayList<>();
		for (double size : new double[]{54.5, 52.6, 52.2, 52.0, 55.1, 53.4, 54.9, 52.9}) nick.add(flask(nick.size() * 15 * MINUTE, size));
		for (double size : new double[]{46.2, 45.8, 43.2}) nick.add(cole(6 * DAY + nick.size() * 15 * MINUTE, size));
		assertEquals(Set.of(), MissedFlasks.find(nick, DATA).shafts());
	}

	// report JZWT w/o the flasks it did see
	@Test
	void shaftsWithoutFiestaAreEnoughToTell() {
		List<JournalEntry> entries = new ArrayList<>(jzwt().subList(0, 4));
		JournalEntry missed = cole(0, 49.7);
		entries.add(missed);
		entries.add(cole(15 * MINUTE, 41.1));
		assertEquals(Set.of(missed.enteredAt()), MissedFlasks.find(entries, DATA).shafts());
	}

	@Test
	void nothingToCompareWithSaysNothing() {
		List<JournalEntry> few = List.of(none(0, 32), none(15 * MINUTE, 32), cole(60 * MINUTE, 49.7));
		assertEquals(Set.of(), MissedFlasks.find(few, DATA).shafts());
		// old gear
		List<JournalEntry> old = new ArrayList<>(jzwt());
		old.add(cole(4 * DAY, 49.7));
		assertEquals(Set.of(), MissedFlasks.find(old, DATA).shafts());
		// few procs = noise
		List<JournalEntry> little = new ArrayList<>(jzwt());
		little.add(shaft(99 * MINUTE, 2 * MINUTE, true, 0, 40, 55));
		assertEquals(Set.of(), MissedFlasks.find(little, DATA).shafts());
		// fiesta not saved
		assertNull(MissedFlasks.NONE.stateOf(shaft(0, MINED, null, 0, 450, 49.7)));
	}
}
