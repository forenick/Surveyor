package dev.skysurveyor.money;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MeterAdviceTest {
	private static final Map<String, Double> XP = Map.of("Lapis", 500.0, "Umber", 2_500.0, "Tungsten", 2_500.0, "Vanguard", 25_000.0);
	private static final double BEST = 0.51;

	private static RngMeter locket(double stored, Boolean selected) {
		return new RngMeter("Shattered Locket", 2_500_000, XP, 10, stored, selected);
	}

	private static MeterAdvice afterLapis(RngMeter before, Double best) {
		return MeterAdvice.afterLoot(before, before.looted(new CorpseLoot("Lapis", false, List.of(new ItemCount("Goblin Egg", 1)), 0)), best);
	}

	@Test
	void fullMeterWithNothingPicked() {
		assertEquals(MeterAdvice.PICK, MeterAdvice.of(locket(2_500_000, false), null));
		assertNull(MeterAdvice.of(locket(2_500_000, true), null));
		assertNull(MeterAdvice.of(locket(2_499_999, false), null));
	}

	@Test
	void bestTiming() {
		assertNull(MeterAdvice.of(locket(1_274_999, true), BEST));
		assertEquals(MeterAdvice.TAKE_OFF, MeterAdvice.of(locket(1_275_000, true), BEST));
		assertNull(MeterAdvice.of(locket(1_275_000, false), BEST));
		assertEquals(MeterAdvice.PICK, MeterAdvice.of(locket(1_274_999, false), BEST));
		assertNull(MeterAdvice.of(locket(2_600_000, true), BEST));
		assertNull(MeterAdvice.of(locket(1_600_000, true), null), "only when the meter is full");
	}

	@Test
	void lootOnlyTellsWhenItChanges() {
		assertEquals(MeterAdvice.TAKE_OFF, afterLapis(locket(1_274_800, true), BEST));
		assertNull(afterLapis(locket(1_300_000, true), BEST));
		assertEquals(MeterAdvice.PICK, afterLapis(locket(2_499_900, false), BEST));
		assertNull(afterLapis(locket(2_499_900, false), null));
	}

	@Test
	void quietWithoutTheMenuOrForOtherDrops() {
		assertNull(MeterAdvice.of(new RngMeter("Shattered Locket", 2_500_000, XP, 10), BEST));
		assertNull(MeterAdvice.of(locket(2_500_000, null), BEST));
		assertNull(MeterAdvice.of(new RngMeter("Skeleton Key", 1_250_000, XP, 10, 1_250_000.0, false), BEST));
	}
}
