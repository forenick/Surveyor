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
	private static final List<Map<String, Double>> KEYS = List.of(DEAR, CHEAP, MIXED);
	private static final ShaftId PERIDOT = new ShaftId("PERI_1", "PERI", "1");

	private static Guide run(Map<String, Double> keys, boolean metal) {
		return ShaftModel.run(PLAYER, ShaftModelTest.PRICES, 1_000_000.0, keys, metal ? MetalCorpses.of(LOOT, keys, DATA) : MetalCorpses.NONE, DATA);
	}

	private static List<Corpse> corpses(int lapis, String... metal) {
		List<Corpse> out = new ArrayList<>(Collections.nCopies(lapis, new Corpse("Lapis", false)));
		Arrays.stream(metal).forEach(type -> out.add(new Corpse(type, false)));
		return out;
	}

	private static double gain(Guide guide, List<Corpse> corpses) {
		return Verdict.of(guide, PLAYER, PERIDOT, corpses).gain();
	}

	@Test
	void everyMixOfCorpsesGainsWhatItsCellSays() {
		for (Map<String, Double> keys : KEYS) {
			Guide guide = run(keys, true);
			List<Shaft> cells = guide.row("PERI", "1").lapis();
			for (int lapis = 0; lapis <= 4; lapis++) {
				for (int umber = 0; lapis + umber <= 4; umber++) {
					for (int tungsten = 0; lapis + umber + tungsten <= 4; tungsten++) {
						List<Corpse> shaft = corpses(lapis);
						shaft.addAll(Collections.nCopies(umber, new Corpse("Umber", false)));
						shaft.addAll(Collections.nCopies(tungsten, new Corpse("Tungsten", false)));
						if (!shaft.isEmpty()) assertEquals(cells.get(shaft.size()).gain(), gain(guide, shaft), 1e-9);
					}
				}
			}
		}
	}

	@Test
	void oneMoreCorpseIsAlwaysWorthItsPristine() {
		for (Map<String, Double> keys : KEYS) {
			Guide guide = run(keys, true);
			for (Row row : guide.rows()) {
				for (int k = 1; k < row.lapis().size(); k++) {
					double step = row.lapis().get(k).gain() - row.lapis().get(k - 1).gain();
					assertTrue(step > 0, row.gem().name() + " " + k);
					assertEquals(row.lapis().get(k).pristine(), step, 1e-3);
				}
			}
		}
	}

	@Test
	void spawningAndSkippingMakesTheKeysToo() {
		double metal = ShaftModel.expected(ShaftModel.corpseChance(PLAYER, DATA)) - ShaftModel.expected(ShaftModel.lapisChance(PLAYER, DATA));
		double cycle = PLAYER.get(NumberId.SPAWN) + PLAYER.get(NumberId.NOT_MINING);
		for (Map<String, Double> keys : KEYS) {
			double worth = LOOT - (keys.get("Umber") + keys.get("Tungsten")) / 2;
			double adds = worth * metal * (1 - ShaftModel.vanguardChance(PLAYER, DATA)) / cycle;
			assertEquals(run(keys, false).skipAll() + adds, run(keys, true).skipAll(), 1e-6);
		}
	}

	@Test
	void keysAtALossStillGiveATable() {
		Guide guide = run(Map.of("Tungsten", LOOT * 9, "Umber", LOOT * 9), true);
		assertTrue(guide.skipAll() < 0);
		GuideRun.check(guide, PLAYER);
	}

	// at the best loop, what spawning alone makes too little is exactly what the shafts worth mining add
	@Test
	void theBestLoopBalances() {
		double cycle = PLAYER.get(NumberId.SPAWN) + PLAYER.get(NumberId.NOT_MINING);
		for (Map<String, Double> keys : KEYS) {
			Guide guide = run(keys, true);
			double adds = 0;
			for (Row row : guide.rows()) {
				for (int k = 0; k < guide.chance().length; k++) adds += row.chance() * guide.chance()[k] * Math.max(0, row.lapis().get(k).gain());
			}
			assertEquals((guide.leaving() - guide.skipAll()) * cycle, adds, 1);
			assertTrue(adds > 0);
		}
	}

	@Test
	void everyShaftHasAtLeastTwoCorpses() {
		Guide guide = run(CHEAP, true);
		assertEquals(2, guide.metal().least());
		for (int k = 0; k < 2; k++) assertEquals(0, guide.chance()[k]);
		assertTrue(guide.walk().stream().allMatch(step -> step.lapis() >= 2 && step.chance() > 0));
		assertEquals("Always", GuideText.from(guide.metal(), 2));
		assertEquals("3 corpses", GuideText.from(guide.metal(), 3));
	}

	@Test
	void lootingOrAVanguardChangesNothing() {
		Guide guide = run(DEAR, true);
		assertEquals(gain(guide, corpses(1, "Umber")), gain(guide, List.of(new Corpse("Lapis", true), new Corpse("Umber", true))));
		assertEquals(gain(guide, corpses(2)), gain(guide, corpses(2, "Vanguard")));
		assertEquals(gain(guide, corpses(2)), gain(guide, corpses(2, "Glacite")));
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
	void aShaftNotWorthMiningIsStillLooted() {
		for (boolean metal : new boolean[] {true, false}) {
			Guide guide = run(DEAR, metal);
			ShaftId ruby = new ShaftId("RUBY_1", "RUBY", "1");
			String text = Verdict.of(guide, PLAYER, ruby, corpses(2)).text();
			assertTrue(text.startsWith(metal ? "§cLoot only: -" : "§cSkip: -"), text);
			assertEquals(metal ? "§cLoot only" : "§cSkip", GuideText.mineFrom(guide, guide.row("RUBY")));
		}
	}

	@Test
	void lapisOnlyLeavesMetalOut() {
		Guide guide = run(DEAR, false);
		assertEquals(gain(guide, corpses(2)), gain(guide, corpses(2, "Umber", "Tungsten")));
	}

	@Test
	void aCampfireEarnsMoreWithMoreCorpses() {
		Guide guide = run(DEAR, true);
		assertTrue(Verdict.campfire(guide, PLAYER, PERIDOT, corpses(2, "Umber"), 0) > Verdict.campfire(guide, PLAYER, PERIDOT, corpses(2), 0));
	}
}
