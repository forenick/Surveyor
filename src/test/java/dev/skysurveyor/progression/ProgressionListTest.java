package dev.skysurveyor.progression;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.Result;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.StatRow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionListTest {
	private static final long NOW = 1_800_000_000_000L;
	private static final Upgrades ALL = Upgrades.defaults();
	// made up: every item 1M on the bin, so per 1M follows the gain
	private static final Function<String, ItemPrice> MILLION = id -> new ItemPrice(null, null, 1_000_000.0);

	static Result build(Gear gear, Function<String, ItemPrice> book) {
		Owned owned = Owned.of(ALL, gear);
		Map<String, Owned.Base> base = new HashMap<>();
		for (Upgrades.Upgrade u : ALL.list()) base.put(u.id(), Owned.base(gear, u, Owned.Place.SHAFT, NOW));
		UpgradePrices prices = UpgradePrices.of(ALL, book, UpgradePrices.Side.INSTA_BUY);
		ProgressionList.Input in = new ProgressionList.Input(ProgressionTest.midPlayer(), ALL, owned.all(Owned.Place.SHAFT, NOW),
				owned.all(Owned.Place.TUNNELS, NOW), base, prices, id -> null, id -> null, Map.of());
		return ProgressionList.build(in);
	}

	// a player w/ nothing: every row said "dont have" by hand
	private static Gear nothing() {
		Gear gear = new Gear();
		for (Upgrades.Upgrade u : ALL.list()) gear.mark(u.id(), -1, NOW);
		return gear;
	}

	@Test
	void listIsMostPerCoinFirst() {
		Result r = build(nothing(), MILLION);
		assertTrue(r.prices());
		assertTrue(r.list().size() > 20, r.list().size() + " rows");
		for (int i = 1; i < r.list().size(); i++) {
			Double before = r.list().get(i - 1).valued().perMillion();
			Double now = r.list().get(i).valued().perMillion();
			assertTrue(before == null || now != null && before >= now, r.list().get(i).id());
		}
		for (Row row : r.list()) {
			assertTrue(row.priced(), row.id());
			assertTrue(row.valued().gain() > 0, row.id());
		}
		r.notWorth().forEach(row -> assertTrue(row.valued().gain() <= 0, row.id()));
		r.noPrice().forEach(row -> assertFalse(row.priced(), row.id()));
		// marked by hand: nothing left unseen, nothing owned
		assertTrue(r.notSeen().isEmpty());
		assertTrue(r.owned().isEmpty());
	}

	@Test
	void rowsAreTheFirstStep() {
		Result r = build(nothing(), MILLION);
		// items go one step at a time
		assertEquals(0, r.row("drill_base").tier());
		assertEquals(0, r.row("scatha_pet").tier());
		for (Row row : r.list()) assertFalse(row.name().endsWith(" reforge"), row.id());
	}

	@Test
	void noPricesYetMeansGainsOnly() {
		Result r = build(nothing(), id -> null);
		assertFalse(r.prices());
		assertTrue(r.list().isEmpty());
		assertTrue(r.noPrice().size() > 20);
		for (int i = 1; i < r.noPrice().size(); i++) {
			assertTrue(r.noPrice().get(i - 1).valued().gain() >= r.noPrice().get(i).valued().gain());
		}
	}

	@Test
	void byStatIsCheapestPointFirst() {
		Result r = build(nothing(), MILLION);
		assertFalse(r.chips().isEmpty());
		Chip pristine = r.chips().stream().filter(c -> c.key().equals("pristine")).findFirst().orElseThrow();
		assertTrue(pristine.point() > 0);
		List<StatRow> rows = ProgressionList.byStat(r.list(), pristine);
		assertFalse(rows.isEmpty());
		Double last = null;
		for (StatRow s : rows) {
			assertTrue(s.points() > 0, s.row().id());
			assertTrue(s.gain() > 0, s.row().id());
			if (s.perPoint() == null) continue;
			if (last != null) assertTrue(last <= s.perPoint(), s.row().id());
			last = s.perPoint();
		}
		// a chip only for stats something in the list gives
		for (Chip c : r.chips()) assertFalse(ProgressionList.byStat(r.list(), c).isEmpty(), c.key());
	}

	// nicks gear from the game logs: end game, so mostly owned
	@Test
	void nicksGearFolds() {
		Result r = build(OwnedTest.nicks(NOW), MILLION);
		// his lustrous drill + belt hold things the file has no stats for
		assertEquals(List.of("belt_base", "drill_lustrous"), r.leftOut());
		Set<String> seen = new HashSet<>();
		for (Row row : r.list()) assertTrue(seen.add(row.id()), row.id());
		for (Row row : r.notWorth()) assertTrue(seen.add(row.id()), row.id());
		for (Row row : r.noPrice()) assertTrue(seen.add(row.id()), row.id());
		for (Plain p : r.notSeen()) assertTrue(seen.add(p.id()), p.id());
		// typed rows wait for a level
		assertNotNull(plain(r.notSeen(), "cut_loose"));
		Plain drill = plain(r.owned(), "drill_base");
		assertNotNull(drill);
		assertFalse(drill.marked());
		assertNull(r.row("drill_base"));
	}

	@Test
	void typedLevelMovesTheRow() {
		Gear gear = OwnedTest.nicks(NOW);
		gear.mark("cut_loose", 1, NOW);
		Result r = build(gear, MILLION);
		assertNull(plain(r.notSeen(), "cut_loose"));
		Plain owned = plain(r.owned(), "cut_loose");
		assertEquals(1, owned.tier());
		assertTrue(owned.marked());
		Row next = r.row("cut_loose");
		assertNotNull(next);
		assertEquals(2, next.tier());
	}

	@Test
	void sameNameAndPlaceSaidOnce() {
		Result r = build(new Gear(), MILLION);
		Plain wisp = plain(r.notSeen(), "wisp");
		assertNotNull(wisp);
		assertEquals("", wisp.where());
	}

	private static Plain plain(List<Plain> list, String id) {
		return list.stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
	}

	@Test
	void pricesFollowTheSetting() {
		Function<String, ItemPrice> book = id -> switch (id) {
			case "PERFECT_TOPAZ_GEM" -> new ItemPrice(16_000_000.0, 17_000_000.0, null);
			// lvl 1 only, prices.json 12-10 has no lvl 100 scatha
			case "SCATHA;4" -> new ItemPrice(null, null, 8_600_000.0);
			default -> null;
		};
		UpgradePrices buy = UpgradePrices.of(ALL, book, UpgradePrices.Side.INSTA_BUY);
		UpgradePrices order = UpgradePrices.of(ALL, book, UpgradePrices.Side.BUY_ORDER);
		assertEquals(17_000_000.0, buy.prices().get("PERFECT_TOPAZ_GEM"));
		assertEquals(16_000_000.0, order.prices().get("PERFECT_TOPAZ_GEM"));
		assertEquals(8_600_000.0, buy.prices().get("PET_SCATHA;LEGENDARY;100"));
		assertTrue(buy.from().contains("PET_SCATHA;LEGENDARY;100"));
		Function<String, ItemPrice> top = id -> id.equals("SCATHA;4+100") ? new ItemPrice(null, null, 400_000_000.0) : book.apply(id);
		UpgradePrices full = UpgradePrices.of(ALL, top, UpgradePrices.Side.INSTA_BUY);
		assertEquals(400_000_000.0, full.prices().get("PET_SCATHA;LEGENDARY;100"));
		assertFalse(full.from().contains("PET_SCATHA;LEGENDARY;100"));
	}

	// design s10 + mockup v2
	@Test
	void formats() {
		assertEquals("2.3M", ProgressionText.two(2_300_000));
		assertEquals("610k", ProgressionText.two(610_000));
		assertEquals("7k", ProgressionText.two(7_000));
		assertEquals("0.8k", ProgressionText.two(800));
		assertEquals("170k", ProgressionText.price(170_000));
		assertEquals("16.5M", ProgressionText.price(16_500_000));
		assertEquals("211.8M", ProgressionText.price(211_800_000));
		assertEquals("17m", ProgressionText.hours(17 / 60.0));
		assertEquals("8h 10m", ProgressionText.hours(8 + 10 / 60.0));
		assertEquals("2h", ProgressionText.hours(2));
		assertEquals("18h", ProgressionText.hours(18.2));
		assertEquals("160h", ProgressionText.hours(158));
		assertEquals("1,000h+", ProgressionText.hours(1200));
		assertEquals("8.3M", ProgressionText.each(8_300_000));
		assertEquals("59k", ProgressionText.each(59_000));
		assertEquals("§a+1.3M", ProgressionText.gain(1_300_000));
		assertEquals("§c-190k", ProgressionText.gain(-190_000));
		assertEquals("§5+2 Pristine", ProgressionText.stat("pristine", 2));
		assertEquals("§a-4% Ability cooldown", ProgressionText.stat("cooldown_reduction", 4));
		Valued none = new Valued(1000, null, null, null, Map.of(), List.of());
		assertEquals(ProgressionText.NONE, ProgressionText.perMillion(none));
		assertEquals(ProgressionText.NONE, ProgressionText.payback(none));
		assertEquals(ProgressionText.NONE, ProgressionText.priceText(null));
	}

	// no item list yet (first start, offline)
	@Test
	void partNamesWithoutTheItemList() {
		Function<String, String> none = id -> null;
		assertEquals("Prismatic I", ProgressionList.partName(none, "ENCHANTMENT_PRISMATIC_1"));
		assertEquals("Goblin Omelette Blue Cheese", ProgressionList.partName(none, "GOBLIN_OMELETTE_BLUE_CHEESE"));
		assertEquals("Blue Cheese Goblin Omelette", ProgressionList.partName(id -> "Blue Cheese Goblin Omelette", "GOBLIN_OMELETTE_BLUE_CHEESE"));
	}
}
