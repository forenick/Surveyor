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

	static ProgressionList.Input input(Gear gear) {
		Owned owned = Owned.of(ALL, gear);
		return new ProgressionList.Input(ProgressionTest.midPlayer(), ALL, owned.all(Owned.Place.SHAFT, NOW), owned.all(Owned.Place.TUNNELS, NOW),
				Map.of(), UpgradePrices.of(ALL, MILLION, UpgradePrices.Side.INSTA_BUY), id -> null, id -> null, Map.of());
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
		// his lustrous drill holds things the file has no stats for
		assertEquals(List.of("drill_lustrous"), r.leftOut());
		// 12-01 equipment screen: jaded divan set on
		for (String piece : List.of("divan_helmet", "divan_chestplate", "divan_leggings", "divan_boots")) {
			assertNull(r.row(piece), piece);
			assertNotNull(plain(r.owned(), piece), piece);
		}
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

	// starting level 3 is nicks w/ his blue cheese (upgrades.json): w/o one ur at 2, so the omelette's +1 counts
	@Test
	void abilityLevelFollowsYourGear() {
		Owned mine = Owned.of(ALL, OwnedTest.nicks(NOW));
		assertEquals(3, ProgressionList.boostLevel(ALL, mine.all(Owned.Place.SHAFT, NOW)));
		Owned none = Owned.of(ALL, nothing());
		assertEquals(2, ProgressionList.boostLevel(ALL, none.all(Owned.Place.SHAFT, NOW)));
		assertEquals(2, ProgressionList.boostLevel(ALL, Map.of()));
		Row cheese = build(nothing(), MILLION).row("drill_blue_cheese");
		Valued.StatPart level = cheese.valued().parts().stream().filter(p -> p.stat().equals("msb_level")).findFirst().orElseThrow();
		assertTrue(level.gain() > 0, "ability level adds " + level.gain());
	}

	// one module slot, two omelettes: never offer one while the other says u have it
	@Test
	void omelettesAgree() {
		Result cheese = build(OwnedTest.withModule("goblin_omelette_blue_cheese", NOW), MILLION);
		assertNull(cheese.row("drill_blue_cheese"));
		assertNotNull(plain(cheese.owned(), "drill_blue_cheese"));
		Row sunny = row(cheese, "drill_sunny_lustrous");
		assertTrue(sunny.valued().gain() < 0, "sunny side loses " + sunny.valued().gain());
		assertEquals(-1, part(sunny, "msb_level").points());

		Result side = build(OwnedTest.withModule("goblin_omelette_sunny_side", NOW), MILLION);
		Row offered = side.row("drill_blue_cheese");
		assertNotNull(offered);
		assertEquals(1, part(offered, "msb_level").points());
		assertTrue(part(offered, "msb_level").gain() > 0);
		assertNull(row(side, "drill_sunny_lustrous"));
		assertNotNull(plain(side.owned(), "drill_sunny_lustrous"));

		Result bare = build(OwnedTest.withModule(null, NOW), MILLION);
		for (String id : List.of("drill_blue_cheese", "drill_sunny_lustrous")) {
			Row r = row(bare, id);
			assertNotNull(r, id);
			assertFalse(r.valued().parts().stream().anyMatch(p -> p.points() < 0), id + " from nothing");
		}

		// marked "dont have" on a drill that shows it: the slot counts as empty for both
		Gear marked = OwnedTest.withModule("goblin_omelette_blue_cheese", NOW);
		marked.mark("drill_blue_cheese", -1, NOW);
		Result m = build(marked, MILLION);
		assertNotNull(m.row("drill_blue_cheese"));
		assertFalse(row(m, "drill_sunny_lustrous").valued().parts().stream().anyMatch(p -> p.points() < 0));
	}

	// any list it sits in
	private static Row row(Result r, String id) {
		for (List<Row> list : List.of(r.list(), r.notWorth(), r.noPrice())) {
			for (Row row : list) {
				if (row.id().equals(id)) return row;
			}
		}
		return null;
	}

	private static Valued.StatPart part(Row row, String stat) {
		return row.valued().parts().stream().filter(p -> p.stat().equals(stat)).findFirst().orElseThrow(() -> new AssertionError(row.id() + " has no " + stat));
	}

	// an enchant is a book, named like the game names it (enchant id pristine = Prismatic)
	@Test
	void booksLookLikeBooks() {
		Result r = build(nothing(), MILLION);
		Row flowstate = r.row("drill_flowstate");
		assertEquals("ENCHANTED_BOOK", flowstate.icon());
		assertEquals("Enchanted Book", flowstate.iconName());
		Row prismatic = r.row("drill_prismatic");
		for (int tier = 1; tier < prismatic.upgrade().tiers().size(); tier++) {
			for (ProgressionList.PricePart part : ProgressionList.parts(prismatic.upgrade(), tier, Valued.Have.NONE, input(nothing()))) {
				assertEquals("Prismatic I", part.name());
				assertEquals("ENCHANTED_BOOK", part.icon());
				assertEquals("Enchanted Book", part.iconName());
			}
		}
		Upgrades.Upgrade lapidary = ALL.get("drill_lapidary");
		assertEquals("Lapidary III", ProgressionList.bookName(lapidary, "ENCHANTMENT_LAPIDARY_3"));
	}

	// not seen yet: the upgrades name, its place and an icon, never the group
	@Test
	void notSeenRowsSayWhatTheyAre() {
		Result r = build(OwnedTest.nicks(NOW), MILLION);
		for (Plain p : r.notSeen()) {
			assertFalse(p.name().equals(p.upgrade().group()), p.id());
			assertNotNull(p.iconName(), p.id());
		}
		Plain skin = plain(r.notSeen(), "frozen_skin");
		assertNotNull(skin);
		// has its ice essence price since kokito's stat_cold_resistance (12-12), so its icon too
		assertEquals("ESSENCE_ICE", skin.icon());
		assertEquals("Ice Essence Shop", skin.where());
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
		// group name is no upgrade name: the item, then where it goes
		assertEquals("Will-o'-wisp", wisp.name());
		assertEquals("Deployable", wisp.where());
		Result helmet = build(nothing(), MILLION);
		assertEquals("", helmet.row("divan_helmet").where());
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
		Valued none = new Valued(1000, null, null, null, Map.of(), List.of(), Map.of());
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

	// the goal's row keeps the goal's tier, even when another tier would show
	@Test
	void goalRowShowsTheGoalTier() {
		Result free = build(nothing(), MILLION);
		Row lapidary = free.row("drill_lapidary");
		int top = lapidary.upgrade().tiers().size() - 1;
		int goalTier = lapidary.tier() == top ? 0 : top;
		Owned owned = Owned.of(ALL, nothing());
		Map<String, Owned.Base> base = new HashMap<>();
		for (Upgrades.Upgrade u : ALL.list()) base.put(u.id(), Owned.Base.OK);
		UpgradePrices prices = UpgradePrices.of(ALL, MILLION, UpgradePrices.Side.INSTA_BUY);
		ProgressionList.Input in = new ProgressionList.Input(ProgressionTest.midPlayer(), ALL, owned.all(Owned.Place.SHAFT, NOW),
				owned.all(Owned.Place.TUNNELS, NOW), base, prices, id -> null, id -> null, Map.of(), new Goal("drill_lapidary", goalTier, NOW, 0, false));
		Row pinned = ProgressionList.build(in).row("drill_lapidary");
		assertEquals(goalTier, pinned.tier());
		assertEquals(Valued.price(lapidary.upgrade(), goalTier, Valued.Have.NONE, prices.prices()), pinned.valued().price());
	}
}
