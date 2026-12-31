package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.google.gson.JsonObject;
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
	private static final Function<String, ItemPrice> MILLION = id -> new ItemPrice(null, null, 1_000_000.0);

	static Result build(Gear gear, Function<String, ItemPrice> book) {
		Owned owned = Owned.of(ALL, gear);
		Map<String, Owned.Base> base = new HashMap<>();
		for (Upgrades.Upgrade u : ALL.list()) base.put(u.id(), Owned.check(gear, u, Owned.Place.SHAFT, NOW).base());
		ProgressionList.Input in = ProgressionInputBuilder.input(ProgressionTest.midPlayer(), ALL, owned, NOW).book(book).base(base).build();
		return ProgressionList.build(in);
	}

	static ProgressionList.Input input(Gear gear) {
		return with(gear).build();
	}

	private static ProgressionInputBuilder with(Gear gear) {
		return ProgressionInputBuilder.input(ProgressionTest.midPlayer(), ALL, Owned.of(ALL, gear), NOW).book(MILLION);
	}

	private static Rules.State cold(double coldRes) {
		return new Rules.State(ALL.rules(), Map.of("shaft:cold_resistance", Map.of(coldRes, 1.0)), Map.of("freezing_spread", 10), List.of());
	}

	static Result build(Gear gear, Function<String, ItemPrice> book, Rules.State rules) {
		Owned owned = Owned.of(ALL, gear);
		Map<String, Owned.Base> base = new HashMap<>();
		for (Upgrades.Upgrade u : ALL.list()) base.put(u.id(), Owned.check(gear, u, Owned.Place.SHAFT, NOW).base());
		ProgressionList.Input in = ProgressionInputBuilder.input(ProgressionTest.midPlayer(rules), ALL, owned, NOW).book(book).base(base).build();
		return ProgressionList.build(in);
	}

	private static final Function<String, ItemPrice> TWO_CHEAP = id -> new ItemPrice(null, null,
			id.equals("DIVAN_PENDANT") || id.equals("DWARVEN_HANDWARMERS") ? 1_000_000.0 : 1e12);

	private static Gear oneStepBelow() {
		Gear gear = nothing();
		gear.mark("pendant_base", 1, NOW);
		gear.mark("handwarmers_base", 1, NOW);
		gear.mark("attr_freezing_spread", 9, NOW);
		return gear;
	}

	@Test
	void aBundleCrossesTheStepTogether() {
		Result r = build(oneStepBelow(), TWO_CHEAP, cold(127));
		Row bundle = r.row("bundle:freezing_spread");
		assertNotNull(bundle);
		assertTrue(bundle.isBundle());
		assertEquals(List.of("pendant_base", "handwarmers_base"), bundle.bundle().stream().map(Row::id).toList());
		assertEquals("Pendant of Divan + Dwarven Handwarmers", bundle.name());
		assertEquals("to 140 Cold Resistance", bundle.where());
		assertEquals(2_000_000.0, bundle.valued().price());
		assertEquals(Map.of("shaft:gemstone_spread", 0.5), bundle.valued().derived());
		Row pendant = r.row("pendant_base");
		Row gloves = r.row("handwarmers_base");
		assertTrue(pendant.valued().derived().isEmpty());
		assertTrue(gloves.valued().derived().isEmpty());
		assertTrue(bundle.valued().gain() > pendant.valued().gain() + gloves.valued().gain() + 1000, "bundle adds " + bundle.valued().gain());
		assertEquals(pendant.valued().gain(), bundle.bundle().get(0).valued().gain(), 1e-6);
		Set<String> seen = new HashSet<>();
		for (Row row : r.list()) assertTrue(seen.add(row.id()), row.id());
	}

	@Test
	void noBundleWhenOneRowGetsThere() {
		Result r = build(oneStepBelow(), TWO_CHEAP, cold(131));
		assertNull(r.row("bundle:freezing_spread"));
		assertEquals(Map.of("shaft:gemstone_spread", 0.5), r.row("pendant_base").valued().derived());
		assertTrue(r.row("handwarmers_base").valued().derived().isEmpty());
		assertNull(build(oneStepBelow(), TWO_CHEAP).row("bundle:freezing_spread"));
	}

	@Test
	void sameAsIsARowId() {
		Result r = build(oneStepBelow(), TWO_CHEAP);
		double more = r.row("pendant_base").valued().gain() / r.row("handwarmers_base").valued().gain();
		Result even = build(oneStepBelow(), id -> id.equals("DIVAN_PENDANT") ? new ItemPrice(null, null, 1_000_000 * more * 1.05) : TWO_CHEAP.apply(id));
		Row top = even.list().getFirst();
		assertEquals("handwarmers_base", top.id());
		assertEquals("pendant_base", top.sameAs());
		assertEquals("Pendant of Divan", even.row(top.sameAs()).name());
	}

	@Test
	void theBuyOrderStacks() {
		Result r = build(oneStepBelow(), TWO_CHEAP, cold(127));
		List<ProgressionList.PlanStep> plan = r.plan();
		assertEquals(List.of("pendant_base", "handwarmers_base"), plan.stream().map(s -> s.row().id()).toList());
		assertTrue(plan.get(0).row().valued().derived().isEmpty());
		assertEquals(Map.of("shaft:gemstone_spread", 0.5), plan.get(1).row().valued().derived());
		assertEquals(1_000_000.0, plan.get(0).spent());
		assertEquals(2_000_000.0, plan.get(1).spent());
		assertEquals(r.now() + plan.get(0).row().valued().gain(), plan.get(0).then(), 1);
		assertEquals(plan.get(0).then() + plan.get(1).row().valued().gain(), plan.get(1).then(), 1);
		assertEquals(r.now() + r.row("bundle:freezing_spread").valued().gain(), plan.get(1).then(), 100);
	}

	@Test
	void theBuyOrderOnAFullList() {
		Result r = build(nothing(), MILLION, cold(127));
		List<ProgressionList.PlanStep> plan = r.plan();
		assertFalse(plan.isEmpty());
		assertTrue(plan.size() <= ProgressionList.PLAN_STEPS);
		double then = r.now();
		double spent = 0;
		Set<String> seen = new HashSet<>();
		for (ProgressionList.PlanStep s : plan) {
			Row row = s.row();
			assertTrue(row.priced(), row.id());
			assertTrue(row.valued().gain() > 0, row.id());
			assertFalse(row.upgrade().swap(), row.id());
			assertEquals(then + row.valued().gain(), s.then(), 1, row.id());
			then = s.then();
			spent += row.valued().price();
			assertEquals(spent, s.spent(), 1e-6, row.id());
			if (!row.isBundle() && row.upgrade().steps()) assertTrue(seen.add(row.id()), row.id());
		}
		assertTrue(build(nothing(), id -> null, cold(127)).plan().isEmpty());
	}

	private static ItemPrice gemPrice(String id) {
		return new ItemPrice(null, null, id.startsWith("FLAWED_") ? 480.0 : id.startsWith("FINE_") ? 32_000.0 : id.startsWith("FLAWLESS_") ? 2_600_000.0
				: id.startsWith("PERFECT_") ? 17_000_000.0 : id.equals("RECOMBOBULATOR_3000") ? 10_000_000.0 : 1e12);
	}

	@Test
	void emptyRingSlotsGetTheirBestGems() {
		Gear gear = new Gear();
		JsonObject ring = new JsonObject();
		ring.addProperty("id", "POWER_RING");
		gear.page(Gear.ACCESSORIES, 1, 1, List.of(new Gear.Item("Ring of Power", ring)), NOW);
		Result r = build(gear, ProgressionListTest::gemPrice);
		assertEquals(List.of("Flawless Amber", "Recombobulator", "Perfect Jade"), r.plan().stream().map(s -> s.row().name()).toList());
		for (ProgressionList.PlanStep s : r.plan()) assertTrue(s.row().valued().gain() >= 1, s.row().name() + " adds " + s.row().valued().gain());
	}

	@Test
	void slowOnesStayInTheList() {
		Result r = build(nothing(), id -> new ItemPrice(null, null, 1e13), cold(127));
		assertTrue(r.list().stream().anyMatch(row -> row.valued().gain() > 0 && row.valued().payback() > ProgressionList.PLAN_MAX_HOURS));
		for (Row row : r.notWorth()) assertTrue(row.valued().gain() < 0, row.id());
		for (ProgressionList.PlanStep s : r.plan()) assertTrue(s.row().valued().payback() <= ProgressionList.PLAN_MAX_HOURS, s.row().id());
	}

	private static Gear bareDrill() {
		Gear gear = nothing();
		gear.mark("drill_base", 0, NOW);
		return gear;
	}

	@Test
	void noBuyThatsReplacedRightAway() {
		for (Function<String, ItemPrice> prices : List.of(MILLION, TWO_CHEAP)) {
			Result r = build(bareDrill(), prices, cold(127));
			Map<String, Double> hours = new HashMap<>();
			double spent = 0;
			for (ProgressionList.PlanStep s : r.plan()) {
				spent = s.row().valued().price() / s.then();
				hours.replaceAll((id, h) -> h + s.row().valued().price() / s.then());
				if (s.row().isBundle()) continue;
				Double h = hours.put(s.row().id(), 0.0);
				if (h != null && s.row().valued().step().size() > 0) assertTrue(h >= ProgressionList.PLAN_KEEP_HOURS * 0.9, s.row().id() + " replaced after " + h + " h, " + spent);
			}
		}
	}

	@Test
	void aSkippedPieceTakesItsReforgeAlong() {
		Function<String, ItemPrice> prices = id -> new ItemPrice(null, null, id.startsWith("SORROW_") ? 10_000.0 : id.equals("DIVAN_HELMET") ? 100_000.0
				: id.equals("JADERALD") || id.equals("PERFECT_TOPAZ_GEM") || id.equals("GEMSTONE_CHAMBER") ? 1_000.0 : 1e12);
		List<ProgressionList.PlanStep> plan = build(nothing(), prices, cold(127)).plan();
		List<String> order = plan.stream().map(s -> s.row().id()).toList();
		assertEquals(1, order.stream().filter("divan_helmet"::equals).count(), order.toString());
		assertEquals(3, plan.get(order.indexOf("divan_helmet")).row().tier());
		assertTrue(order.stream().filter("divan_helmet_jaded"::equals).count() <= 1, order.toString());
		assertTrue(!order.contains("divan_helmet_jaded") || order.indexOf("divan_helmet_jaded") > order.indexOf("divan_helmet"), order.toString());
		double then = plan.getFirst().then();
		for (ProgressionList.PlanStep s : plan.subList(1, plan.size())) {
			assertEquals(then + s.row().valued().gain(), s.then(), 1, s.row().id());
			then = s.then();
		}
	}

	@Test
	void aNewPieceOpensItsOwnRows() {
		Result r = build(nothing(), MILLION, cold(127));
		List<String> order = r.plan().stream().map(s -> s.row().id()).toList();
		int piece = -1;
		for (int i = 0; i < order.size(); i++) {
			if (order.get(i).equals("divan_helmet") || order.get(i).equals("divan_chestplate")) piece = i;
			assertFalse(order.get(i).equals("divan_helmet_topaz") || order.get(i).equals("divan_chestplate_topaz"), order.toString());
		}
		assertTrue(piece >= 0, order.toString());
	}

	@Test
	void aPetYouOwnIsNoBuy() {
		Gear gear = OwnedTest.petsMenu("{type:'SCATHA',tier:'LEGENDARY',level:20}", "{type:'SCATHA',tier:'RARE',level:100}");
		Result r = build(gear, MILLION);
		Row scatha = r.row("scatha_pet");
		assertEquals("Scatha Pet (Legendary) to Lvl 100", scatha.name());
		assertFalse(scatha.priced());
		assertEquals(Map.of("tunnel:gemstone_fortune", 25.0), scatha.valued().step());
		assertTrue(r.plan().stream().noneMatch(s -> s.row().id().equals("scatha_pet")));
	}

	@Test
	void anEpicScathaNeedsNoLegendary() {
		assertNull(build(OwnedTest.petsMenu("{type:'SCATHA',tier:'EPIC',level:100}"), MILLION).row("scatha_pet"));
	}

	@Test
	void aGoalOnALowerBookKeepsItsRow() {
		assertEquals(2, build(bareDrill(), MILLION).row("drill_flowstate").tier());
		Result r = ProgressionList.build(with(bareDrill()).goal(new Goal("drill_flowstate", 0, NOW, 0, false)).build());
		assertEquals(0, r.row("drill_flowstate").tier());
		assertNotNull(r.goalPrice());
	}

	private static void wear(Gear gear, Owned.Place place, String slot, String id, String reforge, boolean recombed) {
		JsonObject data = new JsonObject();
		data.addProperty("id", id);
		if (reforge != null) data.addProperty("modifier", reforge);
		if (recombed) data.addProperty("rarity_upgrades", 1);
		gear.slot(place.key + "." + slot, new Gear.Item(id, data), NOW);
	}

	private static void loadout(Gear gear, Owned.Place place, String slot, String id, String reforge) {
		JsonObject data = new JsonObject();
		data.addProperty("id", id);
		data.addProperty("modifier", reforge);
		gear.loadout(place.key, Map.of(slot, new Gear.Item(id, data)), null, NOW);
		gear.loadoutAt(place.key, place.key, NOW);
	}

	@Test
	void theOldReforgeGoesWhereItWas() {
		Gear gear = new Gear();
		loadout(gear, Owned.Place.SHAFT, "cloak", "ANCIENT_CLOAK", "blazing");
		loadout(gear, Owned.Place.TUNNELS, "cloak", "SAPPHIRE_CLOAK", "blazing");
		assertEquals(Map.of("shaft:mining_speed", 30.0), build(gear, MILLION).row("cloak_base").valued().step());
	}

	@Test
	void aNewPieceIsNotRecombed() {
		Gear gear = new Gear();
		wear(gear, Owned.Place.SHAFT, "helmet", "SORROW_HELMET", null, true);
		Function<String, ItemPrice> prices = id -> new ItemPrice(null, null, id.equals("DIVAN_HELMET") || id.equals("PERFECT_TOPAZ_GEM")
				|| id.equals("GEMSTONE_CHAMBER") ? 1_000.0 : id.equals("JADERALD") ? 1_000_000.0 : 1e12);
		List<ProgressionList.PlanStep> plan = build(gear, prices).plan();
		assertEquals(List.of("divan_helmet", "divan_helmet_jaded"), plan.stream().map(s -> s.row().id()).toList());
		assertEquals(Map.of("mining_fortune", 25.0, "mining_speed", 45.0), plan.get(1).row().valued().step());
	}

	@Test
	void gemsAfterARecombAreOneUp() {
		Gear gear = new Gear();
		for (Owned.Place p : Owned.Place.values()) wear(gear, p, "drill", "MITHRIL_DRILL_1", null, false);
		Function<String, ItemPrice> prices = id -> new ItemPrice(null, null, switch (id) {
			case "DIVAN_DRILL" -> 1_000.0;
			case "GLEAMING_CRYSTAL" -> 2_000.0;
			case "RECOMBOBULATOR_3000" -> 3_000.0;
			case "FINE_JADE_GEM" -> 10_000_000.0;
			default -> 1e12;
		});
		List<ProgressionList.PlanStep> plan = build(gear, prices).plan();
		List<String> order = plan.stream().map(s -> s.row().id()).toList();
		int jade = order.indexOf("drill_jade_1");
		assertTrue(order.indexOf("drill_recomb") >= 0 && jade > order.indexOf("drill_recomb"), order.toString());
		Row row = plan.get(jade).row();
		assertEquals(row.upgrade().tiers().get(row.tier()).byRarity().get(3), row.valued().step());
	}

	private static Gear drill(String id, String reforge, boolean recombed, Map<String, Integer> enchants, String... gems) {
		JsonObject data = new JsonObject();
		data.addProperty("id", id);
		if (reforge != null) data.addProperty("modifier", reforge);
		if (recombed) data.addProperty("rarity_upgrades", 1);
		JsonObject books = new JsonObject();
		enchants.forEach(books::addProperty);
		data.add("enchantments", books);
		JsonObject in = new JsonObject();
		for (String gem : gems) in.addProperty(gem + "_0", "PERFECT");
		if (List.of(gems).contains("MINING")) in.addProperty("MINING_0_gem", "TOPAZ");
		data.add("gems", in);
		Gear gear = new Gear();
		for (Upgrades.Upgrade u : ALL.list()) {
			if (!"drill".equals(u.on().slot())) gear.mark(u.id(), -1, NOW);
		}
		for (Owned.Place p : Owned.Place.values()) gear.slot(p.key + ".drill", new Gear.Item(id, data), NOW);
		return gear;
	}

	private static Row goal(Gear gear, String id, int tier, Function<String, ItemPrice> book) {
		Result r = ProgressionList.build(with(gear).book(book).goal(new Goal(id, tier, NOW, 0, false)).build());
		Row row = r.row(id);
		if (row.priced()) assertEquals(row.valued().price(), r.goalPrice(), 1e-3);
		return row;
	}

	@Test
	void aForgedDrillTakesItsUpgradesAlong() {
		step(Map.of("mining_fortune", 30.0 + 15 + 10, "mining_speed", 200.0 + 15 + 20, "pristine", 0.2),
				build(drill("TITANIUM_DRILL_4", "lustrous", true, Map.of(), "AMBER", "JADE", "MINING"), MILLION).row("drill_base"));
		step(Map.of("mining_fortune", 30.0 + 10 + 10, "mining_speed", 200.0 + 10 + 20),
				build(drill("TITANIUM_DRILL_4", "lustrous", false, Map.of(), "AMBER", "JADE", "MINING"), MILLION).row("drill_base"));
		step(Map.of("mining_fortune", 30.0, "mining_speed", 200.0 + 50), build(drill("TITANIUM_DRILL_4", "ambered", false, Map.of()), MILLION).row("drill_base"));
		step(Map.of("mining_fortune", 30.0, "mining_speed", 200.0), build(drill("TITANIUM_DRILL_4", null, false, Map.of()), MILLION).row("drill_base"));
	}

	@Test
	void aJumpPaysEveryForge() {
		Gear loaded = drill("TITANIUM_DRILL_1", "lustrous", false, Map.of());
		Row row = goal(loaded, "drill_base", 3, MILLION);
		double all = 0;
		for (int t = 1; t <= 3; t++) {
			for (Upgrades.Part p : ALL.get("drill_base").tiers().get(t).forge()) {
				if (!p.id().startsWith("TITANIUM_DRILL")) all += p.count() * 1e6;
			}
		}
		assertEquals(all, row.valued().price(), 1e-3);
		assertEquals(all, row.parts().stream().mapToDouble(ProgressionList.PricePart::coins).sum(), 1e-3);
		assertTrue(row.parts().stream().noneMatch(p -> p.id().startsWith("TITANIUM_DRILL")), row.parts().toString());
		assertEquals(1e6, goal(drill("TITANIUM_DRILL_1", null, false, Map.of()), "drill_base", 3, MILLION).valued().price(), 1e-3);
		assertFalse(goal(loaded, "drill_base", 3, id -> id.equals("CORLEONITE") ? null : MILLION.apply(id)).priced());
	}

	@Test
	void aMarkedRecombCountsOnTheDrill() {
		Gear gear = drill("TITANIUM_DRILL_4", "lustrous", false, Map.of(), "JADE");
		gear.mark("drill_recomb", 0, NOW + 1);
		step(Map.of("mining_fortune", 30.0 + 15 + 10, "mining_speed", 200.0 + 15), build(gear, MILLION).row("drill_base"));
	}

	@Test
	void aDrillGoalKeepsItsPrice() {
		double[] price = new double[2];
		for (int tier = 0; tier < 2; tier++) {
			Gear gear = drill("TITANIUM_DRILL_" + (tier + 1), "lustrous", false, Map.of());
			price[tier] = ProgressionList.goalPrice(with(gear).goal(new Goal("drill_base", 3, NOW, 0, false, 0, null)).build());
		}
		assertEquals(price[0], price[1], 1e-3);
	}

	@Test
	void aSecondDrillGoalCostsWhatItsRowSays() {
		Gear gear = OwnedTest.playerGear(NOW);
		gear.mark("drill_recomb", 0, NOW);
		ProgressionList.Input in = with(gear).goal(new Goal("lustrous_drill", 0, NOW, 0, false, -1, null)).build();
		assertEquals(ProgressionList.build(in).row("lustrous_drill").valued().price(), ProgressionList.goalPrice(in), 1e-6);
	}

	@Test
	void theOrderPutsGemsOnTheNewDrill() {
		Set<String> made = Set.of("TITANIUM_DRILL_4", "DIVAN_ALLOY", "FINE_JADE_GEM", "PERFECT_JADE_GEM");
		Function<String, ItemPrice> book = id -> new ItemPrice(null, null, made.contains(id) ? 1_000.0 : 1e14);
		Map<String, Double> jade = new HashMap<>();
		int divans = -1;
		List<ProgressionList.PlanStep> plan = build(drill("TITANIUM_DRILL_4", null, false, Map.of(), "JADE"), book).plan();
		for (int i = 0; i < plan.size(); i++) {
			Row row = plan.get(i).row();
			if (row.id().equals("drill_base")) divans = i;
			if (row.id().equals("drill_jade_2")) jade.putAll(row.valued().step());
		}
		assertTrue(divans >= 0);
		assertEquals(Map.of("mining_fortune", 50.0), jade);
	}

	@Test
	void freeLevelsComeFirst() {
		Result r = build(drill("TITANIUM_DRILL_4", null, false, Map.of()), MILLION);
		for (String id : List.of("drill_efficiency", "drill_fortune")) {
			Row row = r.row(id);
			assertEquals(id.equals("drill_fortune") ? "Fortune III" : "Efficiency V", row.name());
			assertEquals(0, row.valued().price());
			assertTrue(row.parts().isEmpty());
			assertEquals("ENCHANTED_BOOK", row.icon());
			assertTrue(row.valued().parts().stream().allMatch(p -> p.pointPrice() == null));
			assertTrue(r.list().indexOf(row) < 2, row.name());
		}
		assertTrue(r.list().get(0).valued().gain() >= r.list().get(1).valued().gain());
		assertNull(r.list().get(0).sameAs());
		Result cheap = build(drill("TITANIUM_DRILL_4", null, false, Map.of()), id -> new ItemPrice(null, null, id.equals("SIL_EX") ? 1_000.0 : 1e6));
		List<String> order = cheap.plan().stream().map(s -> s.row().name()).toList();
		assertTrue(order.indexOf("Efficiency V") >= 0 && order.indexOf("Efficiency V") < order.indexOf("Efficiency X"), order.toString());
		Result later = build(drill("TITANIUM_DRILL_4", null, false, Map.of("efficiency", 5, "fortune", 3)), MILLION);
		assertEquals("Fortune IV", later.row("drill_fortune").name());
		assertTrue(later.row("drill_efficiency").tier() > 4);
		assertTrue(later.row("drill_efficiency").valued().price() > 0);
		assertEquals("Free", ProgressionText.priceText(0.0).substring(2));
		assertEquals(ProgressionText.NONE, ProgressionText.payback(r.row("drill_fortune").valued()));
	}

	@Test
	void theFirstPolarvoidHasAllTheFortune() {
		assertEquals(Map.of("mining_speed", 10.0, "mining_fortune", 5.0), ALL.get("drill_polarvoid").stats(0, -1));
		assertEquals(Map.of("mining_speed", 50.0, "mining_fortune", 5.0), ALL.get("drill_polarvoid").stats(4, -1));
	}

	@Test
	void rowsKnowTheirHotm() {
		assertEquals(10, ALL.get("relic_of_power").tiers().get(3).hotm());
		assertEquals(0, ALL.get("relic_of_power").tiers().get(2).hotm());
		assertEquals(7, build(drill("TITANIUM_DRILL_4", null, false, Map.of()), MILLION).row("drill_base").hotm());
		assertEquals(10, build(oneStepBelow(), TWO_CHEAP, cold(127)).row("bundle:freezing_spread").hotm());
	}

	@Test
	void theRelicSaysItsGems() {
		assertEquals("with Perfect gems", build(bag(power("POWER_ARTIFACT", false)), MILLION).row("relic_of_power").where());
		assertEquals("Accessory", build(bag(power("POWER_ARTIFACT", false, "TOPAZ", "JADE", "AMBER")), MILLION).row("relic_of_power").where());
	}

	@Test
	void aLevelOnePetIsInNoBundle() {
		Function<String, ItemPrice> prices = id -> id.startsWith("GLACITE_GOLEM;") ? id.contains("+") ? null : new ItemPrice(null, null, 1.0) : TWO_CHEAP.apply(id);
		Row bundle = build(oneStepBelow(), prices, cold(127)).row("bundle:freezing_spread");
		assertNotNull(bundle);
		assertEquals(List.of("pendant_base", "handwarmers_base"), bundle.bundle().stream().map(Row::id).toList());
	}

	private static Gear.Item power(String id, boolean recombed, String... gems) {
		JsonObject in = new JsonObject();
		for (String gem : gems) in.addProperty(gem + "_0", "PERFECT");
		JsonObject data = new JsonObject();
		data.addProperty("id", id);
		data.add("gems", in);
		if (recombed) data.addProperty("rarity_upgrades", 1);
		return new Gear.Item(id, data);
	}

	private static Gear bag(Gear.Item... items) {
		Gear gear = new Gear();
		for (Upgrades.Upgrade u : ALL.list()) {
			if (!u.id().startsWith("relic_")) gear.mark(u.id(), -1, NOW);
		}
		gear.page(Gear.ACCESSORIES, 1, 1, List.of(items), NOW);
		return gear;
	}

	private static void step(Map<String, Double> want, Row row) {
		assertEquals(want.keySet(), row.valued().step().keySet());
		want.forEach((key, x) -> assertEquals(x, row.valued().step().get(key), 1e-9, key));
	}

	@Test
	void anArtifactsGemsComeOffTheRelic() {
		Result r = build(bag(power("POWER_ARTIFACT", false, "TOPAZ")), MILLION);
		assertTrue(r.owned().stream().anyMatch(p -> p.name().equals("Artifact of Power")));
		Row relic = r.row("relic_of_power");
		assertEquals("Relic of Power", relic.name());
		step(Map.of("mining_fortune", 15.0, "mining_speed", 30.0), relic);
		assertEquals(35e6, relic.valued().price(), 1e-3);
		assertEquals(35e6, relic.parts().stream().mapToDouble(ProgressionList.PricePart::coins).sum(), 1e-3);
		step(Map.of("mining_fortune", 10.0), r.row("relic_jade"));
		step(Map.of("mining_speed", 20.0), r.row("relic_amber"));
		assertNull(r.row("relic_topaz"));
	}

	@Test
	void aFullArtifactGainsOnlyTheRarity() {
		Row relic = build(bag(power("POWER_ARTIFACT", false, "TOPAZ", "JADE", "AMBER")), MILLION).row("relic_of_power");
		step(Map.of("mining_fortune", 5.0, "mining_speed", 10.0), relic);
		assertEquals(33e6, relic.valued().price(), 1e-3);
		Row recombed = build(bag(power("POWER_ARTIFACT", true, "TOPAZ", "JADE", "AMBER")), MILLION).row("relic_of_power");
		step(Map.of("mining_fortune", 5.0, "mining_speed", 10.0), recombed);
		Gear marked = new Gear();
		marked.mark("relic_of_power", 2, NOW);
		step(Map.of("mining_fortune", 5.0, "mining_speed", 10.0), build(marked, MILLION).row("relic_of_power"));
	}

	@Test
	void aMarkBeatsAnOlderLookAtTheBag() {
		for (Gear gear : List.of(bag(), bag(power("POWER_RING", false, "JADE")))) {
			gear.mark("relic_of_power", 2, NOW + 1);
			Row relic = build(gear, MILLION).row("relic_of_power");
			step(Map.of("mining_fortune", 5.0, "mining_speed", 10.0), relic);
			assertEquals(33e6, relic.valued().price(), 1e-3);
		}
		Gear seen = bag(power("POWER_ARTIFACT", false, "TOPAZ"));
		seen.mark("relic_of_power", 2, NOW + 1);
		step(Map.of("mining_fortune", 15.0, "mining_speed", 30.0), build(seen, MILLION).row("relic_of_power"));
	}

	private static Row next(Gear gear, String id, String... parts) {
		return build(gear, item -> new ItemPrice(null, null, List.of(parts).contains(item) ? 1.0 : 1e12)).row(id);
	}

	@Test
	void theRecombGoesOnEverySlot() {
		Row ring = next(bag(power("POWER_TALISMAN", true)), "relic_of_power", "FINE_RUBY_GEM", "GEMSTONE_MIXTURE", "PERFECT_JADE_GEM", "PERFECT_AMBER_GEM");
		assertEquals("Ring of Power", ring.name());
		step(Map.of("mining_fortune", 10.0, "mining_speed", 20.0), ring);
		Gear gear = bag(power("POWER_RING", false, "JADE", "AMBER"));
		gear.mark("relic_recomb", 0, NOW + 1);
		Row artifact = next(gear, "relic_of_power", "GEMSTONE_MIXTURE", "PERFECT_TOPAZ_GEM");
		assertEquals("Artifact of Power", artifact.name());
		step(Map.of("mining_fortune", 5.0, "mining_speed", 10.0, "pristine", 1.0), artifact);
	}

	@Test
	void aPowerGoalKeepsWhatWasBoughtOnTheWay() {
		Gear start = bag(power("POWER_ARTIFACT", false, "TOPAZ"));
		List<String> had = PowerGems.had(ALL, Owned.of(ALL, start).all(Owned.Place.SHAFT, NOW), "relic_of_power", 3);
		assertEquals(List.of("relic_topaz"), had);
		assertNull(PowerGems.had(ALL, Map.of(), "titanium_relic", 3));
		Goal goal = new Goal("relic_of_power", 3, NOW, 0, false, 2, had);
		Gear later = bag(power("POWER_ARTIFACT", false, "TOPAZ", "JADE", "AMBER"));
		assertEquals(35e6, goalPrice(start, goal), 1e-3);
		assertEquals(35e6, goalPrice(later, goal), 1e-3);
		assertEquals(33e6, goalPrice(later, new Goal("relic_of_power", 3, NOW, 0, false, -1, null)), 1e-3);
		assertEquals(121e6, goalPrice(later, new Goal("relic_of_power", 3, NOW, 0, false, -1, List.of())), 1e-3);
	}

	private static Double goalPrice(Gear gear, Goal goal) {
		return ProgressionList.goalPrice(with(gear).goal(goal).build());
	}

	@Test
	void onlyTheBestPowerAccessoryCounts() {
		Result r = build(bag(power("POWER_RING", false, "JADE", "AMBER"), power("POWER_RELIC", false, "AMBER")), MILLION);
		assertNull(r.row("relic_of_power"));
		assertNull(r.row("relic_amber"));
		step(Map.of("mining_fortune", 15.0), r.row("relic_jade"));
	}

	@Test
	void theOrderCarriesTheGemsUp() {
		Set<String> power = Set.of("relic_of_power", "relic_jade", "relic_amber", "relic_topaz");
		Function<String, ItemPrice> book = id -> new ItemPrice(null, null, Set.of("FLAWED_RUBY_GEM", "FINE_RUBY_GEM", "GEMSTONE_MIXTURE", "PERFECT_PLATE",
				"GLACITE_AMALGAMATION", "PERFECT_JADE_GEM", "PERFECT_AMBER_GEM", "PERFECT_TOPAZ_GEM").contains(id) ? 1e5 : 1e14);
		for (Gear gear : List.of(bag(), bag(power("POWER_TALISMAN", false)), bag(power("POWER_ARTIFACT", false, "TOPAZ")))) {
			Map<String, Double> total = new HashMap<>();
			double paid = 0;
			for (ProgressionList.PlanStep s : build(gear, book).plan()) {
				if (!power.contains(s.row().id())) continue;
				s.row().valued().step().forEach((key, x) -> total.merge(key, x, Double::sum));
				paid += s.row().valued().price();
			}
			assertEquals(15, total.get("mining_fortune"), 1e-9);
			assertEquals(30, total.get("mining_speed"), 1e-9);
			assertTrue(paid <= (45 + 7 + 33 + 1 + 32 + 3) * 1e5 + 1e-3, "paid " + paid);
		}
	}

	private static Gear.Item relic(boolean recombed, String... gems) {
		List<String> in = new ArrayList<>(List.of("RUBY", "SAPPHIRE", "AMETHYST", "JASPER", "OPAL", "ONYX", "PERIDOT", "CITRINE", "AQUAMARINE"));
		in.addAll(List.of(gems));
		return power("POWER_RELIC", recombed, in.toArray(String[]::new));
	}

	@Test
	void theLastPerfectGemLiftsTheOthers() {
		step(Map.of("mining_fortune", 20.0, "mining_speed", 10.0), build(bag(relic(false, "AMBER", "TOPAZ")), MILLION).row("relic_jade"));
		step(Map.of("mining_fortune", 25.0, "mining_speed", 10.0), build(bag(relic(true, "AMBER", "TOPAZ")), MILLION).row("relic_jade"));
		step(Map.of("mining_fortune", 5.0, "mining_speed", 10.0, "pristine", 1.0), build(bag(relic(false, "AMBER", "JADE")), MILLION).row("relic_topaz"));
		step(Map.of("mining_fortune", 15.0), build(bag(relic(false, "TOPAZ")), MILLION).row("relic_jade"));
		step(Map.of("mining_fortune", 15.0), build(bag(power("POWER_RELIC", false, "AMBER", "TOPAZ")), MILLION).row("relic_jade"));
	}

	@Test
	void theGemsOfTwoRelicsNeverAddUp() {
		Gear gear = bag(power("POWER_RELIC", false, "JADE"), relic(false, "AMBER"));
		step(Map.of("pristine", 1.0), build(gear, MILLION).row("relic_topaz"));
		step(Map.of("mining_fortune", 15.0), build(gear, MILLION).row("relic_jade"));
	}

	@Test
	void gemsMarkedByHandKeepTheOtherNine() {
		Gear gear = bag(relic(false));
		gear.mark("relic_amber", 4, NOW + 1);
		gear.mark("relic_topaz", 4, NOW + 1);
		gear.mark("relic_jade", 3, NOW + 1);
		step(Map.of("mining_fortune", 10.0, "mining_speed", 10.0), build(gear, MILLION).row("relic_jade"));
	}

	@Test
	void theOrderToAFullRelicAddsUp() {
		Map<String, Double> total = new HashMap<>();
		for (ProgressionList.PlanStep s : build(bag(relic(false)), ProgressionListTest::gemPrice).plan()) s.row().valued().step().forEach((key, x) -> total.merge(key, x, Double::sum));
		assertEquals(Map.of("mining_fortune", 25.0, "mining_speed", 50.0, "pristine", 1.0), total);
	}

	@Test
	void aFullRelicMarkedByHandIsStillFull() {
		Gear gear = bag(relic(false, "AMBER", "TOPAZ", "JADE"));
		gear.mark("relic_of_power", 3, NOW + 1);
		ProgressionList.Input in = with(gear).build();
		assertEquals(4, PowerGems.have(ALL, in.shaft(), Map.of(), ALL.get("relic_jade")).rarity());
		assertEquals(3, PowerGems.have(ALL, in.shaft(), Map.of("relic_topaz", Valued.Have.NONE), ALL.get("relic_jade")).rarity());
		assertEquals(2, PowerGems.have(ALL, in.shaft(), Map.of("relic_of_power", new Valued.Have(2)), ALL.get("relic_jade")).rarity());
	}

	@Test
	void theRelicsRecombCounts() {
		Gear gear = nothing();
		for (String id : List.of("relic_of_power", "relic_jade", "relic_amber")) gear.mark(id, ALL.get(id).tiers().size() - 1, NOW);
		Row recomb = build(gear, MILLION).row("relic_recomb");
		assertNotNull(recomb);
		assertTrue(recomb.valued().gain() > 0);
	}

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
			assertTrue(row.valued().gain() >= 0, row.id());
		}
		r.notWorth().forEach(row -> assertTrue(row.valued().gain() < 0, row.id()));
		r.noPrice().forEach(row -> assertFalse(row.priced(), row.id()));
		assertTrue(r.notSeen().isEmpty());
		assertTrue(r.owned().isEmpty());
	}

	@Test
	void rowsAreTheFirstStep() {
		Result r = build(bareDrill(), MILLION);
		assertEquals(4, r.row("drill_base").tier());
		assertEquals(2, r.row("scatha_pet").tier());
		Function<String, ItemPrice> rareFirst = id -> new ItemPrice(null, null, id.startsWith("SCATHA;3") || id.startsWith("SCATHA;4") ? 10_000_000.0 : 1_000_000.0);
		assertEquals("Scatha Pet (Rare)", build(bareDrill(), rareFirst).row("scatha_pet").name());
		assertEquals("Lustrous reforge", r.row("drill_lustrous").name());
		assertEquals("Drill", r.row("drill_lustrous").where());
	}

	@Test
	void anItemTheFileDoesntKnowIsNamed() {
		Gear gear = new Gear();
		JsonObject data = new JsonObject();
		data.addProperty("id", "SOME_OTHER_DRILL");
		gear.slot(Owned.Place.SHAFT.key + ".drill", new Gear.Item("Some Other Drill", data), NOW);
		Upgrades.Upgrade drill = ALL.get("drill_base");
		assertEquals(Owned.Base.UNKNOWN, Owned.check(gear, drill, Owned.Place.SHAFT, NOW).base());
		assertEquals("Some Other Drill", Owned.check(gear, drill, Owned.Place.SHAFT, NOW).inTheWay());
		assertNull(Owned.check(new Gear(), drill, Owned.Place.SHAFT, NOW).inTheWay());
		Map<String, Owned.Base> base = new HashMap<>();
		Map<String, String> other = new HashMap<>();
		for (Upgrades.Upgrade u : ALL.list()) {
			base.put(u.id(), Owned.check(gear, u, Owned.Place.SHAFT, NOW).base());
			String item = Owned.check(gear, u, Owned.Place.SHAFT, NOW).inTheWay();
			if (item != null) other.put(u.id(), item);
		}
		Result r = ProgressionList.build(with(gear).base(base).other(other).build());
		assertNull(r.row("drill_base"));
		ProgressionList.Blocked blocked = r.blocked("drill_base");
		assertNotNull(blocked, r.leftOut().toString());
		assertEquals("Some Other Drill", blocked.item());
		assertEquals(blocked.row(), r.plain("drill_base"));
	}

	@Test
	void aLadderGoalIsPricedFromWhereItStarted() {
		Gear gear = new Gear();
		gear.mark("drill_prismatic", 1, NOW);
		Function<Goal, Double> price = goal -> ProgressionList.goalPrice(with(gear).goal(goal).build());
		Upgrades.Upgrade prismatic = ALL.get("drill_prismatic");
		Map<String, Double> prices = UpgradePrices.of(ALL, MILLION, UpgradePrices.Side.INSTA_BUY).prices();
		Double fromI = ProgressionTest.price(prismatic, 4, new Valued.Have(0), prices);
		Double fromII = ProgressionTest.price(prismatic, 4, new Valued.Have(1), prices);
		assertNotNull(fromI);
		assertEquals(15.0 / 14.0, fromI / fromII, 1e-9);
		assertEquals(fromI, price.apply(new Goal("drill_prismatic", 4, NOW, 0, false, 0, null)), 1e-6);
		assertEquals(ProgressionTest.price(prismatic, 4, Valued.Have.NONE, prices), price.apply(new Goal("drill_prismatic", 4, NOW, 0, false, -1, null)), 1e-6);
		assertEquals(fromII, price.apply(new Goal("drill_prismatic", 4, NOW, 0, false)), 1e-6);
		assertNull(price.apply(new Goal("drill_prismatic", 1, NOW, 0, false, 0, null)));
		assertNull(price.apply(null));
		assertNull(price.apply(new Goal("drill_prismatic", 99, NOW, 0, false, 0, null)));
	}

	@Test
	void assumedRowsGetTheirWhy() {
		Result r = build(bareDrill(), MILLION);
		assertEquals("Assumes you keep its 200 block streak", r.row("drill_flowstate").why());
		assertEquals("Counted from the start of the Mineshaft", ALL.get("cut_loose").assumed());
		assertNull(ALL.get("drill_prismatic").assumed());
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
		for (Chip c : r.chips()) assertFalse(ProgressionList.byStat(r.list(), c).isEmpty(), c.key());
	}

	@Test
	void playerGearFolds() {
		Result r = build(OwnedTest.playerGear(NOW), MILLION);
		assertTrue(r.leftOut().isEmpty(), r.leftOut().toString());
		Row lustrous = row(r, "drill_lustrous");
		assertEquals(Map.of("mining_speed", 75.0, "mining_fortune", 50.0, "fortune_per_cold", -2.0), lustrous.valued().step());
		assertNull(row(r, "glacial_drill"));
		assertNull(plain(r.notSeen(), "glacial_drill"));
		Row second = row(r, "lustrous_drill");
		Map<String, Double> tunnels = Map.of("tunnel:mining_speed", 75.0, "tunnel:mining_fortune", 50.0, "tunnel:fortune_per_cold", -2.0);
		assertEquals(ColdSwap.withShaft(tunnels, ProgressionTest.midPlayer()), second.valued().step());
		assertTrue(second.valued().step().get("shaft:mining_fortune") > 0, "the start of a shaft counts");
		assertTrue(second.why().matches("Assumes you swap drills at \\d+ Cold"), second.why());
		assertEquals(List.of("DIVAN_DRILL", "GLEAMING_CRYSTAL", "RECOMBOBULATOR_3000"), second.parts().stream().map(ProgressionList.PricePart::id).toList());
		assertEquals(3_000_000, second.valued().price(), 1e-6);
		assertNull(row(r, "drill_sunny_lustrous"));
		for (String piece : List.of("divan_helmet", "divan_chestplate", "divan_leggings", "divan_boots")) {
			assertNull(r.row(piece), piece);
			assertNotNull(plain(r.owned(), piece), piece);
		}
		Set<String> seen = new HashSet<>();
		for (Row row : r.list()) assertTrue(seen.add(row.id()), row.id());
		for (Row row : r.notWorth()) assertTrue(seen.add(row.id()), row.id());
		for (Row row : r.noPrice()) assertTrue(seen.add(row.id()), row.id());
		for (Plain p : r.notSeen()) assertTrue(seen.add(p.id()), p.id());
		assertNotNull(plain(r.owned(), "cut_loose"));
		Plain drill = plain(r.owned(), "drill_base");
		assertNotNull(drill);
		assertFalse(drill.marked());
		assertNull(r.row("drill_base"));
	}

	@Test
	void abilityLevelFollowsYourGear() {
		Owned mine = Owned.of(ALL, OwnedTest.playerGear(NOW));
		assertEquals(3, ProgressionList.boostLevel(ALL, mine.all(Owned.Place.SHAFT, NOW)));
		Owned none = Owned.of(ALL, bareDrill());
		assertEquals(2, ProgressionList.boostLevel(ALL, none.all(Owned.Place.SHAFT, NOW)));
		assertEquals(2, ProgressionList.boostLevel(ALL, Map.of()));
		Row cheese = build(bareDrill(), MILLION).row("drill_blue_cheese");
		Valued.StatPart level = cheese.valued().parts().stream().filter(p -> p.stat().equals("msb_level")).findFirst().orElseThrow();
		assertTrue(level.gain() > 0, "ability level adds " + level.gain());
	}

	@Test
	void omelettesAgree() {
		assertNull(row(build(OwnedTest.withModule("goblin_omelette_blue_cheese", NOW), MILLION), "drill_sunny_lustrous"));
		Result cheese = build(twoDrills("goblin_omelette_blue_cheese"), MILLION);
		assertNull(cheese.row("drill_blue_cheese"));
		assertNotNull(plain(cheese.owned(), "drill_blue_cheese"));
		Row sunny = row(cheese, "drill_sunny_lustrous");
		assertTrue(sunny.valued().gain() < 0, "sunny side loses " + sunny.valued().gain());
		assertEquals(-1, part(sunny, "msb_level").points());

		Result side = build(twoDrills("goblin_omelette_sunny_side"), MILLION);
		Row offered = side.row("drill_blue_cheese");
		assertNotNull(offered);
		assertEquals(1, part(offered, "msb_level").points());
		assertTrue(part(offered, "msb_level").gain() > 0);
		assertNull(row(side, "drill_sunny_lustrous"));
		assertNotNull(plain(side.owned(), "drill_sunny_lustrous"));

		Result bare = build(twoDrills(null), MILLION);
		for (String id : List.of("drill_blue_cheese", "drill_sunny_lustrous")) {
			Row r = row(bare, id);
			assertNotNull(r, id);
			assertFalse(r.valued().parts().stream().anyMatch(p -> p.points() < 0), id + " from nothing");
		}

		Gear marked = twoDrills("goblin_omelette_blue_cheese");
		marked.mark("drill_blue_cheese", -1, NOW);
		Result m = build(marked, MILLION);
		assertNotNull(m.row("drill_blue_cheese"));
		assertFalse(row(m, "drill_sunny_lustrous").valued().parts().stream().anyMatch(p -> p.points() < 0));
	}

	private static Gear twoDrills(String module) {
		Gear gear = OwnedTest.withModule(module, NOW);
		gear.mark("glacial_drill", 0, NOW);
		return gear;
	}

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

	@Test
	void booksLookLikeBooks() {
		Result r = build(bareDrill(), MILLION);
		Row flowstate = r.row("drill_flowstate");
		assertEquals("ENCHANTED_BOOK", flowstate.icon());
		assertEquals("Enchanted Book", flowstate.iconName());
		Row prismatic = r.row("drill_prismatic");
		for (int tier = 1; tier < prismatic.upgrade().tiers().size(); tier++) {
			for (ProgressionList.PricePart part : ProgressionList.parts(prismatic.upgrade(), tier, Valued.Have.NONE, input(bareDrill()), Map.of(), false)) {
				assertEquals("Prismatic I", part.name());
				assertEquals("ENCHANTED_BOOK", part.icon());
				assertEquals("Enchanted Book", part.iconName());
			}
		}
		Upgrades.Upgrade lapidary = ALL.get("drill_lapidary");
		assertEquals("Lapidary III", ProgressionList.bookName(lapidary, "ENCHANTMENT_LAPIDARY_3"));
	}

	@Test
	void aSwappedPetItemIsSold() {
		Upgrades.Upgrade scatha = ALL.get("scatha_pet_item");
		List<ProgressionList.PricePart> parts = ProgressionList.parts(scatha, 1, new Valued.Have(0), input(nothing()), Map.of(), false);
		assertEquals(2, parts.size());
		ProgressionList.PricePart sold = parts.get(1);
		assertEquals("PET_ITEM_QUICK_CLAW", sold.id());
		assertTrue(sold.name().startsWith("Sell "));
		assertEquals(-1_000_000.0, sold.coins(), 1e-9);
		Map<String, Double> prices = input(nothing()).prices().prices();
		assertEquals(ProgressionTest.price(scatha, 1, new Valued.Have(0), prices), parts.stream().mapToDouble(ProgressionList.PricePart::coins).sum(), 1e-6);
		assertEquals(List.of(), ProgressionList.parts(scatha, 1, Valued.Have.NONE, input(nothing()), Map.of(), false));
	}

	@Test
	void aPetRowWithAnotherPetOutGetsANote() {
		Upgrades.Upgrade scatha = ALL.get("scatha_pet");
		assertEquals("tunnels", scatha.on().pet().out());
		assertNull(ALL.get("mammoth_pet").on().pet().out());
		Gear gear = new Gear();
		assertNull(RowsBuild.otherPet(gear, scatha, NOW));
		gear.activePet("shaft", "Glacite Golem", 100, NOW);
		assertNull(RowsBuild.otherPet(gear, scatha, NOW));
		gear.activePet("tunnels", "Scatha", 100, NOW);
		assertNull(RowsBuild.otherPet(gear, scatha, NOW));
		gear.activePet("tunnels", "Glacite Golem", 100, NOW);
		assertEquals("Glacite Golem", RowsBuild.otherPet(gear, scatha, NOW));
		assertNull(RowsBuild.otherPet(gear, ALL.get("mammoth_pet"), NOW));
		assertNull(RowsBuild.otherPet(gear, ALL.get("scatha_pet_item"), NOW));

		gear.mark("scatha_pet", -1, NOW);
		Function<Map<String, String>, Result> noting = pets -> ProgressionList.build(with(gear).pets(pets).build());
		Row plain = row(noting.apply(Map.of()), "scatha_pet");
		Row noted = row(noting.apply(Map.of("scatha_pet", "Glacite Golem")), "scatha_pet");
		assertNull(plain.why(), plain.name());
		assertEquals("Counted from no pet, yours is a Glacite Golem", noted.why());
		assertEquals(plain.valued().gain(), noted.valued().gain());
	}

	@Test
	void notSeenRowsSayWhatTheyAre() {
		Result r = build(OwnedTest.playerGear(NOW), MILLION);
		for (Plain p : r.notSeen()) {
			assertFalse(p.name().equals(p.upgrade().group()), p.id());
			assertNotNull(p.iconName(), p.id());
		}
		assertNull(plain(r.notSeen(), "frozen_skin"));
		Result fresh = build(new Gear(), MILLION);
		assertNotNull(plain(fresh.notSeen(), "divan_helmet_topaz"));
		assertTrue(row(fresh, "divan_helmet").unseen());
		assertTrue(fresh.plan().isEmpty());
		assertFalse(row(build(nothing(), MILLION), "divan_helmet").unseen());
	}

	@Test
	void typedLevelMovesTheRow() {
		Gear gear = OwnedTest.playerGear(NOW);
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
		Row wisp = row(r, "wisp");
		assertNotNull(wisp);
		assertEquals("Will-o'-wisp", wisp.name());
		assertEquals("Deployable", wisp.where());
		Result helmet = build(nothing(), MILLION);
		assertEquals("with a Perfect Topaz", helmet.row("divan_helmet").where());
		assertEquals("", plain(build(OwnedTest.playerGear(NOW), MILLION).owned(), "divan_helmet").where());
	}

	private static Plain plain(List<Plain> list, String id) {
		return list.stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
	}

	@Test
	void pricesFollowTheSetting() {
		Function<String, ItemPrice> book = id -> switch (id) {
			case "PERFECT_TOPAZ_GEM" -> new ItemPrice(16_000_000.0, 17_000_000.0, null);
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

	@Test
	void formats() {
		assertEquals("2.3M", ProgressionText.two(2_300_000));
		assertEquals("1M", ProgressionText.two(997_000));
		assertEquals("990k", ProgressionText.two(994_000));
		assertEquals("1.2B", ProgressionText.two(1_234_000_000));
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
		assertEquals("1,000h", ProgressionText.hours(997));
		assertEquals("1,200h", ProgressionText.hours(1200));
		assertEquals("5,200h", ProgressionText.hours(5234));
		assertEquals("120,000h", ProgressionText.hours(123_456));
		assertEquals("8.3M", ProgressionText.each(8_300_000));
		assertEquals("59k", ProgressionText.each(59_000));
		assertEquals("§a+1.3M", ProgressionText.gain(1_300_000));
		assertEquals("§c-190k", ProgressionText.gain(-190_000));
		assertEquals("§5+2 Pristine", ProgressionText.stat("pristine", 2));
		assertEquals("§a-4% Ability cooldown", ProgressionText.stat("cooldown_reduction", 4));
		Valued none = new Valued(1000, null, null, null, Map.of(), List.of(), Map.of());
		assertEquals(ProgressionText.NONE, ProgressionText.payback(none));
		assertEquals(ProgressionText.NONE, ProgressionText.priceText(null));
	}

	@Test
	void partNamesWithoutTheItemList() {
		Function<String, String> none = id -> null;
		assertEquals("Prismatic I", ProgressionList.partName(none, "ENCHANTMENT_PRISMATIC_1"));
		assertEquals("Goblin Omelette Blue Cheese", ProgressionList.partName(none, "GOBLIN_OMELETTE_BLUE_CHEESE"));
		assertEquals("Blue Cheese Goblin Omelette", ProgressionList.partName(id -> "Blue Cheese Goblin Omelette", "GOBLIN_OMELETTE_BLUE_CHEESE"));
	}

	@Test
	void goalRowShowsTheGoalTier() {
		Result free = build(bareDrill(), MILLION);
		Row lapidary = free.row("drill_lapidary");
		int top = lapidary.upgrade().tiers().size() - 1;
		int goalTier = lapidary.tier() == top ? 0 : top;
		Map<String, Owned.Base> base = new HashMap<>();
		for (Upgrades.Upgrade u : ALL.list()) base.put(u.id(), Owned.Base.OK);
		UpgradePrices prices = UpgradePrices.of(ALL, MILLION, UpgradePrices.Side.INSTA_BUY);
		ProgressionList.Input in = with(bareDrill()).base(base).goal(new Goal("drill_lapidary", goalTier, NOW, 0, false)).build();
		Row pinned = ProgressionList.build(in).row("drill_lapidary");
		assertEquals(goalTier, pinned.tier());
		assertEquals(ProgressionTest.price(lapidary.upgrade(), goalTier, Valued.Have.NONE, prices.prices()), pinned.valued().price());
	}

	@Test
	void aFullRelicCostsItsOtherNineGemsToo() {
		String[] all = PowerGems.SLOTS.stream().map(slot -> slot.substring(0, slot.indexOf('_'))).toArray(String[]::new);
		Result three = build(bag(power("POWER_RELIC", false, "TOPAZ", "JADE", "AMBER")), MILLION);
		Result full = build(bag(power("POWER_RELIC", false, all)), MILLION);
		assertEquals(three.worth().coins() + 9e6, full.worth().coins(), 1e-3);
		assertEquals(three.worth().uncounted(), full.worth().uncounted());
		Result noOpal = build(bag(power("POWER_RELIC", false, all)), id -> id.equals("PERFECT_OPAL_GEM") ? null : MILLION.apply(id));
		assertEquals(full.worth().uncounted() + 1, noOpal.worth().uncounted());
	}
}
