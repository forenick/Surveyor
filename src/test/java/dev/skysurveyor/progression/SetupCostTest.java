package dev.skysurveyor.progression;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.SetupCost.Point;
import dev.skysurveyor.progression.SetupCost.Worth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SetupCostTest {
	private static final Upgrades ALL = Upgrades.defaults();
	private static final Map<String, Double> MILLION = UpgradePrices.of(ALL, id -> new dev.skysurveyor.money.ItemPrice(null, null, 1_000_000.0),
			UpgradePrices.Side.INSTA_BUY).prices();

	private static Plain owned(String id, int tier) {
		return new Plain(ALL.get(id), tier, id, "", null, id, false);
	}

	private static Row row(String id, double price) {
		return new Row(ALL.get(id), 0, id, "", null, id, null, new Valued(1, price, null, null, Map.of(), List.of(), Map.of()), List.of(), false, List.of(),
				null, null, false, false);
	}

	@Test
	void partsAnItemComesWithCountOnce() {
		Worth helmet = SetupCost.worth(List.of(owned("divan_helmet", 3)), MILLION);
		Worth topaz = SetupCost.worth(List.of(owned("divan_helmet_topaz", 4)), MILLION);
		Worth both = SetupCost.worth(List.of(owned("divan_helmet", 3), owned("divan_helmet_topaz", 4)), MILLION);
		assertTrue(topaz.coins() > 0);
		assertEquals(helmet.coins(), both.coins());
		assertEquals(0, both.unpriced());
	}

	@Test
	void eachOwnedPieceAddsItsPrice() {
		Worth drill = SetupCost.worth(List.of(owned("drill_base", 4)), MILLION);
		Worth engine = SetupCost.worth(List.of(owned("drill_engine", 4)), MILLION);
		Worth both = SetupCost.worth(List.of(owned("drill_base", 4), owned("drill_engine", 4)), MILLION);
		assertEquals(drill.coins() + engine.coins(), both.coins());
	}

	@Test
	void noPriceCountsZeroAndIsCounted() {
		Worth w = SetupCost.worth(List.of(owned("drill_base", 4), owned("scatha_pet", 3)), Map.of());
		assertEquals(0, w.coins());
		assertEquals(2, w.unpriced());
		Worth some = SetupCost.worth(List.of(owned("drill_base", 4), owned("drill_engine", 4)), Map.of("DIVAN_DRILL", 2e9));
		assertEquals(2e9, some.coins());
		assertEquals(1, some.unpriced());
	}

	@Test
	void pointsStartAtYourWorthAndAddUp() {
		Row a = row("drill_engine", 300e6);
		Row b = row("drill_coating", 60e6);
		List<PlanStep> plan = List.of(new PlanStep(a, 110e6, 300e6, Valued.Have.NONE), new PlanStep(b, 112e6, 360e6, Valued.Have.NONE));
		List<Point> points = SetupCost.points(new Worth(5e9, 1), 100e6, plan);
		assertEquals(3, points.size());
		assertTrue(points.get(0).now());
		assertNull(points.get(0).row());
		assertEquals(5e9, points.get(0).cost());
		assertEquals(100e6, points.get(0).coinsPerHour());
		assertEquals(a, points.get(1).row());
		assertEquals(5.3e9, points.get(1).cost());
		assertEquals(110e6, points.get(1).coinsPerHour());
		assertEquals(5.36e9, points.get(2).cost());
		assertEquals(112e6, points.get(2).coinsPerHour());
	}

	@Test
	void noBuyOrderNoPoints() {
		assertEquals(List.of(), SetupCost.points(new Worth(5e9, 0), 100e6, List.of()));
	}

	@Test
	void theWholeBuyOrderIsOnTheLine() {
		ProgressionList.Result r = ProgressionListTest.build(OwnedTest.playerGear(1_800_000_000_000L), id -> new dev.skysurveyor.money.ItemPrice(null, null, 1_000_000.0));
		List<Point> points = SetupCost.points(r.worth(), r.now(), r.plan());
		assertEquals(r.plan().size() + 1, points.size());
		assertEquals(r.worth().coins() + r.plan().getLast().spent(), points.getLast().cost());
		assertTrue(r.worth().coins() > 0);
	}
}
