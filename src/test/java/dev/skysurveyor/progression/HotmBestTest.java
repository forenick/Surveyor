package dev.skysurveyor.progression;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotmBestTest {
	private static final HotmTree TREE = HotmTree.defaults().with(Upgrades.defaults());
	private static final Valued.Player PLAYER = ProgressionTest.r19Player();
	private static final Gear.Trees ONE = new Gear.Trees("a", "a", Map.of());
	private static final Gear.Trees TWO = new Gear.Trees("a", "b", Map.of());
	private static final int[] TOKENS = {1, 3, 5, 7, 9, 11, 14, 16, 18, 20};
	private static final Map<String, Integer> CORE = Map.of("Core of the Mountain", 10);
	private static final Map<String, Long> RICH = Map.of("mithril", 1L << 40, "gemstone", 1L << 40, "glacite", 1L << 40);

	private static HotmNow now(Map<String, Integer> levels, int tier, long tokens, Map<String, Long> powder) {
		Map<String, Long> spent = TREE.spent(levels);
		Map<String, Long> free = new HashMap<>(powder);
		free.put(HotmTree.TOKEN, tokens - spent.getOrDefault(HotmTree.TOKEN, 0L));
		return new HotmNow(levels, free, spent, true, Set.of(), tier);
	}

	private static HotmPlan best(Gear.Trees trees, String tree, HotmNow now) {
		return HotmBest.of(PLAYER, Upgrades.defaults(), trees, tree, TREE, now);
	}

	private static double adds(Gear.Trees trees, String tree, HotmPlan plan) {
		return HotmWorth.of(PLAYER, Upgrades.defaults(), trees, tree, plan).adds().coins();
	}

	private static Map<String, Long> powder(double share) {
		return Map.of("mithril", (long) (3_873_088 * share), "gemstone", (long) (12_076_732 * share), "glacite", (long) (19_876_978 * share));
	}

	@Test
	void everyTreeInTheFileCanBeBought() {
		for (String side : new String[] {null, Upgrades.SHAFT, Upgrades.TUNNEL}) canBeBought(side);
	}

	private static void canBeBought(String side) {
		for (int tier = 1; tier <= HotmTree.TIERS; tier++) {
			for (int core = 0; core <= (tier < 5 ? 0 : 5); core++) {
				HotmNow now = now(core == 0 ? Map.of() : Map.of("Core of the Mountain", 2 * core), tier, TOKENS[tier - 1] + core, RICH);
				List<Perk> perks = HotmBest.perks(TREE, now, side);
				Map<String, Integer> levels = new LinkedHashMap<>(now.levels());
				for (Perk p : perks) levels.put(p.name(), 1);
				String at = side + " tier " + tier + " core " + core;
				assertTrue(perks.size() <= now.tokens() && perks.size() >= Math.min(now.tokens(), 11) - 1, at + " has " + perks.size());
				assertTrue(perks.stream().allMatch(p -> p.tier() <= now.tier()), at);
				assertEquals(levels, TREE.connected(levels), at);
			}
		}
	}

	@Test
	void enoughPowderMaxesEveryPerkThatHelps() {
		HotmPlan plan = best(ONE, "a", now(CORE, 10, 25, RICH));
		assertEquals(25, plan.tokens());
		for (String name : List.of("Speedy Mineman", "Steady Hand", "Mining Master", "Warm Heart", "Surveyor", "Dead Man's Chest", "Gifts from the Departed",
				"No Stone Unturned")) {
			assertEquals(TREE.perk(name).max(), plan.level(TREE.perk(name)), name);
		}
		assertEquals(1, plan.level(TREE.perk("Mole")));
	}

	@Test
	void onlyTheShaftTreeHasFrontLoaded() {
		HotmNow now = now(CORE, 10, 25, RICH);
		HotmPlan shaft = best(TWO, "a", now);
		HotmPlan spawn = best(TWO, "b", now);
		assertEquals(25, shaft.tokens());
		assertEquals(1, shaft.level(TREE.perk("Front Loaded")));
		assertEquals(0, spawn.level(TREE.perk("Front Loaded")));
		for (String rolled : List.of("Dead Man's Chest", "Mineshaft Mayhem")) {
			assertEquals(0, shaft.level(TREE.perk(rolled)), rolled);
			assertEquals(TREE.perk(rolled).max(), spawn.level(TREE.perk(rolled)), rolled);
		}
		assertEquals(best(ONE, "a", now).levels(), spawn.levels());
	}

	@Test
	void freeTokensOfTheShaftTreeGoToFrontLoaded() {
		Map<String, Integer> mine = new LinkedHashMap<>(best(TWO, "a", now(CORE, 10, 25, RICH)).levels());
		mine.remove("Front Loaded");
		mine.remove("Seasoned Mineman");
		HotmPlan plan = best(TWO, "a", now(mine, 10, 25, RICH));
		assertFalse(plan.reset());
		assertEquals(1, plan.level(TREE.perk("Front Loaded")));
	}

	@Test
	void staysWithinThePowderAndBeatsRaisingAllPerksTheSame() {
		for (double share : new double[] {0.03, 0.1, 0.5}) {
			HotmNow now = now(CORE, 10, 25, powder(share));
			HotmPlan plan = best(ONE, "a", now);
			TREE.spent(plan.levels()).forEach((kind, n) -> assertTrue(n <= now.free().get(kind), kind));
			assertTrue(adds(ONE, "a", plan) > adds(ONE, "a", even(now, plan)), "share " + share);
		}
	}

	private static HotmPlan even(HotmNow now, HotmPlan like) {
		HotmPlan out = null;
		for (int step = 0; step <= 200; step++) {
			Map<String, Integer> levels = new LinkedHashMap<>();
			for (String name : like.levels().keySet()) {
				Perk p = TREE.perk(name);
				levels.put(name, p.kind() == Kind.LEVELS && !p.unknown() && Upgrades.defaults().perks().stream().anyMatch(u -> u.name().equals(name))
						? Math.max(1, p.max() * step / 200) : 1);
			}
			HotmPlan plan = HotmPlan.of(TREE, now, levels);
			if (TREE.spent(plan.levels()).entrySet().stream().anyMatch(e -> e.getValue() > now.free().get(e.getKey()))) return out;
			out = plan;
		}
		return out;
	}

	@Test
	void ownSideGetsTheGlaciteFirst() {
		HotmNow now = now(CORE, 10, 25, powder(0.2));
		HotmPlan shaft = best(TWO, "a", now);
		HotmPlan tunnels = best(TWO, "b", now);
		Perk hand = TREE.perk("Steady Hand");
		Perk chest = TREE.perk("Dead Man's Chest");
		assertTrue(shaft.level(hand) > tunnels.level(hand));
		assertTrue(tunnels.level(chest) > shaft.level(chest));
		HotmPlan one = best(ONE, "a", now);
		assertTrue(adds(TWO, "a", shaft) >= adds(TWO, "a", one));
		assertTrue(adds(TWO, "b", tunnels) >= adds(TWO, "b", one));
	}

	@Test
	void noResetForASmallGain() {
		HotmPlan full = best(ONE, "a", now(CORE, 10, 25, RICH));
		Map<String, Integer> other = new LinkedHashMap<>(full.levels());
		other.remove("Gifts from the Departed");
		other.put("Vanguard Seeker", 1);
		HotmPlan plan = best(ONE, "a", now(other, 10, 25, Map.of()));
		assertFalse(plan.reset());
		assertEquals(other, plan.levels());
	}

	@Test
	void resetWhenItPays() {
		HotmPlan plan = best(ONE, "a", now(HotmWorthTest.HALF, 10, 25, RICH));
		assertTrue(plan.reset());
		assertEquals(0, plan.level(TREE.perk("Crystalline")));
		assertEquals(100, plan.level(TREE.perk("Steady Hand")));
	}

	@Test
	void freeTokensGoToTheTreeYouHave() {
		HotmNow now = now(Map.of("Mining Speed", 5, "Titanium Insanium", 1, "Mining Fortune", 3), 4, 7, Map.of("mithril", 1_000L));
		HotmPlan plan = best(ONE, "a", now);
		assertFalse(plan.reset());
		assertEquals(7, plan.tokens());
	}

	@Test
	void reachedPlanStaysTheBest() {
		HotmPlan plan = best(ONE, "a", now(CORE, 10, 25, powder(0.3)));
		Map<String, Long> left = new HashMap<>(powder(0.3));
		TREE.spent(plan.levels()).forEach((kind, n) -> left.computeIfPresent(kind, (k, has) -> has - n));
		assertEquals(plan.levels(), best(ONE, "a", now(plan.levels(), 10, 25, left)).levels());
	}

	private static Map<String, Integer> fullWith(String out, String in) {
		Map<String, Integer> levels = new LinkedHashMap<>(best(ONE, "a", now(CORE, 10, 25, RICH)).levels());
		levels.remove(out);
		levels.put(in, 1);
		return levels;
	}

	@Test
	void lastTokenGoesToThePerkThatPays() {
		Map<String, Integer> mine = fullWith("Gem Lover", "Titanium Insanium");
		mine.remove("Sky Mall");
		HotmPlan plan = best(ONE, "a", now(mine, 10, 25, RICH));
		assertFalse(plan.reset());
		assertEquals(20, plan.level(TREE.perk("Gem Lover")));
	}

	@Test
	void onlyFreePowderWhenNothingIsReset() {
		Map<String, Integer> mine = new LinkedHashMap<>(best(ONE, "a", now(CORE, 10, 25, RICH)).levels());
		mine.put("Warm Heart", 40);
		Map<String, Long> refund = new HashMap<>(TREE.spent(mine));
		// the menu already counts levels that are off screen
		refund.merge("glacite", 5_000_000L, Long::sum);
		HotmNow now = new HotmNow(mine, Map.of("glacite", 100_000L), refund, true, Set.of(), 10);
		HotmPlan plan = best(ONE, "a", now);
		assertFalse(plan.reset());
		assertTrue(TREE.spent(plan.levels()).get("glacite") - TREE.spent(mine).get("glacite") <= 100_000);
	}

	@Test
	void perkThatIsOffGetsNoPowderAndNoReset() {
		Map<String, Integer> mine = new LinkedHashMap<>(best(ONE, "a", now(CORE, 10, 25, RICH)).levels());
		mine.put("Steady Hand", 97);
		mine.put("Rags to Riches", 47);
		mine.put("Gifts from the Departed", 1);
		mine.put("No Stone Unturned", 1);
		HotmNow now = new HotmNow(mine, Map.of("glacite", 1_000_000L), TREE.spent(mine), true, Set.of("Steady Hand"), 10);
		HotmPlan plan = best(ONE, "a", now);
		assertFalse(plan.reset());
		assertEquals(97, plan.level(TREE.perk("Steady Hand")));
		assertEquals(50, plan.level(TREE.perk("Rags to Riches")));
	}

	private static double value(Map<String, Integer> from, HotmPlan plan) {
		Map<String, Double> step = new LinkedHashMap<>();
		for (Upgrades.Perk p : Upgrades.defaults().perks()) {
			Valued.step(p.at(from.getOrDefault(p.name(), 0)), p.at(plan.levels().getOrDefault(p.name(), 0))).forEach((key, x) -> step.merge(key, x, Double::sum));
		}
		return PLAYER.gain(step);
	}

	@Test
	void treeYouDontUseIsMeasuredAgainstTheOneYouDo() {
		Map<String, Integer> played = best(ONE, "a", now(CORE, 10, 25, RICH)).levels();
		Map<String, Gear.Perk> used = new HashMap<>();
		played.forEach((name, level) -> used.put(name, new Gear.Perk(1, level, level, true, 0)));
		for (double share : new double[] {0.1, 0.25, 0.5}) {
			HotmNow empty = now(CORE, 10, 25, powder(share));
			HotmPlan plan = best(new Gear.Trees("a", "a", Map.of("a", used)), "b", empty);
			HotmPlan twice = best(Gear.Trees.NONE, "b", empty);
			assertTrue(value(played, plan) > value(played, twice), "share " + share);
		}
	}
}
