package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PaceFormulaTest {
	private static final GameData DATA = GameData.defaults();
	private static final GameData TWO_CORPSES = GameData.parse(List.of("corpses_base = 2", "third_corpse = 0"));

	private static YourNumbers numbers(Map<NumberId, Double> values, String spawnGem) {
		Map<NumberId, Num> nums = new EnumMap<>(NumberId.class);
		values.forEach((id, value) -> nums.put(id, new Num(value, Source.SET, null, 0, null)));
		return new YourNumbers(nums, spawnGem, YourNumbers.PerState.NONE);
	}

	private static double[] lapisChance(double share, double extra, GameData data) {
		return ShaftModel.lapisChance(numbers(Map.of(NumberId.LAPIS_SHARE, share, NumberId.EXTRA_CORPSE, extra), null), data);
	}

	private static double boostTicks(double strongest, int strength, double ticks) {
		return ShaftModel.boostTicks(numbers(Map.of(NumberId.BOOST_TICKS, strongest), null), strength, ticks, DATA);
	}

	@Test
	void blocksASecondAddUpInAndOutOfBoost() {
		YourNumbers quarter = numbers(Map.of(NumberId.BOOST, 0.25), null);
		assertEquals(0.25 * 20 / 4 + 0.75 * 20 / 10, ShaftModel.perfect(quarter, 10, 4), 1e-12);
	}

	@Test
	void withoutBoostOnlyTheNormalTicksCount() {
		assertEquals(20 / 8.0, ShaftModel.perfect(numbers(Map.of(NumberId.BOOST, 0.0), null), 8, 4), 1e-12);
		assertEquals(20 / 4.0, ShaftModel.perfect(numbers(Map.of(NumberId.BOOST, 1.0), null), 8, 4), 1e-12);
	}

	@Test
	void boostTicksScaleWithStrength() {
		assertEquals(8, boostTicks(8, 4000, 20));
		assertEquals(7, boostTicks(8, 3500, 20));
		assertEquals(6, boostTicks(8, 3000, 20));
		assertEquals(5, boostTicks(8, 2500, 20));
	}

	@Test
	void onlyTimeRoundedUpIsPaidBack() {
		GameData whole = GameData.of(false);
		GameData fractional = GameData.of(true);
		assertEquals(11, whole.ticks(4000, 120_000 / 10.6));
		assertEquals(10.6, fractional.ticks(4000, 120_000 / 10.6), 1e-9);
		for (GameData data : java.util.List.of(whole, fractional)) {
			assertEquals(10, data.ticks(4000, 120_000 / 10.4));
			assertEquals(4, data.ticks(4000, 120_000 / 3.6));
		}
	}

	@Test
	void boostTicksStopAtTheFloor() {
		assertEquals(DATA.value("min_ticks"), boostTicks(DATA.value("min_ticks"), 2500, 20));
	}

	@Test
	void boostNeverTakesLongerThanNoBoost() {
		assertEquals(5, boostTicks(8, 4000, 5));
	}

	@Test
	void twoCorpsesAreTwoCoinFlips() {
		assertArrayEquals(new double[] {0.5 * 0.5, 2 * 0.5 * 0.5, 0.5 * 0.5, 0, 0}, lapisChance(0.5, 0, TWO_CORPSES), 1e-12);
		assertArrayEquals(new double[] {0.75 * 0.75, 2 * 0.25 * 0.75, 0.25 * 0.25, 0, 0}, lapisChance(0.25, 0, TWO_CORPSES), 1e-12);
	}

	@Test
	void onlyLapisLeavesTheCorpseCounts() {
		double third = DATA.value("third_corpse");
		double extra = 0.355;
		assertArrayEquals(new double[] {0, 0, (1 - third) * (1 - extra), third * (1 - extra) + (1 - third) * extra, third * extra},
				lapisChance(1, extra, DATA), 1e-12);
	}

	@Test
	void expectedLapisIsCorpsesTimesTheShare() {
		assertEquals(1 * 0.5 + 2 * 0.25, ShaftModel.expectedLapis(new double[] {0.25, 0.5, 0.25, 0, 0}), 1e-12);
		double corpses = DATA.value("corpses_base") + DATA.value("third_corpse") + 0.3;
		assertEquals(corpses * 0.4, ShaftModel.expectedLapis(lapisChance(0.4, 0.3, DATA)), 1e-12);
	}

	@Test
	void otherTypesShareWhatTheSpawnGemLeaves() {
		YourNumbers peridot = numbers(Map.of(NumberId.SPAWN_GEM, 0.36), "PERI");
		double types = DATA.value("shaft_types");
		assertEquals(0.36, ShaftModel.typeChance(peridot, "PERI", DATA), 1e-12);
		assertEquals((1 - 0.36) / (types - 1), ShaftModel.typeChance(peridot, "JADE", DATA), 1e-12);
		assertEquals((1 - 0.36) / (types - 1), ShaftModel.vanguardChance(peridot, DATA), 1e-12);
	}

	@Test
	void withoutASpawnGemEveryTypeIsEven() {
		YourNumbers none = numbers(Map.of(NumberId.SPAWN_GEM, 0.36), null);
		double types = DATA.value("shaft_types");
		assertEquals(1 / types, ShaftModel.typeChance(none, "PERI", DATA), 1e-12);
		assertEquals(1 / types, ShaftModel.vanguardChance(none, DATA), 1e-12);
	}
}
