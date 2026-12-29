package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.ShaftModel.Guide;
import dev.skysurveyor.calc.ShaftModel.Row;
import dev.skysurveyor.calc.ShaftModel.Shaft;
import dev.skysurveyor.calc.ShaftModel.Step;
import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShaftGainTest {
	private static final GameData DATA = GameData.defaults();
	private static final double CAMPFIRE_COST = 1_000_000;
	private static final YourNumbers PLAIN = player("PERI");
	private static final YourNumbers NO_SPAWN_GEM = player(null);
	private static final YourNumbers RICH_SPAWNS = set(PLAIN, NumberId.COINS_PER_SPAWN, 20_000_000);
	private static final YourNumbers LAYOUTS = PLAIN.withLayouts(Map.of("PERI_1", layout(0.6, 0.5, 0), "PERI_2", layout(0.7, 0.5, 1500),
			"CITR_1", layout(0.65, 0.75, 800), "CITR_2", layout(0.65, 0.25, 550)));
	private static final List<YourNumbers> ALL = List.of(PLAIN, NO_SPAWN_GEM, RICH_SPAWNS, LAYOUTS);

	private static YourNumbers player(String spawnGem) {
		return set(ShaftModelTest.numbers(ShaftModelTest.player(), spawnGem), NumberId.BACK_MINED, 80);
	}

	private static YourNumbers set(YourNumbers numbers, NumberId id, double value) {
		return numbers.withNum(id, num(value));
	}

	private static Num num(double value) {
		return new Num(value, Source.SET, null, 0, null);
	}

	private static LayoutNum layout(double efficiency, double weight, double route) {
		return new LayoutNum(num(efficiency), num(route), weight, 0, 0, null);
	}

	private static Guide run(YourNumbers numbers) {
		return ShaftModel.run(numbers, ShaftModelTest.PRICES, CAMPFIRE_COST, DATA);
	}

	private static List<Row> single(Guide guide) {
		List<Row> rows = new ArrayList<>(guide.layouts().values());
		for (Row row : guide.rows()) {
			if (guide.layouts().keySet().stream().noneMatch(id -> id.startsWith(row.gem().code() + "_"))) rows.add(row);
		}
		return rows;
	}

	private static double skipAll(YourNumbers n) {
		return coinsPerSpawn(n) / cycle(n);
	}

	private static double coinsPerSpawn(YourNumbers n) {
		double lapis = ShaftModel.expectedLapis(ShaftModel.lapisChance(n, DATA));
		return n.get(NumberId.COINS_PER_SPAWN) + n.get(NumberId.LAPIS_LOOT) * lapis * (1 - ShaftModel.vanguardChance(n, DATA));
	}

	private static double cycle(YourNumbers n) {
		return n.get(NumberId.SPAWN) + n.get(NumberId.NOT_MINING);
	}

	private static double close(double value) {
		return Math.max(1, Math.abs(value)) * 1e-9;
	}

	@Test
	void fineIsPaceTimesTimeTimesGems() {
		Guide guide = run(PLAIN);
		double mining = PLAIN.get(NumberId.FREEZE) - PLAIN.get(NumberId.SETUP);
		for (Row row : guide.rows()) {
			double blocks = PLAIN.get(NumberId.EFFICIENCY) * (1 + PLAIN.get(NumberId.SPREAD))
					* ShaftModel.perfect(PLAIN, row.ticks(), row.boostTicks()) * mining;
			for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
				double flawed = PLAIN.get(NumberId.FLAWED) + PLAIN.get(NumberId.PRISTINE_PER_CORPSE) / 100 * k;
				double fine = blocks * PLAIN.get(NumberId.GEMS_PER_BLOCK) * (1 + 79 * flawed) / 6400;
				assertEquals(fine, row.lapis().get(k).fine(), close(fine), row.gem().code() + " " + k);
			}
		}
	}

	@Test
	void gainIsCoinsMinusTheTimeAtTheLeavingRate() {
		for (YourNumbers numbers : ALL) {
			Guide guide = run(numbers);
			List<Row> rows = new ArrayList<>(guide.rows());
			rows.addAll(guide.layouts().values());
			for (Row row : rows) {
				for (Shaft shaft : row.lapis()) {
					double away = shaft.seconds() + numbers.get(NumberId.BACK_MINED) - numbers.get(NumberId.NOT_MINING);
					assertEquals(away, shaft.away(), close(away));
					assertEquals(shaft.fine() * row.perFine(), shaft.gems(), close(shaft.gems()));
					assertEquals(numbers.get(NumberId.OTHER) / 60 * shaft.seconds(), shaft.other(), close(shaft.other()));
					assertEquals(shaft.gems() + shaft.other() - away * guide.leaving(), shaft.gain(), close(shaft.coins()));
				}
			}
		}
	}

	@Test
	void campfireIsItsExtraSecondsMinusItsCost() {
		for (YourNumbers numbers : ALL) {
			Guide guide = run(numbers);
			double untilFreeze = numbers.get(NumberId.FREEZE) - numbers.get(NumberId.SETUP);
			for (Row row : single(guide)) {
				for (Shaft shaft : row.lapis()) {
					double mining = Math.min(untilFreeze, shaft.route());
					double extraSecond = shaft.gems() / mining + numbers.get(NumberId.OTHER) / 60 - guide.leaving();
					double seconds = Math.clamp(shaft.route() - untilFreeze, 0, numbers.get(NumberId.CAMPFIRE));
					assertEquals(extraSecond, shaft.extraSecond(), close(extraSecond));
					assertEquals(seconds * extraSecond - CAMPFIRE_COST, shaft.campfire(), close(shaft.coins()));
				}
			}
		}
	}

	@Test
	void leavingIsTheBestStepOfTheWalk() {
		for (YourNumbers numbers : ALL) {
			Guide guide = run(numbers);
			double coins = coinsPerSpawn(numbers);
			double time = cycle(numbers);
			double best = coins / time;
			double before = Double.POSITIVE_INFINITY;
			for (Step step : guide.walk()) {
				assertTrue(step.rate() <= before, "best rate first");
				before = step.rate();
				coins += step.rate() * step.chance() * step.seconds();
				time += step.chance() * step.seconds();
				assertEquals(coins / time, step.loop(), close(step.loop()));
				best = Math.max(best, coins / time);
			}
			assertEquals(best, guide.leaving(), close(best));
			assertEquals(skipAll(numbers), guide.skipAll(), close(guide.skipAll()));
		}
	}

	@Test
	void leavingIsWhereMiningWhatBeatsItStopsMoving() {
		for (YourNumbers numbers : ALL) {
			Guide guide = run(numbers);
			double rate = skipAll(numbers);
			double last;
			do {
				last = rate;
				double coins = coinsPerSpawn(numbers);
				double time = cycle(numbers);
				for (Step step : guide.walk()) {
					if (step.rate() <= last) continue;
					coins += step.rate() * step.chance() * step.seconds();
					time += step.chance() * step.seconds();
				}
				rate = coins / time;
			} while (rate - last > close(rate));
			assertEquals(rate, guide.leaving(), close(rate));
		}
	}

	@Test
	void nothingIsWorthMiningWhenSpawningPaysMore() {
		Guide guide = run(RICH_SPAWNS);
		assertEquals(skipAll(RICH_SPAWNS), guide.leaving(), close(guide.leaving()));
		assertEquals(0, guide.minedShare());
		for (Row row : guide.rows()) assertTrue(row.lapis().getLast().gain() < 0, row.gem().code());
	}

	@Test
	void mineFromIsTheFirstLapisCountOverTheBand() {
		boolean some = false;
		for (YourNumbers numbers : ALL) {
			for (double band : new double[] {0.05, 250_000}) {
				Guide guide = run(set(numbers, NumberId.CLOSE_CALL, band));
				List<Row> rows = new ArrayList<>(guide.rows());
				rows.addAll(guide.layouts().values());
				for (Row row : rows) {
					Integer first = null;
					for (int k = ShaftModel.MAX_LAPIS; k >= 0; k--) {
						Shaft shaft = row.lapis().get(k);
						if (shaft.gain() >= (band < 1 ? band * shaft.coins() : band)) first = k;
					}
					assertEquals(first, row.mineFrom(), row.gem().code());
					if (first != null && first > 0) some = true;
				}
			}
		}
		assertTrue(some, "a row that needs Lapis");
	}
}
