package dev.skysurveyor.progression;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotmTreeTest {
	private static final HotmTree TREE = HotmTree.defaults();
	private static final long NOW = 1_797_300_000_000L;

	private static Gear fed() {
		Gear gear = new Gear();
		OwnedTest.feed(gear, OwnedTest.screen("Heart of the Mountain", "2026-12-14"), NOW);
		assertFalse(HotmNow.of(TREE, gear, "crystaline", NOW).whole());
		OwnedTest.feed(gear, MenuScanTest.top(), NOW);
		return gear;
	}

	static HotmNow read() {
		return HotmNow.of(TREE, fed(), "crystaline", NOW);
	}

	private static JsonObject cleared() throws IOException {
		return clearedMenu(0);
	}

	private static JsonObject firstPerkBought() throws IOException {
		return clearedMenu(1);
	}

	private static JsonObject clearedMenu(int line) throws IOException {
		try (InputStream in = HotmTreeTest.class.getResourceAsStream("/progression/hotm-cleared.jsonl")) {
			return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")[line]).getAsJsonObject();
		}
	}

	@Test
	void clearedTreeCanBePlannedFromTheHalfOnScreen() throws IOException {
		Gear gear = fed();
		OwnedTest.feed(gear, cleared(), NOW + 1);
		HotmNow now = HotmNow.of(TREE, gear, "crystaline", NOW + 1);
		assertTrue(now.whole());
		assertEquals(Map.of("Core of the Mountain", 10), now.levels());
		assertEquals(25, now.tokens());
		Gear fresh = new Gear();
		OwnedTest.feed(fresh, cleared(), NOW);
		assertEquals(now.levels(), HotmNow.of(TREE, fresh, "crystaline", NOW).levels());
		HotmPlan plan = HotmPlan.of(TREE, now, now.levels()).up(TREE.perk("Mining Speed"), 5);
		assertEquals("Mining Speed", plan.next(plan.changes(s -> 0), null).perk().name());
	}

	@Test
	void firstPerkAfterAResetKeepsTheTree() throws IOException {
		for (Gear gear : List.of(fed(), new Gear())) {
			OwnedTest.feed(gear, cleared(), NOW + 1);
			OwnedTest.feed(gear, firstPerkBought(), NOW + 2);
			HotmNow now = HotmNow.of(TREE, gear, "crystaline", NOW + 2);
			assertTrue(now.whole());
			assertEquals(Map.of("Core of the Mountain", 10, "Mining Speed", 1), now.levels());
			assertEquals(25, now.tokens());
			assertEquals(0, gear.allTrees().get("crystaline").perks().get("Speedy Mineman").bought());
		}
	}

	@Test
	void renamedPerkOnAClearedTreeIsStillRead() throws IOException {
		Gear gear = new Gear();
		JsonObject menu = JsonParser.parseString(cleared().toString().replace("Core of the Mountain", "Heart of the Hill")).getAsJsonObject();
		OwnedTest.feed(gear, menu, NOW);
		assertTrue(gear.allTrees().get("crystaline").perks().get("Heart of the Hill").bought() > 0);
	}

	@Test
	void halfLoadedMenuIsNotAClearedTree() throws IOException {
		for (int missing : new int[] {52, 31}) {
			Gear gear = fed();
			JsonObject menu = cleared();
			menu.getAsJsonArray("slots").asList().removeIf(s -> s.getAsJsonObject().get("slot").getAsInt() == missing);
			OwnedTest.feed(gear, menu, NOW + 1);
			assertFalse(HotmNow.of(TREE, gear, "crystaline", NOW + 1).whole());
			assertTrue(gear.allTrees().get("crystaline").perks().get("Speedy Mineman").bought() > 0);
		}
	}

	@Test
	void treeFromSomeoneWithTheCoreKeepsItsPerks() {
		Map<String, Integer> levels = Map.of("Mining Speed", 1, "Keep It Cool", 1);
		assertEquals(levels, TREE.connected(levels));
		assertFalse(TREE.canOpen(levels, TREE.perk("Keep It Cool")));
		assertEquals(Map.of(), TREE.connected(Map.of("Mole", 1)));
	}

	@Test
	void planStaysThroughAReset() throws IOException {
		Gear gear = fed();
		HotmNow before = HotmNow.of(TREE, gear, "crystaline", NOW);
		HotmPlans plans = new HotmPlans();
		HotmPlan plan = HotmPlan.of(TREE, before, before.levels()).up(TREE.perk("Mining Speed"), 5);
		plans.put("crystaline", true, plan);
		Map<String, Integer> planned = plans.get("crystaline").levels();
		OwnedTest.feed(gear, cleared(), NOW + 1);
		assertFalse(plans.follow(TREE, "crystaline", before, HotmNow.of(TREE, gear, "crystaline", NOW + 1)));
		assertEquals(planned, plans.get("crystaline").levels());
	}

	@Test
	void sameReadingAfterAnExpiredOneIsNews() {
		Gear gear = fed();
		GearTrees.Tree was = gear.allTrees().get("crystaline");
		assertFalse(gear.tree("crystaline", true, was.perks(), was.singles(), was.bar(), true, true, NOW));
		Map<String, Gear.Perk> later = new LinkedHashMap<>();
		long then = NOW + 31L * 24 * 3_600_000;
		was.perks().forEach((name, p) -> later.put(name, new Gear.Perk(then, p.level(), p.max(), p.enabled(), p.next())));
		assertTrue(gear.tree("crystaline", true, later, was.singles(), was.bar(), true, true, then));
	}

	@Test
	void table() {
		assertEquals(46, TREE.perks().size());
		assertEquals(List.of("Old-School", "Mole"), TREE.around(TREE.perk("Professional")).stream().map(Perk::name).toList());
		assertEquals(6, TREE.perks().stream().filter(p -> p.kind() == Kind.ABILITY).count());
		assertNull(TREE.at(3, 4));
	}

	@Test
	void sameCostsAsPowderPage() {
		for (Upgrades.Perk p : Upgrades.defaults().perks()) {
			Perk mine = TREE.perk(p.name());
			assertNotNull(mine, p.name());
			assertEquals(p.max(), mine.max(), p.name());
			assertEquals(p.powder(), mine.powder(), p.name());
			for (int level = 2; level <= p.max(); level++) assertEquals(p.cost(level), mine.cost(level), p.name() + " " + level);
		}
	}

	@Test
	void whatOpens() {
		Map<String, Integer> levels = new LinkedHashMap<>(Map.of("Core of the Mountain", 10));
		assertTrue(TREE.canOpen(levels, TREE.perk("Mining Speed")));
		assertTrue(TREE.canOpen(levels, TREE.perk("Keep It Cool")));
		assertFalse(TREE.canOpen(levels, TREE.perk("Mole")));
		levels.put("Efficient Miner", 1);
		assertTrue(TREE.canOpen(levels, TREE.perk("Mole")));
		assertFalse(TREE.canOpen(levels, TREE.perk("Luck of the Cave")));
	}

	@Test
	void menuMatchesTheTable() {
		HotmNow now = read();
		assertTrue(now.whole());
		assertEquals(25, now.tokens());
		assertEquals(10, now.tier());
		assertEquals(TREE.spent(now.levels()), Map.of("token", 25L, "mithril", 8_517_747L, "gemstone", 20_557_928L, "glacite", 26_453_008L));
		assertEquals(now.refund(), TREE.spent(now.levels()));
		assertEquals(Map.of("token", 0L, "mithril", 3_826_609L, "gemstone", 7_907_130L, "glacite", 51_899_589L), now.free());
		assertEquals(now.levels(), TREE.connected(now.levels()));
		assertEquals(1, now.levels().get("Mining Speed Boost"));
		assertEquals(1, now.levels().get("Mineshaft Mayhem"));
		assertNull(now.levels().get("Pickobulus"));
		assertNull(now.levels().get("Daily Powder"));
	}

	@Test
	void treesShareOnePool() {
		Gear gear = new Gear();
		gear.tree("a", true, Map.of(), Map.of(), new GearTrees.Bar(NOW, Map.of("token", 0L, "mithril", 100L), Map.of("token", 25L, "mithril", 900L)), true, true, NOW);
		gear.tree("b", true, Map.of(), Map.of(), new GearTrees.Bar(NOW + 1, Map.of("token", 5L, "mithril", 850L), Map.of("token", 20L, "mithril", 200L)), true, true,
				NOW + 1);
		assertEquals(Map.of("token", 0L, "mithril", 150L), HotmNow.of(TREE, gear, "a", NOW).free());
		assertEquals(Map.of("token", 5L, "mithril", 850L), HotmNow.of(TREE, gear, "b", NOW).free());
		assertNull(HotmNow.of(TREE, gear, "c", NOW));
	}

	@Test
	void savedAndReadBack() {
		Gear gear = fed();
		Gear back = Gear.fromJson(gear.toJson().toString());
		assertEquals(gear.toJson(), back.toJson());
		assertEquals(read(), HotmNow.of(TREE, back, "crystaline", NOW));
	}
}
