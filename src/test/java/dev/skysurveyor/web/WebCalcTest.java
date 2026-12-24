package dev.skysurveyor.web;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.tools.WebCases;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebCalcTest {
	private static final Upgrades ALL = Upgrades.defaults();
	private static final WebSets SETS = WebCases.sets();
	private static final WebCalc CALC = new WebCalc(ALL, SETS);

	@Test
	void theMeasuredGearGivesTheMeasuredNumbers() {
		for (Fiesta.State state : Fiesta.State.values()) {
			YourNumbers measured = CALC.measured(state, Map.of());
			YourNumbers moved = CALC.numbers(SETS.measured().gear(), state, Map.of(), Map.of());
			for (NumberId id : measured.numbers().keySet()) assertEquals(measured.get(id), moved.get(id), Math.abs(measured.get(id)) * 1e-9, id.key());
			measured.layouts().forEach((id, l) -> assertEquals(l.efficiency().value(), moved.layouts().get(id).efficiency().value(), 1e-9, id));
		}
	}

	@Test
	void everyPieceAndPerkOfTheSetsIsInTheUpgrades() {
		Map<String, WebGear> gear = new HashMap<>(Map.of("measured", SETS.measured().gear()));
		SETS.sets().forEach(set -> gear.put(set.id(), set.gear()));
		assertEquals(3, gear.size());
		gear.forEach((name, g) -> {
			g.with(GearStats.RELIC_GEMS, -1).tiers().forEach((id, tier) -> assertTrue(tier >= 0 && tier < ALL.get(id).tiers().size(), name + " " + id));
			g.other().forEach((id, is) -> assertTrue(ALL.get(id).replaces().stream().anyMatch(r -> r.is().equals(is)), name + " " + id));
			ALL.perks().forEach(perk -> assertTrue(g.perks().get(perk.id()) <= perk.max(), name + " " + perk.id()));
			assertEquals(ALL.perks().size(), g.perks().size(), name);
		});
		assertEquals(GameData.defaults().layouts().size(), SETS.measured().layouts().size());
	}

	@Test
	void coinsFollowThePricesOfToday() {
		Map<String, Double> dearer = new HashMap<>();
		SETS.prices().forEach((id, price) -> dearer.put(id, price * 2));
		YourNumbers now = CALC.measured(Fiesta.State.NONE, Map.of());
		YourNumbers then = CALC.measured(Fiesta.State.NONE, dearer);
		for (NumberId id : new NumberId[] {NumberId.COINS_PER_SPAWN, NumberId.OTHER, NumberId.LAPIS_LOOT}) assertEquals(2 * now.get(id), then.get(id), 1e-6);
		WebGear top = SETS.gear("maxed");
		assertEquals(2 * CALC.guide(top, Fiesta.State.NONE, Map.of(), Map.of()).leaving(), CALC.guide(top, Fiesta.State.NONE, dearer, Map.of()).leaving(), 1e-6);
	}

	@Test
	void anItemSellsAfterTaxOrToTheNpc() {
		assertEquals(Map.of("COAL", 98.875, "HARD_STONE", 1.0), SETS.sold(Map.of("COAL", 100.0, "HARD_STONE", 0.1, "STICK", 5.0)));
	}

	@Test
	void dearerGlossyIsWorthTheSameWithoutFortune() {
		double glossy = SETS.prices().get("GLOSSY_GEMSTONE");
		double each = SETS.measured().states().get(Fiesta.State.FLASK).spawnItems().get("GLOSSY_GEMSTONE");
		WebGear lessFortune = SETS.measured().gear().withPerk("mining_fortune", 0);
		double now = CALC.numbers(lessFortune, Fiesta.State.FLASK, Map.of(), Map.of()).get(NumberId.COINS_PER_SPAWN);
		double dearer = CALC.numbers(lessFortune, Fiesta.State.FLASK, Map.of("GLOSSY_GEMSTONE", 2 * glossy), Map.of()).get(NumberId.COINS_PER_SPAWN);
		assertEquals(each * glossy, dearer - now, 1e-3);
	}

	@Test
	void pristinePerCorpseNeedsTheGolem() {
		WebGear without = SETS.gear("maxed").with("glacite_golem_pet", -1);
		assertEquals(0, CALC.numbers(without, Fiesta.State.NONE, Map.of(), Map.of()).get(NumberId.PRISTINE_PER_CORPSE));
		assertTrue(CALC.numbers(SETS.gear("maxed"), Fiesta.State.NONE, Map.of(), Map.of()).get(NumberId.PRISTINE_PER_CORPSE) > 0);
	}

	@Test
	void spreadCountsFromTheFirstPoint() {
		WebGear low = new WebGear(Map.of("drill_base", 3), Map.of(), Map.of());
		assertEquals(0, CALC.numbers(low, Fiesta.State.NONE, Map.of(), Map.of()).get(NumberId.SPREAD), 1e-9);
		assertTrue(CALC.numbers(low.with("attr_devouring_spread", 9), Fiesta.State.NONE, Map.of(), Map.of()).get(NumberId.SPREAD) > 0.02);
	}

	@Test
	void aTypedNumberStaysAsTyped() {
		WebGear low = SETS.gear("655");
		YourNumbers n = CALC.numbers(low, Fiesta.State.NONE, Map.of(), Map.of(NumberId.SPAWN, 150.0, NumberId.EFFICIENCY, 0.5));
		YourNumbers own = CALC.numbers(low, Fiesta.State.NONE, Map.of(), Map.of());
		assertEquals(150, n.get(NumberId.SPAWN));
		assertEquals(0.5, n.get(NumberId.EFFICIENCY));
		assertEquals(own.get(NumberId.SETUP), n.get(NumberId.SETUP));
		double times = 0.5 / own.get(NumberId.EFFICIENCY);
		own.layouts().forEach((id, l) -> assertEquals(l.efficiency().value() * times, n.layouts().get(id).efficiency().value(), 1e-9, id));
	}

	@Test
	void maxedMakesMoreThanThe655Setup() {
		assertTrue(CALC.guide(SETS.gear("maxed"), Fiesta.State.NONE, Map.of(), Map.of()).leaving()
				> CALC.guide(SETS.gear("655"), Fiesta.State.NONE, Map.of(), Map.of()).leaving());
	}
}
