package dev.skysurveyor.calc;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.calc.YourNumbers.Mixed;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.PerState;
import dev.skysurveyor.calc.YourNumbers.Rejected;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.calc.YourNumbers.StateNum;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumberFromTest {
	private static String from(NumberId id, Num num) {
		return from(id, num, PerState.NONE);
	}

	private static String from(NumberId id, Num num, PerState fiesta) {
		return GuideText.numberFrom(id, new YourNumbers(Map.of(id, num), null, fiesta));
	}

	private static Num tracked(int basis, String unit, boolean older) {
		return new Num(1, Source.TRACKED, 1.0, basis, unit, null, null, older);
	}

	@Test
	void trackedSaysHowMany() {
		assertEquals("Tracked, 62 spawns", from(NumberId.SPAWN, tracked(62, "spawns", false)));
		assertEquals("Tracked, 1 shaft", from(NumberId.BOOST, tracked(1, "shafts", false)));
		assertEquals("Tracked, 3 older shafts", from(NumberId.BOOST, tracked(3, "shafts", true)));
		assertEquals("Tracked", from(NumberId.BOOST, tracked(0, null, false)));
	}

	@Test
	void aYoungNumberSaysHowFarItIs() {
		assertEquals("Tracked, 1 of 10 spawns", from(NumberId.NOT_MINING, tracked(1, "spawns", false).withDetail(new Mixed(30, 9, 10))));
		assertEquals("Tracked, 1 older shaft", from(NumberId.BACK_MINED, tracked(1, "shafts", true).withDetail(new Mixed(40, 9, 10))));
	}

	@Test
	void theRestIsItsSource() {
		assertEquals("Set by you", from(NumberId.SETUP, new Num(30, Source.SET, 20.0, 5, "shafts")));
		assertEquals("Calculated", from(NumberId.KEY_LOOT, new Num(1, Source.CALCULATED, 2.0, 8, "corpses")));
		assertEquals("Starting value", from(NumberId.PRISTINE_PER_CORPSE, new Num(1, Source.START, null, 0, null)));
	}

	@Test
	void aNumberLeftOutSaysSo() {
		Rejected high = new Rejected(0.81, 2, "shafts");
		assertEquals("Starting value, §ctracked 81% left out", from(NumberId.FLAWED, new Num(0.15, Source.START, null, 0, null, null, high)));
		assertEquals("Set by you", from(NumberId.FLAWED, new Num(0.2, Source.SET, null, 0, null, null, high)));
	}

	@Test
	void shaftsFromBeforeTheFiestaWasSavedAreOlder() {
		Num num = tracked(5, "shafts", false);
		Map<NumberId, Map<State, StateNum>> pool = Map.of(NumberId.OTHER, Map.of(State.COLE, new StateNum(num, List.of(), true)));
		assertEquals("Tracked, 5 older shafts", from(NumberId.OTHER, num, new PerState(State.COLE, pool)));
		assertEquals("Tracked, 5 shafts", from(NumberId.OTHER, num, new PerState(null, pool)));
	}
}
