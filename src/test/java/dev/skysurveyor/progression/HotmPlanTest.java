package dev.skysurveyor.progression;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.progression.HotmPlan.Changes;
import dev.skysurveyor.progression.HotmPlan.Step;
import dev.skysurveyor.progression.HotmTree.Perk;
import dev.skysurveyor.util.Resources;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotmPlanTest {
	private static final HotmTree TREE = HotmTree.defaults();
	private static final Map<String, Integer> START = Map.of("Mining Speed", 10, "Mining Fortune", 1, "Efficient Miner", 1, "Core of the Mountain", 3);

	private static HotmNow now(Map<String, Integer> levels, long tokens, long mithril) {
		return new HotmNow(levels, Map.of("token", tokens, "mithril", mithril), TREE.spent(levels), true, Set.of(), 7);
	}

	private static HotmPlan plan(HotmNow now) {
		return HotmPlan.of(TREE, now, now.levels());
	}

	private static Perk perk(String name) {
		return TREE.perk(name);
	}

	private static List<String> names(List<Step> steps) {
		return steps.stream().map(s -> s.perk().name() + " " + s.from() + " to " + s.to()).toList();
	}

	@Test
	void untouchedPlanIsDone() {
		HotmNow real = HotmTreeTest.read();
		Changes changes = plan(real).changes(s -> 0);
		assertTrue(changes.done());
		assertTrue(changes.needs().isEmpty());
		assertNull(plan(real).next(changes, null));
	}

	@Test
	void unlocksWithTokensAndNeighbours() {
		HotmPlan plan = plan(now(START, 2, 0));
		assertFalse(plan.canUnlock(perk("Professional")));
		assertEquals(plan.levels(), plan.up(perk("Professional"), 1).levels());
		HotmPlan more = plan.up(perk("Mole"), 1).up(perk("Professional"), 10);
		assertEquals(10, more.level(perk("Professional")));
		assertEquals(5, more.tokens());
		assertFalse(more.canUnlock(perk("Gem Lover")));
		assertEquals(140, more.up(perk("Professional"), 1000).level(perk("Professional")));
		assertEquals(3, more.up(perk("Core of the Mountain"), 1).level(perk("Core of the Mountain")));
		assertEquals(3, more.down(perk("Core of the Mountain"), 5).level(perk("Core of the Mountain")));
	}

	@Test
	void lockedTierStaysShut() {
		HotmPlan plan = plan(now(Map.of("Core of the Mountain", 3), 25, 0));
		for (String name : List.of("Keep It Cool", "Powder Buff")) plan = plan.up(perk(name), 1);
		assertEquals(1, plan.level(perk("Powder Buff")));
		assertFalse(plan.canUnlock(perk("Steady Hand")));
		assertEquals("§cRequires Tier 8", HotmText.perk(plan, HotmWorth.NONE, perk("Steady Hand")).getLast());
	}

	@Test
	void takingOutDropsWhatHungOnIt() {
		HotmPlan plan = plan(now(START, 3, 0)).up(perk("Mole"), 5).up(perk("Professional"), 1).up(perk("Gem Lover"), 1);
		HotmPlan less = plan.down(perk("Efficient Miner"), 1);
		assertEquals(Map.of("Mining Speed", 10, "Mining Fortune", 1, "Core of the Mountain", 3), less.levels());
		assertEquals(4, plan.down(perk("Mole"), 1).level(perk("Mole")));
	}

	@Test
	void coreHoldsWhatIsAboveIt() {
		HotmPlan plan = plan(now(START, 3, 0)).up(perk("Keep It Cool"), 1).up(perk("Mole"), 1);
		HotmPlan bare = plan.down(perk("Mining Speed"), 50);
		assertEquals(Map.of("Core of the Mountain", 3, "Keep It Cool", 1), bare.levels());
	}

	@Test
	void needsAndOrder() {
		HotmNow now = now(START, 2, 1_000);
		HotmPlan plan = plan(now).up(perk("Professional"), 1).up(perk("Mole"), 1).up(perk("Professional"), 2).up(perk("Mining Speed"), 5)
				.up(perk("Mining Fortune"), 2).up(perk("Efficient Miner"), 1);
		Changes changes = plan.changes(s -> s.perk().name().equals("Mining Fortune") ? 1_000 : 0);
		assertFalse(changes.reset());
		assertEquals(List.of("Mole 0 to 1", "Professional 0 to 1", "Mining Fortune 1 to 3", "Professional 1 to 2", "Efficient Miner 1 to 2",
				"Mining Speed 10 to 15"), names(changes.order()));
		assertEquals(2L, changes.needs().get("token"));
		assertEquals(perk("Mining Speed").cost(10, 15) + perk("Mining Fortune").cost(1, 3) + perk("Efficient Miner").cost(2), changes.needs().get("mithril"));
	}

	@Test
	void nextIsWhatYouCanPay() {
		Map<String, Integer> plan = new LinkedHashMap<>(START);
		plan.putAll(Map.of("Mole", 2, "Mining Speed", 50, "Mining Fortune", 3));
		for (Map.Entry<HotmNow, String> e : Map.of(now(START, 1, 0), "Mole", now(START, 0, 5_000), "Mining Fortune", now(START, 0, 30), "Mining Fortune",
				now(START, 0, 10), "").entrySet()) {
			HotmPlan p = HotmPlan.of(TREE, e.getKey(), plan);
			Step next = p.next(p.changes(s -> 0), null);
			assertEquals(e.getValue(), next == null ? "" : next.perk().name(), e.getKey().free().toString());
		}
	}

	@Test
	void startedPerkGoesOnToItsPlannedLevel() {
		HotmNow before = now(START, 0, 5_000);
		HotmPlan plan = plan(before).up(perk("Mining Speed"), 5).up(perk("Mining Fortune"), 2);
		assertEquals("Mining Fortune", plan.next(plan.changes(s -> 0), null).perk().name());
		Map<String, Integer> bought = new LinkedHashMap<>(START);
		bought.put("Mining Speed", 11);
		String started = HotmPlan.started(before, now(bought, 0, 5_000), null);
		assertEquals("Mining Speed", plan.next(plan.changes(s -> 0), started).perk().name());
		assertEquals("Mining Speed", HotmPlan.started(before, before, started));
		HotmPlan unlock = plan(now(START, 1, 5_000)).up(perk("Mole"), 1).up(perk("Mining Speed"), 5);
		assertEquals("Mole", unlock.next(unlock.changes(s -> 0), started).perk().name());
	}

	@Test
	void lockedTierIsNeverNext() {
		Map<String, Integer> saved = new LinkedHashMap<>(START);
		HotmNow now = new HotmNow(Map.of("Mining Speed", 10, "Mining Fortune", 1), Map.of("token", 1L, "mithril", 0L), Map.of(), true, Set.of(), 2);
		HotmPlan plan = HotmPlan.of(TREE, now, saved);
		Changes changes = plan.changes(s -> 0);
		assertEquals(List.of("Efficient Miner 0 to 1"), names(changes.order()));
		assertNull(plan.next(changes, null));
	}

	@Test
	void reachedPlanKeepsPerksItDoesNotKnow() {
		HotmPlans plans = HotmPlans.fromJson("{\"version\":1,\"plans\":{\"mine\":{\"show\":true,\"levels\":{\"Old Perk\":7,\"Mining Speed\":10,"
				+ "\"Mining Fortune\":1,\"Efficient Miner\":1}}}}");
		assertTrue(plans.follow(TREE, "mine", null, now(START, 0, 0)));
		assertNull(plans.get("mine"));
		assertTrue(plans.json().contains("\"Old Perk\": 7"));
		assertFalse(plans.follow(TREE, "mine", null, now(START, 0, 0)));
		plans.put("mine", true, plan(now(START, 0, 0)).up(perk("Mining Speed"), 1));
		assertEquals(7, plans.get("mine").levels().get("Old Perk"));
	}

	@Test
	void loweringNeedsAReset() {
		HotmNow now = now(START, 0, 1_000);
		Changes changes = plan(now).down(perk("Mining Speed"), 1).changes(s -> 0);
		assertTrue(changes.reset());
		assertEquals(List.of("Mining Speed 10 to 9"), names(changes.takenOut()));
		assertTrue(changes.order().isEmpty());
		assertEquals(perk("Mining Speed").cost(0, 9), changes.needs().get("mithril"));
		assertEquals(1_000 + perk("Mining Speed").cost(0, 10), changes.have().get("mithril"));
		assertEquals(3L, changes.have().get("token"));
	}

	@Test
	void plansFile(@TempDir Path dir) throws IOException {
		HotmNow now = now(START, 2, 0);
		HotmPlans plans = HotmPlans.fromJson("{\"version\":1,\"plans\":{\"mine\":{\"show\":true,\"levels\":{\"Old Perk\":7,\"Mining Speed\":999}}}}");
		HotmPlan loaded = HotmPlan.of(TREE, now, plans.get("mine").levels());
		assertEquals(Map.of("Mining Speed", 50, "Core of the Mountain", 3), loaded.levels());
		plans.put("mine", false, loaded.down(perk("Mining Speed"), 10));
		assertEquals(Map.of("Mining Speed", 40, "Core of the Mountain", 3, "Old Perk", 7), plans.get("mine").levels());
		assertFalse(plans.get("mine").show());
		Path file = dir.resolve("hotm-plans.json");
		SmallFile.write(file, plans.json());
		HotmPlans back = SmallFile.read(file, HotmPlans::fromJson, HotmPlans::json, new HotmPlans(), "HOTM plans");
		assertEquals(plans.get("mine"), back.get("mine"));
		assertEquals(List.of("hotm-plans.json"), files(dir));
		Files.writeString(file, "{\"plans\": {\"mine\": {");
		assertNull(SmallFile.read(file, HotmPlans::fromJson, HotmPlans::json, new HotmPlans(), "HOTM plans").get("mine"));
		assertTrue(files(dir).getFirst().endsWith(".bad"));
	}

	@Test
	void savedTreesInTheFile(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("hotm-plans.json");
		String before = "{\n  \"version\": 1,\n  \"plans\": {}\n}";
		Files.writeString(file, before);
		HotmPlans plans = SmallFile.read(file, HotmPlans::fromJson, HotmPlans::json, new HotmPlans(), "HOTM plans");
		assertEquals(before, plans.json());
		assertEquals(List.of("hotm-plans.json"), files(dir));
		Map<String, Integer> levels = plan(now(START, 2, 0)).picked();
		assertEquals(Map.of("Mining Speed", 10, "Mining Fortune", 1, "Efficient Miner", 1), levels);
		plans.putTree("Shaft gems", levels);
		plans.putTree("Powder", Map.of("Old Perk", 7));
		SmallFile.write(file, plans.json());
		HotmPlans back = SmallFile.read(file, HotmPlans::fromJson, HotmPlans::json, new HotmPlans(), "HOTM plans");
		assertEquals(List.of("Shaft gems", "Powder"), List.copyOf(back.trees().keySet()));
		assertEquals(plans.trees(), back.trees());
		assertEquals(List.of("hotm-plans.json"), files(dir));
		back.removeTree("Shaft gems");
		back.removeTree("Powder");
		assertEquals(before, back.json());
	}

	private static List<String> files(Path dir) throws IOException {
		try (Stream<Path> all = Files.list(dir)) {
			return all.map(p -> p.getFileName().toString()).toList();
		}
	}

	@Test
	void planFollowsWhatWasBoughtInTheGame() {
		HotmNow before = now(START, 2, 0);
		HotmPlans plans = new HotmPlans();
		plans.put("a", false, plan(before).up(perk("Mining Fortune"), 4).down(perk("Mining Speed"), 5));
		Map<String, Integer> bought = new LinkedHashMap<>(START);
		bought.put("Efficient Miner", 7);
		bought.put("Mining Fortune", 3);
		bought.put("Mining Speed", 12);
		assertTrue(plans.follow(TREE, "a", before, now(bought, 2, 0)));
		assertEquals(Map.of("Mining Speed", 5, "Mining Fortune", 5, "Efficient Miner", 7, "Core of the Mountain", 3), plans.get("a").levels());
		assertFalse(plans.get("a").show());
		assertFalse(plans.follow(TREE, "a", null, before));
		assertFalse(plans.follow(TREE, "b", before, before));
	}

	@Test
	void finishedPlanIsForgotten() {
		HotmNow before = now(START, 2, 0);
		HotmPlan plan = plan(before).up(perk("Mining Fortune"), 4);
		HotmPlans plans = new HotmPlans();
		plans.put("a", true, plan);
		assertTrue(plans.follow(TREE, "a", before, now(plan.levels(), 2, 0)));
		assertNull(plans.get("a"));
	}

	@Test
	void costsFollowTheUpgradesList() {
		String json = String.join("\n", Resources.lines("/skysurveyor/upgrades.json")).replaceFirst("(\"id\": \"mining_speed\"[^}]*}[^}]*\"exponent\": )3", "$12");
		HotmTree newer = TREE.with(Upgrades.parse(json));
		assertEquals(9, newer.perk("Mining Speed").cost(2));
		assertEquals(27, perk("Mining Speed").cost(2));
		assertEquals(perk("Mole"), newer.perk("Mole"));
		assertEquals(TREE.perks(), TREE.with(Upgrades.defaults()).perks());
	}
}
