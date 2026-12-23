package dev.skysurveyor.progression;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.HotmWorth.Gain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotmWorthTest {
	private static final HotmTree TREE = HotmTree.defaults().with(Upgrades.defaults());
	private static final Valued.Player PLAYER = ConsumableRowsTest.player();
	private static final Gear.Trees TWO = new Gear.Trees("a", "b", Map.of());
	private static final Gear.Trees ONE = new Gear.Trees("a", "a", Map.of());
	static final Map<String, Integer> HALF = levels("""
			Mining Speed=1, Mining Speed Boost=1, Precision Mining=1, Mining Fortune=1, Efficient Miner=1, Sky Mall=1, Old-School=1, Professional=1, Mole=1,
			Gem Lover=1, Daily Grind=1, Core of the Mountain=10, Blockhead=1, Speedy Mineman=41, Fortunate Mineman=50, No Stone Unturned=50, Warm Heart=50,
			Surveyor=20, Mineshaft Mayhem=1, Metal Head=20, Eager Adventurer=100, Crystalline=50, Gifts from the Departed=100, Mining Master=10,
			Dead Man's Chest=50, Vanguard Seeker=50""");

	private static Map<String, Integer> levels(String text) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (String part : text.split(",\\s+")) out.put(part.substring(0, part.indexOf('=')), Integer.parseInt(part.substring(part.indexOf('=') + 1)));
		return out;
	}

	static HotmPlan plan(Set<String> off, String... maxed) {
		HotmNow now = new HotmNow(HALF, Map.of("token", 0L, "mithril", 12_342_571L, "gemstone", 22_264_887L, "glacite", 50_301_802L), TREE.spent(HALF), true, off, 10);
		HotmPlan plan = HotmPlan.of(TREE, now, HALF);
		for (String name : maxed) plan = plan.up(TREE.perk(name), 1_000);
		return plan;
	}

	private static HotmWorth worth(Gear.Trees trees, String tree, HotmPlan plan) {
		return HotmWorth.of(PLAYER, Upgrades.defaults(), trees, tree, plan);
	}

	@Test
	void wholeTreeInOneRun() {
		HotmPlan plan = plan(Set.of(), "Mining Speed", "Mining Fortune", "Efficient Miner", "Old-School", "Professional", "Mole", "Gem Lover", "Blockhead",
				"Speedy Mineman");
		HotmWorth worth = worth(TWO, "b", plan);
		double sum = worth.changed().values().stream().mapToDouble(Gain::coins).sum();
		assertEquals(3_473_570, worth.adds().coins(), 1);
		assertEquals(2_641_428, sum, 5);
		assertFalse(worth.adds().unsure());
		assertEquals(Set.of("Mining Speed", "Mining Fortune", "Professional", "Gem Lover", "Speedy Mineman"), worth.changed().keySet());
		assertNull(worth.next().get("Mining Speed"));
	}

	@Test
	void powderIsRankedWithoutTheLevelTheTokenBuys() {
		Map<String, Integer> levels = new LinkedHashMap<>(HALF);
		levels.remove("Gem Lover");
		HotmNow now = new HotmNow(levels, Map.of("token", 1L), TREE.spent(levels), true, Set.of(), 10);
		HotmPlan plan = HotmPlan.of(TREE, now, levels).up(TREE.perk("Gem Lover"), 1).up(TREE.perk("Gem Lover"), 1).up(TREE.perk("Mining Fortune"), 1);
		HotmWorth worth = worth(ONE, "a", plan);
		assertTrue(worth.powder().get("Gem Lover") < worth.changed().get("Gem Lover").coins() / 2);
		assertEquals("Mining Fortune", LiveHotmPlans.View.of("a", plan, worth).changes().order().get(1).perk().name());
	}

	@Test
	void onlyTheTreesOwnSide() {
		HotmPlan less = plan(Set.of());
		less = less.down(TREE.perk("Eager Adventurer"), 50);
		assertTrue(worth(TWO, "a", less).adds().coins() < 0);
		assertEquals(0, worth(TWO, "b", less).adds().coins());
		HotmPlan speed = plan(Set.of(), "Mining Speed");
		double one = worth(ONE, "a", speed).adds().coins();
		for (String tree : List.of("a", "b")) {
			double coins = worth(TWO, tree, speed).adds().coins();
			assertTrue(coins > 0 && coins < one, tree + " " + coins + " of " + one);
		}
		assertNull(worth(TWO, "c", speed).adds());
	}

	@Test
	void untouchedPlanAddsNothingAndPricesTheNextLevel() {
		HotmWorth worth = worth(ONE, "a", plan(Set.of()));
		assertEquals(new Gain(0, false), worth.adds());
		assertTrue(worth.changed().isEmpty());
		assertEquals(PLAYER.gain(Map.of("mining_speed", 20.0)), worth.next().get("Mining Speed").coins(), 1e-6);
		assertNull(worth.next().get("Warm Heart"));
		assertNull(worth.next().get("Mole"));
	}

	@Test
	void unsureWhenAPerkCantBeValued() {
		HotmPlan more = plan(Set.of()).down(TREE.perk("Mineshaft Mayhem"), 1);
		assertTrue(worth(ONE, "a", more).adds().unsure());
		assertEquals(0, worth(ONE, "a", more).adds().coins());
		assertFalse(worth(ONE, "a", plan(Set.of(), "Mole")).adds().unsure());
	}

	@Test
	void perkThatIsOffAddsNothingUntilAReset() {
		HotmPlan off = plan(Set.of("Mining Speed"), "Mining Speed");
		assertEquals(0, worth(ONE, "a", off).adds().coins());
		HotmPlan reset = off.down(TREE.perk("Metal Head"), 5);
		assertEquals(PLAYER.gain(Map.of("mining_speed", 1_000.0)), worth(ONE, "a", reset).adds().coins(), 1e-6);
	}
}
