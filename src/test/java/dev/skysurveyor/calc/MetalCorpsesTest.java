package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.ShaftModel.Guide;
import dev.skysurveyor.calc.ShaftModel.Row;
import dev.skysurveyor.calc.ShaftModel.Shaft;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetalCorpsesTest {
	private static final GameData DATA = GameData.defaults();
	private static final YourNumbers PLAYER = ShaftModelTest.numbers(ShaftModelTest.player(), "PERI");
	private static final double LOOT = PLAYER.get(NumberId.KEY_LOOT);
	private static final Map<String, Double> DEAR = Map.of("Tungsten", LOOT + 200_000, "Umber", LOOT + 700_000);
	private static final Map<String, Double> CHEAP = Map.of("Tungsten", LOOT - 900_000, "Umber", LOOT - 100_000);
	private static final Map<String, Double> MIXED = Map.of("Tungsten", LOOT - 500_000, "Umber", LOOT + 300_000);
	private static final List<List<String>> MIXES = mixes();
	private static final ShaftId PERIDOT = new ShaftId("PERI_1", "PERI", "1");

	private static Guide run(Map<String, Double> keys, boolean metal) {
		return ShaftModel.run(PLAYER, ShaftModelTest.PRICES, 1_000_000.0, keys, metal, DATA);
	}

	private static List<Corpse> corpses(int lapis, String... metal) {
		List<Corpse> out = new ArrayList<>(Collections.nCopies(lapis, new Corpse("Lapis", false)));
		Arrays.stream(metal).forEach(type -> out.add(new Corpse(type, false)));
		return out;
	}

	// every order of Umber and Tungsten by itself, each as likely
	private static List<List<String>> mixes() {
		List<List<String>> out = new ArrayList<>(List.of(List.of()));
		for (int i = 0; i < out.size(); i++) {
			if (out.get(i).size() == 4) break;
			for (String type : List.of("Umber", "Tungsten")) {
				List<String> longer = new ArrayList<>(out.get(i));
				longer.add(type);
				out.add(longer);
			}
		}
		return out;
	}

	private static double share(double[] chance, List<String> types) {
		return chance[types.size()] / (1 << types.size());
	}

	private static double gain(Guide guide, List<Corpse> corpses) {
		return Verdict.of(guide, PLAYER, PERIDOT, corpses).gain();
	}

	@Test
	void eachMetalCorpseAddsItsPristineAndKey() {
		for (Map<String, Double> keys : List.of(DEAR, CHEAP, MIXED)) {
			Guide guide = run(keys, true);
			double pristine = guide.row("PERI").lapis().getFirst().pristine();
			double two = gain(guide, corpses(2));
			assertEquals(two + pristine + LOOT - keys.get("Umber"), gain(guide, corpses(2, "Umber")), 1e-3);
			assertEquals(two + 2 * pristine + 2 * LOOT - keys.get("Umber") - keys.get("Tungsten"), gain(guide, corpses(2, "Umber", "Tungsten")), 1e-3);
			assertEquals(two, gain(guide, corpses(2, "Vanguard")), 1e-3);
			assertEquals(guide.keyGain(guide.row("PERI"), 2, "Umber"), gain(guide, corpses(2, "Umber")) - two, 1e-3);
		}
	}

	@Test
	void aSkippedShaftKeepsItsMetalClosed() {
		assertEquals(run(CHEAP, false).skipAll(), run(CHEAP, true).skipAll());
	}

	@Test
	void aLootedCorpseKeepsTheVerdict() {
		Guide guide = run(DEAR, true);
		assertEquals(gain(guide, List.of(new Corpse("Lapis", false), new Corpse("Umber", false))),
				gain(guide, List.of(new Corpse("Lapis", true), new Corpse("Umber", true))));
	}

	@Test
	void aCellIsTheAverageOfItsShafts() {
		double[][] chance = ShaftModel.corpseChance(PLAYER, DATA);
		for (Map<String, Double> keys : List.of(DEAR, CHEAP, MIXED)) {
			Guide guide = run(keys, true);
			for (Row row : guide.rows()) {
				for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
					double sum = 0;
					double all = 0;
					for (List<String> types : MIXES) {
						double share = share(chance[k], types);
						sum += share * row.with(k, types.size(), guide.metal().of(types)).gain();
						all += share;
					}
					assertEquals(sum / all, row.lapis().get(k).gain(), 1e-3, row.gem().name() + " " + k);
				}
			}
		}
	}

	// at the best loop, what spawning alone makes too little is exactly what the shafts worth mining add
	@Test
	void theBestLoopBalances() {
		double[][] chance = ShaftModel.corpseChance(PLAYER, DATA);
		double cycle = PLAYER.get(NumberId.SPAWN) + PLAYER.get(NumberId.NOT_MINING);
		for (Map<String, Double> keys : List.of(DEAR, CHEAP, MIXED)) {
			Guide guide = run(keys, true);
			double adds = 0;
			for (Row row : guide.rows()) {
				for (int k = 0; k < chance.length; k++) {
					for (List<String> types : MIXES) {
						adds += row.chance() * share(chance[k], types) * Math.max(0, row.with(k, types.size(), guide.metal().of(types)).gain());
					}
				}
			}
			assertEquals((guide.leaving() - guide.skipAll()) * cycle, adds, 1);
			assertTrue(adds > 0);
		}
	}

	@Test
	void mineFromIsGreenFromThereOn() {
		boolean dips = false;
		for (Map<String, Double> keys : List.of(DEAR, CHEAP, MIXED, Map.of("Tungsten", 0.0, "Umber", 0.0), Map.of("Tungsten", 9e6, "Umber", 9e6))) {
			Guide guide = run(keys, true);
			for (Row row : guide.rows()) {
				int from = row.mineFrom() == null ? ShaftModel.MAX_LAPIS + 1 : row.mineFrom();
				for (int k = from; k <= ShaftModel.MAX_LAPIS; k++) assertTrue(green(guide, row, k), row.gem().name() + " " + k);
				if (from > 0) assertFalse(green(guide, row, from - 1), row.gem().name());
				for (int k = 0; k < from; k++) dips |= green(guide, row, k);
			}
		}
		assertTrue(dips, "no row has a green cell before a yellow one");
	}

	@Test
	void aRowWithAGreenCellIsNeverSkip() {
		int calls = 0;
		for (double extra = 0; extra < 2e6; extra += 50_000) {
			Guide guide = run(Map.of("Tungsten", LOOT - extra, "Umber", LOOT - extra), true);
			for (Row row : guide.rows()) {
				if (row.mineFrom() != null) continue;
				boolean mixed = false;
				for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) mixed |= green(guide, row, k);
				boolean yellow = row.lapis().stream().allMatch(shaft -> shaft.gain() >= 0);
				assertEquals(mixed || yellow ? "§eYour call" : "§cSkip", GuideText.mineFrom(guide, row), row.gem().name() + " " + extra);
				if (mixed) calls++;
			}
		}
		assertTrue(calls > 0);
	}

	@Test
	void lapisOnlyStillSaysSkipOnAYellowRow() {
		YourNumbers wide = PLAYER.withNum(NumberId.CLOSE_CALL, new YourNumbers.Num(4_000_000, YourNumbers.Source.SET, null, 0, null));
		Guide guide = ShaftModel.run(wide, ShaftModelTest.PRICES, 1_000_000.0, DEAR, false, DATA);
		assertTrue(guide.row("JASP").lapis().stream().anyMatch(shaft -> shaft.gain() > 0));
		assertEquals("§cSkip", GuideText.mineFrom(guide, guide.row("JASP")));
	}

	private static boolean green(Guide guide, Row row, int k) {
		Shaft shaft = row.lapis().get(k);
		return Verdict.State.of(shaft.gain(), guide.band(shaft)) == Verdict.State.MINE;
	}

	@Test
	void withoutAKeyPriceOnlyLapisCounts() {
		Guide off = run(Map.of("Umber", 1.0), false);
		Guide guide = run(Map.of("Umber", 1.0), true);
		assertFalse(guide.metal().opened());
		assertEquals(off.rows(), guide.rows());
		assertEquals(gain(guide, corpses(2)), gain(guide, corpses(2, "Umber")));
	}

	@Test
	void lapisOnlyLeavesMetalOut() {
		Guide guide = run(DEAR, false);
		assertEquals(gain(guide, corpses(2)), gain(guide, corpses(2, "Umber", "Tungsten")));
		for (Shaft shaft : guide.row("PERI").lapis()) assertEquals(0, shaft.metal());
	}

	@Test
	void pastShaftsCountALootedCorpseOnce() {
		Row all = run(DEAR, true).row("PERI");
		Row lapis = run(DEAR, false).row("PERI");
		for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) assertEquals(lapis.lapis().get(k).coins(), all.with(k, 0, 0).coins(), 1e-3);
	}

	@Test
	void aCampfireEarnsMoreWithMoreCorpses() {
		Guide guide = run(DEAR, true);
		assertTrue(Verdict.campfire(guide, PLAYER, PERIDOT, corpses(2, "Umber"), 0) > Verdict.campfire(guide, PLAYER, PERIDOT, corpses(2), 0));
	}
}
