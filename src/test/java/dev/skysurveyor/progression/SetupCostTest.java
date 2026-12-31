package dev.skysurveyor.progression;

import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.SetupCost.Point;
import dev.skysurveyor.progression.SetupCost.Taken;
import dev.skysurveyor.progression.SetupCost.Worth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

	private static Worth worth(Map<String, Double> prices, Plain... owned) {
		List<Plain> list = List.of(owned);
		return SetupCost.count(list, ALL, id -> list.stream().anyMatch(p -> p.id().equals(id)) ? Owned.State.HAS : Owned.State.NONE,
				id -> Valued.Have.NONE, prices, false).worth();
	}

	private static final Map<String, Double> HELMET = Map.of("DIVAN_HELMET", 10e6, "PERFECT_TOPAZ_GEM", 16e6, "FLAWLESS_TOPAZ_GEM", 3e6, "GEMSTONE_CHAMBER", 5e6);

	@Test
	void onlyTheGemThatIsInCounts() {
		assertEquals(10e6, worth(HELMET, owned("divan_helmet", 3)).coins());
		assertEquals(31e6, worth(HELMET, owned("divan_helmet", 3), owned("divan_helmet_topaz", 4)).coins());
		assertEquals(18e6, worth(HELMET, owned("divan_helmet", 3), owned("divan_helmet_topaz", 3)).coins());
		assertEquals(0, worth(HELMET, owned("divan_helmet", 3), owned("divan_helmet_topaz", 4)).uncounted());
	}

	@Test
	void aMissingGemPriceLeavesTheHelmet() {
		Map<String, Double> noTopaz = Map.of("DIVAN_HELMET", 10e6, "GEMSTONE_CHAMBER", 5e6);
		Worth w = worth(noTopaz, owned("divan_helmet", 3), owned("divan_helmet_topaz", 4));
		assertEquals(15e6, w.coins());
		assertEquals(1, w.uncounted());
		assertEquals(10e6, worth(noTopaz, owned("divan_helmet", 3)).coins());
	}

	@Test
	void anUnseenGemIsNotCounted() {
		List<Plain> list = List.of(owned("divan_helmet", 3));
		Worth w = SetupCost.count(list, ALL, id -> id.equals("divan_helmet") ? Owned.State.HAS : Owned.State.NOT_SEEN, id -> Valued.Have.NONE, HELMET, false).worth();
		assertEquals(10e6, w.coins());
		assertEquals(1, w.uncounted());
	}

	@Test
	void twoDrillsCountTwice() {
		Map<String, Double> prices = Map.of("DIVAN_DRILL", 1e9, "FRIGID_HUSK", 20e6, "GLEAMING_CRYSTAL", 30e6);
		double two = 2e9 + 20e6 + 30e6;
		assertEquals(two, worth(prices, owned("drill_base", 4), owned("glacial_drill", 0), owned("lustrous_drill", 0)).coins());
		assertEquals(two, worth(prices, owned("drill_base", 4), owned("drill_lustrous", 0), owned("glacial_drill", 0), owned("lustrous_drill", 0)).coins());
		assertEquals(2e9 + 30e6, worth(prices, owned("drill_base", 4), owned("drill_lustrous", 0), owned("lustrous_drill", 0)).coins());
	}

	@Test
	void eachOwnedPieceAddsItsPrice() {
		Worth drill = worth(MILLION, owned("drill_base", 4));
		Worth engine = worth(MILLION, owned("drill_engine", 4));
		Worth both = worth(MILLION, owned("drill_base", 4), owned("drill_engine", 4));
		assertEquals(drill.coins() + engine.coins(), both.coins());
	}

	@Test
	void noPriceCountsZeroAndIsCounted() {
		Worth w = worth(Map.of(), owned("drill_base", 4), owned("drill_engine", 4));
		assertEquals(0, w.coins());
		assertEquals(2, w.uncounted());
		assertEquals(1, worth(MILLION, owned("organ_donor", 1)).uncounted());
		assertEquals(1, worth(Map.of(), owned("drill_polarvoid", 4)).uncounted());
		Worth some = worth(Map.of("DIVAN_DRILL", 2e9), owned("drill_base", 4), owned("drill_engine", 4));
		assertEquals(2e9, some.coins());
		assertEquals(1, some.uncounted());
	}

	@Test
	void buysStartAtYourWorthAndAddUp() {
		Row a = row("drill_engine", 300e6);
		Row b = row("drill_coating", 60e6);
		List<PlanStep> plan = List.of(new PlanStep(a, 110e6, 300e6, Valued.Have.NONE), new PlanStep(b, 112e6, 360e6, Valued.Have.NONE));
		List<Point> points = SetupCost.points(new Worth(5e9, 1), 100e6, List.of(), plan);
		assertEquals(3, points.size());
		assertTrue(points.get(0).now());
		assertEquals(5e9, points.get(0).cost());
		assertEquals(100e6, points.get(0).coinsPerHour());
		assertEquals(a, points.get(1).row());
		assertEquals(5.3e9, points.get(1).cost());
		assertEquals(110e6, points.get(1).coinsPerHour());
		assertEquals(5.36e9, points.get(2).cost());
		assertEquals(112e6, points.get(2).coinsPerHour());
	}

	@Test
	void ownedGearRunsFromZeroUpToYou() {
		Taken engine = new Taken(owned("drill_engine", 4), 300e6, 80e6);
		Taken drill = new Taken(owned("drill_base", 4), 700e6, 0);
		List<Point> points = SetupCost.points(new Worth(1e9, 0), 100e6, List.of(engine, drill), List.of());
		assertEquals(3, points.size());
		assertEquals(SetupCost.Kind.START, points.get(0).kind());
		assertEquals(0, points.get(0).cost());
		assertEquals(0, points.get(0).coinsPerHour());
		assertEquals(SetupCost.Kind.OWNED, points.get(1).kind());
		assertEquals(drill.plain(), points.get(1).plain());
		assertEquals(700e6, points.get(1).cost());
		assertEquals(80e6, points.get(1).coinsPerHour());
		assertTrue(points.get(2).now());
		assertEquals(1e9, points.get(2).cost());
		assertEquals(100e6, points.get(2).coinsPerHour());
	}

	@Test
	void maxedStillHasALine() {
		Taken drill = new Taken(owned("drill_base", 4), 700e6, 0);
		List<Point> points = SetupCost.points(new Worth(700e6, 0), 100e6, List.of(drill), List.of());
		assertEquals(2, points.size());
		assertTrue(points.getLast().now());
	}

	@Test
	void nothingOwnedNoBuyOrderNoPoints() {
		assertEquals(List.of(), SetupCost.points(new Worth(5e9, 0), 100e6, List.of(), List.of()));
	}

	@Test
	void eachAddsUpToTheWorth() {
		List<Plain> list = List.of(owned("drill_base", 4), owned("drill_engine", 4), owned("divan_helmet", 3), owned("divan_helmet_topaz", 4));
		java.util.function.Function<String, Owned.State> state = id -> list.stream().anyMatch(p -> p.id().equals(id)) ? Owned.State.HAS : Owned.State.NONE;
		Map<String, Double> prices = new java.util.HashMap<>(MILLION);
		prices.putAll(HELMET);
		double sum = SetupCost.count(list, ALL, state, id -> Valued.Have.NONE, prices, false).each().values().stream().mapToDouble(x -> x).sum();
		assertEquals(SetupCost.count(list, ALL, state, id -> Valued.Have.NONE, prices, false).worth().coins(), sum, 1);
	}

	@Test
	void theWholeLineOnRealGear() {
		ProgressionList.Result r = ProgressionListTest.build(OwnedTest.playerGear(1_800_000_000_000L), id -> new dev.skysurveyor.money.ItemPrice(null, null, 1_000_000.0));
		List<Point> points = r.line();
		assertTrue(r.worth().coins() > 0);
		assertFalse(r.down().isEmpty());
		assertEquals(SetupCost.Kind.START, points.getFirst().kind());
		assertEquals(0, points.getFirst().cost(), 1);
		double taken = r.down().stream().mapToDouble(Taken::price).sum();
		assertEquals(r.worth().coins(), taken, 1);
		Point now = points.stream().filter(Point::now).findFirst().orElseThrow();
		assertEquals(r.worth().coins(), now.cost());
		assertEquals(r.now(), now.coinsPerHour());
		assertEquals(r.ahead().size(), points.size() - points.indexOf(now) - 1);
		if (!r.ahead().isEmpty()) assertEquals(r.worth().coins() + r.ahead().getLast().spent(), points.getLast().cost(), 1);
		for (int i = 1; i < points.size(); i++) assertTrue(points.get(i).cost() >= points.get(i - 1).cost());
		for (Point p : points) assertTrue(Double.isFinite(p.coinsPerHour()) && p.coinsPerHour() >= 0, p.toString());
		List<String> order = r.down().stream().map(t -> t.plain().id()).toList();
		if (order.contains("drill_base")) assertEquals("drill_base", order.getLast());
	}

	@Test
	void takingEverythingOffLosesWhatItGave() {
		ProgressionList.Result r = ProgressionListTest.build(OwnedTest.playerGear(1_800_000_000_000L), id -> new dev.skysurveyor.money.ItemPrice(null, null, 1_000_000.0));
		assertTrue(r.down().size() >= 2);
		assertTrue(r.down().get(r.down().size() - 2).after() < r.now());
	}

	@Test
	void aBundledPieceComesOffWithoutItsParts() {
		Upgrades.Upgrade helmet = ALL.get("divan_helmet");
		Valued.Have have = new Valued.Have(3);
		assertEquals(2.0, have.statsOf(helmet).get("pristine"));
		assertEquals(0.0, ProgressionList.alone(helmet, have).getOrDefault("pristine", 0.0));
		assertEquals(have.statsOf(helmet).get("mining_speed"), ProgressionList.alone(helmet, have).get("mining_speed"));
		Upgrades.Upgrade engine = ALL.get("drill_engine");
		assertEquals(new Valued.Have(4).statsOf(engine), ProgressionList.alone(engine, new Valued.Have(4)));
	}

	@Test
	void theBreakdownAddsUpAndGroupsByPiece() {
		ProgressionList.Result r = ProgressionListTest.build(OwnedTest.playerGear(1_800_000_000_000L), id -> new dev.skysurveyor.money.ItemPrice(null, null, 1_000_000.0));
		double sum = r.breakdown().stream().mapToDouble(SetupCost.Group::coins).sum();
		assertEquals(r.worth().coins(), sum, 1);
		for (int i = 1; i < r.breakdown().size(); i++) assertTrue(r.breakdown().get(i - 1).coins() >= r.breakdown().get(i).coins());
		SetupCost.Group drill = r.breakdown().stream().filter(g -> g.items().stream().anyMatch(it -> it.plain().id().equals("drill_base"))).findFirst().orElseThrow();
		assertTrue(drill.items().stream().anyMatch(it -> it.plain().id().equals("drill_engine")));
		assertTrue(r.breakdown().stream().anyMatch(g -> g.name().equals("Pets")));
	}

	@Test
	void everythingOwnedSitsUnderOneItem() {
		ProgressionList.Result r = ProgressionListTest.build(OwnedTest.playerGear(1_800_000_000_000L), id -> null);
		java.util.Map<String, List<ProgressionList.Plain>> items = SetupCost.together(r.owned(), u -> ProgressionList.piece(ALL, u));
		assertEquals(r.owned().size(), items.values().stream().mapToInt(List::size).sum());
		List<ProgressionList.Plain> drill = items.values().stream().filter(l -> l.stream().anyMatch(p -> p.id().equals("drill_engine"))).findFirst().orElseThrow();
		assertEquals("drill_base", drill.getFirst().id());
		assertTrue(items.containsKey("Pets"));
	}

	private static final long NOW = 1_800_000_000_000L;
	private static final java.util.function.Function<String, ItemPrice> BOOK_MILLION = id -> new ItemPrice(null, null, 1_000_000.0);

	private static Gear.Item divan(String reforge, String uuid, String gem) {
		JsonObject data = new JsonObject();
		data.addProperty("id", "DIVAN_DRILL");
		data.addProperty("modifier", reforge);
		data.addProperty("uuid", uuid);
		data.addProperty("rarity_upgrades", 1);
		JsonObject gems = new JsonObject();
		if (gem != null) {
			gems.addProperty("MINING_0", "PERFECT");
			gems.addProperty("MINING_0_gem", gem);
		}
		data.add("gems", gems);
		data.add("enchantments", new JsonObject());
		return new Gear.Item("DIVAN_DRILL", data);
	}

	private static Gear drills(Gear.Item shaft, Gear.Item tunnels) {
		Gear gear = new Gear();
		for (Upgrades.Upgrade u : ALL.list()) {
			if (!"drill".equals(u.on().slot())) gear.mark(u.id(), -1, NOW);
		}
		gear.slot(Owned.Place.SHAFT.key + ".drill", shaft, NOW);
		gear.slot(Owned.Place.TUNNELS.key + ".drill", tunnels, NOW);
		return gear;
	}

	private static double taken(ProgressionList.Result r) {
		return r.down().stream().mapToDouble(Taken::price).sum();
	}

	@Test
	void aPetBelowItsLevelIsNotPricedAtTheTop() {
		Map<String, Double> prices = UpgradePrices.of(ALL, id -> switch (id) {
			case "SCATHA;4" -> new ItemPrice(null, null, 8_600_000.0);
			case "SCATHA;4+100" -> new ItemPrice(null, null, 400_000_000.0);
			default -> null;
		}, UpgradePrices.Side.INSTA_BUY).prices();
		List<Plain> list = List.of(owned("scatha_pet", 3));
		Valued.Have grown = new Valued.Have(3, -1, true, Map.of("mining_fortune", 1.0));
		SetupCost.Count low = SetupCost.count(list, ALL, id -> Owned.State.HAS, id -> grown, prices, false);
		assertEquals(8_600_000.0, low.worth().coins());
		assertEquals(1, low.worth().uncounted());
		assertTrue(low.partial().contains("scatha_pet"));
		SetupCost.Count top = SetupCost.count(list, ALL, id -> Owned.State.HAS, id -> new Valued.Have(3), prices, false);
		assertEquals(400_000_000.0, top.worth().coins());
		assertEquals(0, top.worth().uncounted());
		assertTrue(top.partial().isEmpty());
	}

	@Test
	void aPartlyPricedGemComesOffWithWhatItSitsOn() {
		Map<String, Double> noTopaz = Map.of("DIVAN_HELMET", 10e6, "GEMSTONE_CHAMBER", 5e6);
		List<Plain> list = List.of(owned("divan_helmet", 3), owned("divan_helmet_topaz", 4));
		SetupCost.Count c = SetupCost.count(list, ALL, id -> Owned.State.HAS, id -> Valued.Have.NONE, noTopaz, false);
		assertEquals(java.util.Set.of("divan_helmet_topaz"), c.partial());

		ProgressionList.Result r = ProgressionListTest.build(OwnedTest.playerGear(NOW),
				id -> id.equals("PERFECT_TOPAZ_GEM") ? null : new ItemPrice(null, null, 1_000_000.0));
		assertTrue(r.owned().stream().anyMatch(p -> p.id().equals("divan_helmet_topaz")));
		assertFalse(r.down().stream().anyMatch(t -> t.plain().id().equals("divan_helmet_topaz")));
		assertEquals(r.worth().coins(), taken(r), 1);
		Taken helmet = r.down().stream().filter(t -> t.plain().id().equals("divan_helmet")).findFirst().orElseThrow();
		double gem = r.breakdown().stream().flatMap(g -> g.items().stream()).filter(i -> i.plain().id().equals("divan_helmet_topaz")).findFirst()
				.orElseThrow().coins();
		double alone = r.breakdown().stream().flatMap(g -> g.items().stream()).filter(i -> i.plain().id().equals("divan_helmet")).findFirst()
				.orElseThrow().coins();
		assertEquals(alone + gem, helmet.price(), 1);
	}

	@Test
	void twoReforgedDrillsComeOffAsOneDrill() {
		ProgressionList.Result r = ProgressionListTest.build(drills(divan("glacial", "a", null), divan("lustrous", "b", null)), BOOK_MILLION);
		assertTrue(r.owned().stream().anyMatch(p -> p.id().equals("glacial_drill")));
		assertTrue(r.owned().stream().anyMatch(p -> p.id().equals("lustrous_drill")));
		assertEquals(1, r.down().stream().filter(t -> t.plain().upgrade().on().second()).count());
		assertEquals(r.worth().coins(), taken(r), 1);
		assertEquals(0, r.down().getLast().after());
	}

	@Test
	void whatTakesAnUpgradesPlaceIsNotCounted() {
		Gear.Item lustrous = divan("lustrous", "a", "TOPAZ");
		int base = ProgressionListTest.build(drills(lustrous, lustrous), BOOK_MILLION).worth().uncounted();
		Gear.Item glacial = divan("glacial", "a", "TOPAZ");
		assertEquals(base + 1, ProgressionListTest.build(drills(glacial, glacial), BOOK_MILLION).worth().uncounted());
		Gear.Item jade = divan("lustrous", "a", "JADE");
		assertEquals(base + 1, ProgressionListTest.build(drills(jade, jade), BOOK_MILLION).worth().uncounted());
		ProgressionList.Result two = ProgressionListTest.build(drills(glacial, divan("lustrous", "b", "TOPAZ")), BOOK_MILLION);
		assertEquals(base, two.worth().uncounted());
	}

	@Test
	void anEquivalentIsPricedAndNamedAsWorn() {
		java.util.function.Function<String, ItemPrice> book = id -> switch (id) {
			case "AMBER_NECKLACE" -> new ItemPrice(null, null, 2e6);
			case "TITANIUM_NECKLACE" -> new ItemPrice(null, null, 50e6);
			default -> null;
		};
		Map<String, Double> prices = UpgradePrices.of(ALL, book, UpgradePrices.Side.INSTA_BUY).prices();
		Plain worn = new Plain(ALL.get("pendant_base"), 1, "Titanium Necklace", "", "AMBER_NECKLACE", "Amber Necklace", false);
		assertEquals(2e6, SetupCost.count(List.of(worn), ALL, id -> Owned.State.HAS, id -> Valued.Have.NONE, prices, false).worth().coins());

		JsonObject amber = new JsonObject();
		amber.addProperty("id", "AMBER_NECKLACE");
		Gear gear = new Gear();
		gear.slot("menu.necklace", new Gear.Item("Amber Necklace", amber), NOW);
		Owned owned = Owned.of(ALL, gear);
		ProgressionList.Result r = ProgressionList.build(ProgressionInputBuilder.input(ProgressionTest.midPlayer(), ALL, owned, NOW).book(book)
				.owned(Map.of("pendant_base", "AMBER_NECKLACE")).build());
		Plain pendant = r.owned().stream().filter(p -> p.id().equals("pendant_base")).findFirst().orElseThrow();
		assertEquals("Amber Necklace", pendant.name());
		assertEquals(2e6, r.breakdown().stream().flatMap(g -> g.items().stream()).filter(i -> i.plain().id().equals("pendant_base")).findFirst().orElseThrow()
				.coins());
	}
}
