package dev.skysurveyor.money;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.CorpseLoot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MeterReminderTest {
	private static final Map<String, Double> XP = Map.of("Lapis", 500.0, "Umber", 2_500.0, "Tungsten", 2_500.0, "Vanguard", 25_000.0);
	private static final List<Corpse> VANGUARD = List.of(new Corpse("Lapis", false), new Corpse("Vanguard", false));
	private static final double BEST = 0.51;

	private final MeterReminder reminder = new MeterReminder();

	private static RngMeter locket(double stored, boolean selected) {
		return new RngMeter("Shattered Locket", 2_500_000, XP, 10, stored, selected);
	}

	private MeterAdvice next(RngMeter meter, Double best) {
		return reminder.next(meter, best, false);
	}

	private RngMeter loot(String type, RngMeter before, Double best) {
		RngMeter after = before.looted(new CorpseLoot(type, false, List.of(), 0));
		reminder.looted(type, before, after, best);
		return after;
	}

	@Test
	void onceAVanguardShaft() {
		reminder.entered(List.of());
		assertNull(next(locket(2_500_000, false), null));
		reminder.corpses(VANGUARD);
		assertEquals(MeterAdvice.PICK, next(locket(2_500_000, false), null));
		reminder.corpses(VANGUARD);
		assertNull(next(locket(2_500_000, false), null));
		reminder.left();
		reminder.entered(VANGUARD);
		assertEquals(MeterAdvice.PICK, next(locket(2_500_000, false), null));
	}

	@Test
	void corpsesBeforeTheShaftIsKnown() {
		reminder.entered(VANGUARD);
		assertEquals(MeterAdvice.PICK, next(locket(2_500_000, false), null));
		reminder.left();
		reminder.corpses(VANGUARD);
		reminder.entered(VANGUARD);
		assertEquals(MeterAdvice.PICK, next(locket(2_500_000, false), null));
	}

	@Test
	void waitsForTheBestPoint() {
		reminder.entered(VANGUARD);
		assertNull(reminder.next(locket(1_750_000, true), null, true));
		assertEquals(MeterAdvice.TAKE_OFF, next(locket(1_750_000, true), BEST));
		reminder.entered(VANGUARD);
		assertEquals(MeterAdvice.PICK, reminder.next(locket(2_500_000, false), null, true));
	}

	@Test
	void theMeterFillsNextToAVanguard() {
		reminder.entered(VANGUARD);
		assertNull(next(locket(2_499_900, false), null));
		assertEquals(MeterAdvice.PICK, next(loot("Lapis", locket(2_499_900, false), null), null));
		assertNull(next(loot("Lapis", locket(2_500_450, false), null), null), "told already");
	}

	@Test
	void quietOnceTheVanguardIsLooted() {
		reminder.entered(VANGUARD);
		assertNull(next(loot("Vanguard", locket(2_500_000, false), null), null));
	}

	@Test
	void bestTimingWithoutAVanguard() {
		reminder.entered(List.of(new Corpse("Lapis", false)));
		assertEquals(MeterAdvice.TAKE_OFF, next(loot("Lapis", locket(1_274_800, true), BEST), BEST));
		assertNull(next(loot("Lapis", locket(2_499_900, false), null), null));
	}
}
