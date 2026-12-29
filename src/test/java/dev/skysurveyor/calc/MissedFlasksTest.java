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

	private static List<JournalEntry> fourPlainThenFourWithAFlask() {
		List<JournalEntry> out = new ArrayList<>();
		for (double size : new double[]{30.5, 32.4, 32.5, 32.4}) out.add(none(-DAY + out.size() * 15 * MINUTE, size));
		double[] seen = {43.9, 49.2, 50.1, 50.0};
		for (int i = 0; i < seen.length; i++) out.add(flask(i * 14 * MINUTE, seen[i]));
		return out;
	}

	@Test
	void flaskSizedShaftsAndTheSkipsNextToThemCountNowhere() {
		List<JournalEntry> entries = fourPlainThenFourWithAFlask();
		JournalEntry missed = cole(99 * MINUTE, 49.7);
		JournalEntry weakest = cole(116 * MINUTE, 45.5);
		JournalEntry near = skip(150 * MINUTE);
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
		List<JournalEntry> entries = fourPlainThenFourWithAFlask();
		entries.add(cole(99 * MINUTE, 41.1));
		entries.add(cole(116 * MINUTE, 39.9));
		entries.add(skip(130 * MINUTE));
		assertEquals(Set.of(), MissedFlasks.find(entries, DATA).shafts());
		List<JournalEntry> player = new ArrayList<>();
		for (double size : new double[]{54.5, 52.6, 52.2, 52.0, 55.1, 53.4, 54.9, 52.9}) player.add(flask(player.size() * 15 * MINUTE, size));
		for (double size : new double[]{46.2, 45.8, 43.2}) player.add(cole(6 * DAY + player.size() * 15 * MINUTE, size));
		assertEquals(Set.of(), MissedFlasks.find(player, DATA).shafts());
	}

	@Test
	void shaftsWithoutFiestaAreEnoughToTell() {
		List<JournalEntry> entries = new ArrayList<>(fourPlainThenFourWithAFlask().subList(0, 4));
		JournalEntry missed = cole(0, 49.7);
		entries.add(missed);
		entries.add(cole(15 * MINUTE, 41.1));
		assertEquals(Set.of(missed.enteredAt()), MissedFlasks.find(entries, DATA).shafts());
	}

	@Test
	void nothingToCompareWithSaysNothing() {
		List<JournalEntry> few = List.of(none(0, 32), none(15 * MINUTE, 32), cole(60 * MINUTE, 49.7));
		assertEquals(Set.of(), MissedFlasks.find(few, DATA).shafts());
		List<JournalEntry> old = new ArrayList<>(fourPlainThenFourWithAFlask());
		old.add(cole(4 * DAY, 49.7));
		assertEquals(Set.of(), MissedFlasks.find(old, DATA).shafts());
		List<JournalEntry> little = new ArrayList<>(fourPlainThenFourWithAFlask());
		little.add(shaft(99 * MINUTE, 2 * MINUTE, true, 0, 40, 55));
		assertEquals(Set.of(), MissedFlasks.find(little, DATA).shafts());
		assertNull(MissedFlasks.NONE.stateOf(shaft(0, MINED, null, 0, 450, 49.7)));
	}
}
