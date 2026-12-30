package dev.skysurveyor.web;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.TunnelNumbers;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.RowsBuild;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.progression.Valued;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.tools.WebCases;
import dev.skysurveyor.tools.WebSetsTool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GearStatsTest {
	private static final long NOW = 1_800_000_000_000L;
	private static final Upgrades ALL = Upgrades.defaults();
	private static final WebSets SETS = WebCases.sets();
	private static final WebCalc CALC = new WebCalc(ALL, SETS);
	private static final WebGear NOTHING = new WebGear(Map.of(), Map.of(), Map.of());

	private static List<ProgressionList.Row> rows(Gear gear) {
		RowsBuild.Snapshot s = RowsBuild.snapshot(gear, CALC.measured(Fiesta.State.NONE, Map.of()), TunnelNumbers.NONE, null, CALC.gemPrices(Map.of()),
				MoneySettings.UpgradePrice.INSTA_BUY, null, Set.of(), PriceBook.EMPTY, Map.of(), Map.of(), List.of(), NOW);
		ProgressionList.Result result = RowsBuild.build(s, true);
		List<ProgressionList.Row> out = new ArrayList<>(result.list());
		out.addAll(result.notWorth());
		out.addAll(result.noPrice());
		return out;
	}

	private static int sameSteps(Gear gear) {
		int compared = 0;
		WebGear mine = WebSetsTool.gear(ALL, gear, Map.of(), NOW);
		Map<String, Double> now = GearStats.of(ALL, mine);
		for (ProgressionList.Row row : rows(gear)) {
			Upgrades.Upgrade piece = GearStats.piece(ALL, row.upgrade());
			// the mod also lists what goes on a piece it hasn't seen yet
			if (!row.bundle().isEmpty() || row.upgrade().swap() || piece != null && mine.tier(piece.id()) < 0) continue;
			WebGear bought = mine.with(row.id(), row.tier());
			// the tab prices a new piece with the gems and reforge it needs, the site has those as their own rows
			for (Map.Entry<String, Integer> e : row.upgrade().tiers().get(row.tier()).comesWith().entrySet()) {
				bought = bought.with(e.getKey(), Math.max(mine.tier(e.getKey()), e.getValue()));
			}
			Map<String, Double> step = Valued.step(now, GearStats.of(ALL, bought));
			// these saves only have the drill as it was in a shaft
			boolean drill = "drill".equals(row.upgrade().on().slot());
			for (String side : drill ? List.of(Upgrades.SHAFT) : List.of(Upgrades.SHAFT, Upgrades.TUNNEL)) {
				assertEquals(on(side, row.valued().step()), on(side, step), row.id() + ":" + row.tier() + " " + side);
			}
			compared++;
		}
		return compared;
	}

	private static Map<String, Double> on(String side, Map<String, Double> stats) {
		Map<String, Double> out = new TreeMap<>();
		stats.forEach((key, x) -> {
			if (key.startsWith(side) || key.equals(Upgrades.name(key))) out.merge(Upgrades.name(key), x, Double::sum);
		});
		out.replaceAll((key, x) -> Math.rint(x * 1e6) / 1e6);
		out.values().removeIf(x -> x == 0);
		return out;
	}

	@TestFactory
	Stream<DynamicTest> theSameStepsAsTheProgressionTab() {
		return OldSaves.withFile("progression.json").stream().flatMap(dir -> ALL.list().stream().filter(u -> !carriesOthers(u)).map(u -> DynamicTest.dynamicTest(
				dir.getFileName() + " without " + u.id(), () -> sameSteps(without(dir, u.id())))));
	}

	// the mod still counts the gems of a piece you mark as not owned, and the item a marked pet holds
	private static boolean carriesOthers(Upgrades.Upgrade piece) {
		return ALL.list().stream().anyMatch(u -> piece.on().pet() != null && u.requires().contains(piece.id())
				|| !u.on().item() && !u.on().items().isEmpty() && GearStats.piece(ALL, u) == piece);
	}

	private static Gear without(Path dir, String id) {
		Gear gear = Gear.fromJson(OldSaves.read(dir.resolve("progression.json")));
		gear.mark(id, -1, NOW);
		return gear;
	}

	@Test
	void theComparisonHasRowsInIt() {
		int compared = 0;
		for (Path dir : OldSaves.withFile("progression.json")) compared += sameSteps(without(dir, "drill_lapidary"));
		assertTrue(compared > 10, "only " + compared);
	}

	@Test
	void aTitaniumPieceHasItsOwnBlazing() {
		WebGear titanium = NOTHING.with("cloak_base", 1).with("cloak_blazing", 0);
		assertEquals(Map.of("mining_fortune", 15.0, "mining_speed", 30.0), GearStats.of(ALL, titanium));
		assertEquals(16.0, GearStats.of(ALL, titanium.with("cloak_recomb", 0)).get("mining_fortune"));
	}

	@Test
	void oneItemCountsInTheGearItsIn() {
		WebGear drill = NOTHING.with("drill_base", 4).with("drill_lustrous", 0).with("drill_recomb", 0).withPerk("mining_speed", 50);
		assertEquals(Map.of("mining_speed", 75.0, "mining_fortune", 75.0), GearStats.only(ALL, drill, List.of("drill_lustrous", "drill_recomb")));
	}

	@Test
	void aRelicWithAllGemsPerfectIsARarityHigher() {
		WebGear relic = NOTHING.with("relic_of_power", 3).with("relic_jade", 4).with("relic_amber", 4).with("relic_topaz", 4).with("relic_recomb", 0);
		WebGear full = relic.with(GearStats.RELIC_GEMS, 0);
		assertEquals(Map.of("mining_speed", 40.0, "mining_fortune", 20.0, "pristine", 1.0), GearStats.of(ALL, relic));
		assertEquals(Map.of("mining_speed", 50.0, "mining_fortune", 25.0, "pristine", 1.0), GearStats.of(ALL, full));
		assertEquals(GearStats.of(ALL, full), GearStats.only(ALL, full, full.tiers().keySet()));
		assertEquals(40.0, GearStats.of(ALL, full.with("relic_recomb", -1)).get("mining_speed"));
		assertEquals(40.0, GearStats.of(ALL, full.with("relic_jade", 3)).get("mining_speed"));
		assertEquals(30.0, GearStats.of(ALL, full.with("relic_of_power", 2)).get("mining_speed"));
	}

	@Test
	void whatGoesOnAPieceNeedsThatPiece() {
		assertEquals(Map.of(), GearStats.of(ALL, NOTHING.with("divan_helmet_jaded", 0).with("scatha_pet_item", 1).with("drill_engine", 4)));
	}

	@Test
	void aSecondDrillNeedsTheOtherReforgeOnTheFirst() {
		WebGear glacial = new WebGear(Map.of("drill_base", 4), Map.of("drill_lustrous", "glacial"), Map.of());
		WebGear lustrous = NOTHING.with("drill_base", 4).with("drill_lustrous", 0);
		assertEquals(GearStats.of(ALL, glacial), GearStats.of(ALL, glacial.with("glacial_drill", 0)));
		assertEquals(40.0, GearStats.of(ALL, glacial.with("lustrous_drill", 0)).get("tunnel:mining_fortune"));
		assertEquals(-40.0, GearStats.of(ALL, lustrous.with("glacial_drill", 0)).get("shaft:mining_fortune"));
		WebGear divine = glacial.with("drill_recomb", 0).with("lustrous_drill", 0);
		assertEquals(50.0, GearStats.of(ALL, divine).get("tunnel:mining_fortune"));
		assertEquals(-2.0, GearStats.of(ALL, divine).get("tunnel:fortune_per_cold"));
		assertEquals(Map.of(), GearStats.of(ALL, divine.with("drill_base", -1)));
	}
}
