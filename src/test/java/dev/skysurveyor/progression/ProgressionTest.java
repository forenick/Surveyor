package dev.skysurveyor.progression;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.ColdModel;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.progression.Upgrades.Part;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.progression.Valued.Have;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionTest {
	private static final GameData DATA = GameData.defaults();
	private static final Upgrades UPGRADES = Upgrades.defaults();
	private static final Upgrades.Game GAME = UPGRADES.game();
	private static final Map<String, Double> PRICES = Map.ofEntries(Map.entry("JASP", 3_180_000 / 80.0), Map.entry("ONYX", 38_400.0),
			Map.entry("PERI", 38_400.0), Map.entry("CITR", 38_400.0), Map.entry("AQUA", 38_400.0), Map.entry("TOPA", 32_000.0),
			Map.entry("AMBE", 2_220_000 / 80.0), Map.entry("SAPP", 2_150_000 / 80.0), Map.entry("AMET", 2_120_000 / 80.0),
			Map.entry("JADE", 25_600.0), Map.entry("OPAL", 25_600.0), Map.entry("RUBY", 1_700_000 / 80.0));
	static final Map<String, Double> BAZAAR = Map.of("ENCHANTMENT_LAPIDARY_5", 1365547.8, "ENCHANTMENT_PRISTINE_1", 1840999.1, "PERFECT_TOPAZ_GEM",
			17070691.4, "RECOMBOBULATOR_3000", 10399999.7, "GLEAMING_CRYSTAL", 65999998.6, "FRIGID_HUSK", 12017077.8, "ENCHANTMENT_ULTIMATE_FLOWSTATE_3",
			84995.2, "POLARVOID_BOOK", 3847499.8);

	static YourNumbers mid() {
		Map<NumberId, Double> v = new EnumMap<>(NumberId.class);
		v.put(NumberId.FREEZE, 640.0);
		v.put(NumberId.SETUP, 95.0);
		v.put(NumberId.EFFICIENCY, 0.58);
		v.put(NumberId.BOOST, 0.125);
		v.put(NumberId.SPREAD, 0.08);
		v.put(NumberId.GEMS_PER_BLOCK, 78.0);
		v.put(NumberId.FLAWED, 0.105);
		v.put(NumberId.TICKS_4000, 14.6);
		v.put(NumberId.TICKS_3500, 12.8);
		v.put(NumberId.TICKS_3000, 10.9);
		v.put(NumberId.TICKS_2500, 9.1);
		v.put(NumberId.BOOST_TICKS, 4.9);
		v.put(NumberId.EXTRA_CORPSE, 0.22);
		v.put(NumberId.LAPIS_SHARE, 0.5);
		v.put(NumberId.SPAWN_GEM, 0.32);
		v.put(NumberId.OTHER, 52_000.0);
		v.put(NumberId.COINS_PER_SPAWN, 610_000.0);
		v.put(NumberId.LAPIS_LOOT, 180_000.0);
		v.put(NumberId.SPAWN, 128.0);
		v.put(NumberId.NOT_MINING, 31.0);
		v.put(NumberId.BACK_MINED, 74.0);
		return numbers(v, Map.of());
	}

	static StatMap.Context midContext() {
		return GAME.start().withBoost(2, 560);
	}

	static Double price(Upgrades.Upgrade upgrade, int tier, Have have, Map<String, Double> prices) {
		return Valued.price(upgrade, tier, have, prices, Map.of(), false);
	}

	static Valued.Player midPlayer() {
		return midPlayer(Rules.State.NONE);
	}

	static Valued.Player midPlayer(Rules.State rules) {
		return new Valued.Player(mid(), midContext(), PRICES, GAME, DATA, rules);
	}

	static Valued.Player r19Player() {
		return r19Player(Rules.State.NONE);
	}

	static Valued.Player r19Player(Rules.State rules) {
		return new Valued.Player(r19(), r19Context(), R19_PRICES, GAME, DATA, rules);
	}

	static YourNumbers r19() {
		Map<NumberId, Double> v = new EnumMap<>(NumberId.class);
		v.put(NumberId.FREEZE, 763.3333333333334);
		v.put(NumberId.SETUP, 0.0);
		v.put(NumberId.EFFICIENCY, 0.5579399141630901);
		v.put(NumberId.BOOST, 0.22);
		v.put(NumberId.SPREAD, 0.165);
		v.put(NumberId.GEMS_PER_BLOCK, 107.6);
		v.put(NumberId.FLAWED, 0.153);
		v.put(NumberId.TICKS_4000, 11.0);
		v.put(NumberId.TICKS_3500, 10.0);
		v.put(NumberId.TICKS_3000, 8.0);
		v.put(NumberId.TICKS_2500, 7.0);
		v.put(NumberId.BOOST_TICKS, 4.0);
		v.put(NumberId.EXTRA_CORPSE, 0.37);
		v.put(NumberId.LAPIS_SHARE, 0.46445993031358884);
		v.put(NumberId.SPAWN_GEM, 0.3125);
		v.put(NumberId.OTHER, 68_000.0);
		v.put(NumberId.COINS_PER_SPAWN, 1448471.5390186522);
		v.put(NumberId.LAPIS_LOOT, 184_000.0);
		v.put(NumberId.SPAWN, 103.61782606668554);
		v.put(NumberId.NOT_MINING, 27.9);
		v.put(NumberId.BACK_MINED, 82.9);
		Map<String, double[]> lay = new LinkedHashMap<>();
		double e = 0.5579399141630901;
		lay.put("JASP_1", new double[] {e, 0.5, 1864});
		lay.put("JASP_C", new double[] {e, 0.5, 1063});
		lay.put("ONYX_1", new double[] {e, 0.25, 1261});
		lay.put("ONYX_2", new double[] {e, 0.25, 1069});
		lay.put("ONYX_C", new double[] {e, 0.5, 1063});
		lay.put("PERI_1", new double[] {e, 0.25, 1479});
		lay.put("PERI_2", new double[] {e, 0.25, 1394});
		lay.put("PERI_C", new double[] {e, 0.5, 1063});
		lay.put("CITR_1", new double[] {e, 0.25, 775});
		lay.put("CITR_2", new double[] {e, 0.25, 556});
		lay.put("CITR_C", new double[] {e, 0.5, 1063});
		lay.put("AQUA_1", new double[] {e, 0.25, 1657});
		lay.put("AQUA_2", new double[] {e, 0.25, 1107});
		lay.put("AQUA_C", new double[] {e, 0.5, 1063});
		lay.put("TOPA_1", new double[] {e, 1.0, 1937});
		lay.put("AMBE_1", new double[] {e, 1.0, 1072});
		lay.put("SAPP_1", new double[] {e, 1.0, 1256});
		lay.put("AMET_1", new double[] {e, 1.0, 1186});
		lay.put("JADE_1", new double[] {e, 1.0, 1628});
		lay.put("OPAL_1", new double[] {e, 0.5, 1579});
		lay.put("OPAL_C", new double[] {e, 0.5, 1063});
		lay.put("RUBY_1", new double[] {e, 0.25, 1848});
		lay.put("RUBY_2", new double[] {e, 0.25, 1559});
		lay.put("RUBY_C", new double[] {e, 0.5, 1063});
		return numbers(v, lay);
	}

	static final Map<String, Double> R19_PRICES = Map.ofEntries(Map.entry("JASP", 38400.0), Map.entry("ONYX", 38400.0), Map.entry("PERI", 38400.0),
			Map.entry("CITR", 38400.0), Map.entry("AQUA", 38400.0), Map.entry("TOPA", 32000.0), Map.entry("AMBE", 31592.877410937497),
			Map.entry("SAPP", 29363.197959374997), Map.entry("AMET", 26660.9528609375), Map.entry("JADE", 27579.6944171875), Map.entry("OPAL", 25600.0),
			Map.entry("RUBY", 22421.5364515625));

	static StatMap.Context r19Context() {
		return GAME.start().withTunnel(41.2, 4.7, 88.0, 0.8013614794008252, 10714.285714285714, 0.19863852059917475, 3.0550458715596327);
	}

	static YourNumbers numbers(Map<NumberId, Double> values, Map<String, double[]> layouts) {
		Map<NumberId, Num> nums = new EnumMap<>(NumberId.class);
		values.forEach((id, value) -> nums.put(id, new Num(value, Source.TRACKED, value, 5, "shafts")));
		nums.put(NumberId.CLOSE_CALL, new Num(1_000_000, Source.START, null, 0, null));
		nums.put(NumberId.KEY_CLOSE_CALL, new Num(300_000, Source.START, null, 0, null));
		nums.put(NumberId.KEY_LOOT, new Num(0, Source.START, null, 0, null));
		nums.put(NumberId.EXTRA_ROLL, new Num(0, Source.START, null, 0, null));
		nums.put(NumberId.STEP_CLOSE, new Num(1, Source.START, null, 0, null));
		nums.put(NumberId.STEP_MOVES, new Num(1, Source.START, null, 0, null));
		nums.put(NumberId.PRISTINE_PER_CORPSE, new Num(1, Source.START, null, 0, null));
		nums.put(NumberId.CAMPFIRE, new Num(ColdModel.campfireSeconds(values.get(NumberId.FREEZE), 1), Source.CALCULATED, null, 0, null));
		Map<String, LayoutNum> lay = new LinkedHashMap<>();
		layouts.forEach((id, t) -> lay.put(id, new LayoutNum(new Num(t[0], Source.TRACKED, t[0], 5, "shafts"), new Num(t[2], Source.TRACKED, t[2], 3, "shafts"),
				t[1], 5, 10, null)));
		return new YourNumbers(nums, "PERI", YourNumbers.PerState.NONE).withLayouts(lay);
	}

	private static Map<String, Double> stats(Object... kv) {
		Map<String, Double> out = new LinkedHashMap<>();
		for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
		return out;
	}

	static Map<String, Map<String, Double>> prototypeUpgrades() {
		Map<String, Map<String, Double>> u = new LinkedHashMap<>();
		u.put("drill_blue_cheese", stats("mining_speed", 65, "mining_fortune", 5, "gemstone_fortune", 4, "pristine", 0.1, "cold_resistance", 0.4, "msb_level", 1,
				"shaft:gemstone_spread", 0.1, "shaft:mining_fortune", 4, "shaft:mining_speed", 4, "tunnel:shaft_chance", 0.75, "tunnel:extra_corpse_chance", 0.5));
		u.put("drill_prismatic_5", stats("pristine", 1.0));
		u.put("drill_lapidary_5", stats("gemstone_fortune", 30, "gem_speed", 60));
		u.put("divan_helmet_topaz", stats("pristine", 2.0));
		u.put("divan_helmet_recomb", stats("mining_fortune", 5, "mining_speed", 15 + 17 + 17));
		u.put("drill_lustrous", stats("mining_speed", 60, "mining_fortune", 60));
		u.put("glacial_2nd", stats("shaft:mining_fortune", 20 - 60, "shaft:fortune_per_cold", 1.7, "shaft:mining_speed", -60, "tunnel:mining_fortune", 20 - 60,
				"tunnel:fortune_per_cold", 1.7, "tunnel:mining_speed", -60));
		u.put("drill_flowstate_3", stats("mining_speed", 400));
		u.put("fuel_tank_perfect", stats("cooldown_reduction", 100 * (1 - 0.90 / 0.94)));
		u.put("helmet_ice_cold_5", stats("cold_resistance", 2));
		u.put("attr_freezing_spread", stats("shaft:gemstone_spread", 0.4 * 110 / 20));
		u.put("drill_polarvoid", stats("mining_speed", 50, "mining_fortune", 5));
		u.put("mammoth", stats("shaft:cold_saved", 6));
		return u;
	}

	@Test
	void aSoonerPortalAlsoMeansFewerGems() {
		YourNumbers now = r19();
		YourNumbers luckier = StatMap.apply(now, Map.of("shaft_chance", 15.0), r19Context(), GAME, DATA);
		double fewerBlocks = luckier.get(NumberId.SPAWN) / now.get(NumberId.SPAWN);
		assertTrue(fewerBlocks < 1);
		assertEquals(now.get(NumberId.COINS_PER_SPAWN) * fewerBlocks, luckier.get(NumberId.COINS_PER_SPAWN), 1e-6);
		YourNumbers faster = StatMap.apply(now, Map.of("mining_speed", 100.0), r19Context(), GAME, DATA);
		assertTrue(faster.get(NumberId.SPAWN) < now.get(NumberId.SPAWN));
		assertEquals(now.get(NumberId.COINS_PER_SPAWN), faster.get(NumberId.COINS_PER_SPAWN), 1e-6);
	}

	@Test
	void aNegativeGain() {
		Valued v = Valued.of(midPlayer(), prototypeUpgrades().get("glacial_2nd"), BAZAAR.get("FRIGID_HUSK"));
		assertTrue(v.gain() < 0);
		assertNull(v.payback());
		assertTrue(v.perMillion() < 0);
		Map<String, Valued.StatPart> parts = new HashMap<>();
		for (Valued.StatPart p : v.parts()) parts.put(p.stat(), p);
		assertNull(parts.get("mining_fortune").pointPrice());
		assertNull(parts.get("mining_speed").pointPrice());
		assertEquals(12017077.8 / 1.7, parts.get("fortune_per_cold").pointPrice(), 1e-3);
		assertEquals(-40, parts.get("mining_fortune").points());
	}

	@Test
	void upgradesJsonLoads() {
		assertEquals(108, UPGRADES.list().size());
		assertEquals("lustrous", UPGRADES.get("glacial_drill").on().main());
		assertEquals("glacial", UPGRADES.get("lustrous_drill").on().main());
		assertEquals("lustrous", UPGRADES.get("lustrous_drill").on().without());
		assertEquals(List.of("glacial_drill"), UPGRADES.get("drill_sunny_lustrous").requires());
		assertEquals(25, UPGRADES.leftOut().size());
		assertEquals(1, UPGRADES.rules().size());
		assertEquals(5, UPGRADES.uses().size());
		for (Upgrade u : UPGRADES.list()) {
			for (String id : u.requires()) assertNotNull(UPGRADES.get(id), u.id() + " needs " + id);
			for (Upgrades.Tier t : u.tiers()) {
				t.comesWith().forEach((id, tier) -> assertTrue(tier < UPGRADES.get(id).tiers().size(), id));
				if (t.forge().isEmpty() || t.comesWith().isEmpty()) continue;
				List<String> forge = t.forge().stream().map(Upgrades.Part::id).toList();
				t.comesWith().forEach((id, tier) -> assertTrue(forge.contains(UPGRADES.get(id).tiers().get(tier).buy().getFirst().id()), u.id() + " w/o " + id));
			}
		}
		for (Upgrades.Tier t : UPGRADES.get("relic_of_power").tiers()) assertTrue(t.buy().isEmpty(), "not for sale, its gems alone arent one");
		assertNull(UPGRADES.get("buff_corpse_cake"));
		assertTrue(UPGRADES.leftOut().stream().anyMatch(l -> l.id().equals("buff_god_potion")));
		assertEquals("TOPAZ_0", UPGRADES.get("divan_helmet_topaz").on().gem().slot());
		assertEquals(List.of("DIVAN_HELMET"), UPGRADES.get("helmet_ice_cold").on().items());
		assertFalse(UPGRADES.get("frozen_skin").tiers().getFirst().buy().isEmpty(), "ice essence price from stat_cold_resistance");
		assertNull(UPGRADES.get("gemstone_grahams").on().path(), "grahams: typed, no path");
		for (Upgrade u : UPGRADES.list()) {
			assertFalse(u.tiers().isEmpty(), u.id());
			assertNotNull(u.source(), u.id());
			assertTrue(List.of("WIKI", "KOKITO", "GUIDE", "THREAD", "GUESS", "MEMORY", "MEASURED").contains(u.source()), u.id());
			for (Upgrades.Tier t : u.tiers()) {
				t.stats().keySet().forEach(k -> assertTrue(Upgrades.knownStat(k), u.id() + " " + k));
				if (t.byRarity() != null) t.byRarity().forEach(r -> r.keySet().forEach(k -> assertTrue(Upgrades.knownStat(k), u.id() + " " + k)));
			}
			for (String id : u.boosts()) assertNotNull(UPGRADES.get(id), u.id() + " boosts " + id);
		}
		assertEquals(4.0, GAME.baseDrops());
		assertEquals(2000.0, GAME.pityFull());
		assertEquals(4.0, GAME.boostX(3));
		assertEquals(15.0, GAME.boostSeconds(2));
		assertEquals(4.7, GAME.start().coldTunnel());
		assertEquals(3, GAME.start().boostLevel());
		String bad = "{\"numbers\": {}, \"upgrades\": [], \"new_thing\": 1}";
		try {
			Upgrades.parse(bad);
			throw new AssertionError("loaded a file w/ an unknown key");
		} catch (IllegalArgumentException expected) {
		}
	}

	@Test
	void stepsFromTheFile() {
		Map<String, Map<String, Double>> proto = prototypeUpgrades();
		assertEquals(proto.get("drill_lapidary_5"), step("drill_lapidary", 4, Map.of("drill_lapidary", new Have(1))));
		assertEquals(proto.get("drill_prismatic_5"), step("drill_prismatic", 4, Map.of("drill_prismatic", new Have(2))));
		assertEquals(proto.get("drill_flowstate_3"), step("drill_flowstate", 2, Map.of("drill_flowstate", new Have(0))));
		assertEquals(proto.get("drill_polarvoid"), step("drill_polarvoid", 4, Map.of()));
		assertEquals(proto.get("drill_lustrous"), step("drill_lustrous", 0, Map.of("drill_lustrous", new Have(-1, 2, true, null))));
		assertEquals(proto.get("drill_blue_cheese"), step("drill_blue_cheese", 0, Map.of()));
		assertEquals(proto.get("mammoth"), step("mammoth_pet", 0, Map.of()));
		Map<String, Double> tank = Valued.step(UPGRADES, UPGRADES.get("ability_fuel_tank"), 3, i -> new Have(2));
		assertEquals(proto.get("fuel_tank_perfect").get("cooldown_reduction"), tank.get("cooldown_reduction"), 1e-12);
		Map<String, Double> recomb = step("divan_helmet_recomb", 0,
				Map.of("divan_helmet_jaded", new Have(0), "divan_helmet_amber_0", new Have(3), "divan_helmet_amber_1", new Have(3)));
		assertEquals(proto.get("divan_helmet_recomb"), recomb);
		assertEquals(Map.of("shaft:mining_fortune", -40.0, "shaft:fortune_per_cold", 1.7, "shaft:mining_speed", -60.0),
				step("glacial_drill", 0, Map.of("glacial_drill", new Have(-1, 2, true, null))));
		assertTrue(UPGRADES.get("drill_lapidary").tiers().get(4).stats().containsKey("gem_speed"));
	}

	private static Map<String, Double> step(String id, int tier, Map<String, Have> have) {
		Map<String, Double> out = new LinkedHashMap<>();
		Valued.step(UPGRADES, UPGRADES.get(id), tier, i -> have.getOrDefault(i, Have.NONE)).forEach((k, x) -> out.put(k, round(x)));
		return out;
	}

	private static double round(double x) {
		return Math.round(x * 1e9) / 1e9;
	}

	@Test
	void pricesFromTheFile() {
		Upgrade prismatic = UPGRADES.get("drill_prismatic");
		assertEquals(12 * 1840999.1, price(prismatic, 4, new Have(2), BAZAAR), 1e-3);
		assertEquals(16 * 1840999.1, price(prismatic, 4, Have.NONE, BAZAAR), 1e-3);
		assertEquals(1365547.8, price(UPGRADES.get("drill_lapidary"), 4, new Have(1), BAZAAR));
		assertEquals(5 * 3847499.8, price(UPGRADES.get("drill_polarvoid"), 4, Have.NONE, BAZAAR), 1e-3);
		assertNull(price(UPGRADES.get("drill_blue_cheese"), 0, Have.NONE, BAZAAR));
		Upgrade cheese = UPGRADES.get("drill_blue_cheese");
		Map<String, Double> prices = Map.of("GOBLIN_OMELETTE_BLUE_CHEESE", 237_000_000.0, "GOBLIN_OMELETTE", 1_100_000.0, "GOBLIN_EGG_BLUE", 2_167_708.0,
				"FLAWLESS_SAPPHIRE_GEM", 2_500_000.0);
		assertEquals(1_100_000 + 96 * 2_167_708.0 + 2_500_000, price(cheese, 0, Have.NONE, prices), 1e-3);
		Upgrade engine = UPGRADES.get("drill_engine");
		int top = engine.tiers().size() - 1;
		assertTrue(engine.tiers().get(top).forge().stream().anyMatch(p -> p.id().equals(engine.tiers().get(top - 1).items().getFirst())));
		Upgrade slot = UPGRADES.get("divan_helmet_amber_0");
		Map<String, Double> gems = Map.of("PERFECT_AMBER_GEM", 10_000_000.0, "GEMSTONE_CHAMBER", 5_000_000.0);
		assertEquals(10_000_000.0, price(slot, 4, new Have(-1, -1, true, null), gems));
		assertEquals(15_000_000.0, price(slot, 4, Have.NONE, gems));
		assertEquals(500 * 2.0 + 1000 * 2.0, price(UPGRADES.get("cut_loose"), 1, Have.NONE, Map.of("ESSENCE_FOSSIL", 2.0)), 1e-9);
		Upgrade ice = UPGRADES.get("helmet_ice_cold");
		Map<String, Double> books = Map.of("ENCHANTMENT_ICE_COLD_1", 3e6, "ENCHANTMENT_ICE_COLD_2", 7e6, "ENCHANTMENT_ICE_COLD_3", 20e6,
				"ENCHANTMENT_ICE_COLD_4", 30e6, "ENCHANTMENT_ICE_COLD_5", 83e6);
		assertEquals(48e6, price(ice, 4, Have.NONE, books), 1e-3);
		assertEquals(List.of(new Part(Part.Kind.BAZAAR, "ENCHANTMENT_ICE_COLD_1", 16, null, null)), Valued.bill(ice, 4, Have.NONE, books, Map.of(), false));
		assertEquals(24e6, price(ice, 4, new Have(3), books), 1e-3);
		assertEquals(9e6, price(ice, 2, new Have(0), books), 1e-3);
		assertEquals(40e6, price(ice, 4, Have.NONE, Map.of("ENCHANTMENT_ICE_COLD_1", 3e6, "ENCHANTMENT_ICE_COLD_5", 40e6)), 1e-3);
		assertEquals(48e6, price(ice, 4, Have.NONE, Map.of("ENCHANTMENT_ICE_COLD_1", 3e6)), 1e-3);
		Upgrade scatha = UPGRADES.get("scatha_pet_item");
		Map<String, Double> items = Map.of("HEPHAESTUS_RELIC", 99_000_000.0, "PET_ITEM_QUICK_CLAW", 73_000_000.0);
		assertEquals(26_000_000.0, price(scatha, 1, new Have(0), items), 1e-3);
		assertEquals(99_000_000.0, price(scatha, 1, Have.NONE, items), 1e-3);
		assertEquals(99_000_000.0, price(scatha, 1, new Have(0), Map.of("HEPHAESTUS_RELIC", 99_000_000.0)), 1e-3);
		assertEquals(0.0, price(scatha, 1, new Have(0), Map.of("HEPHAESTUS_RELIC", 1.0, "PET_ITEM_QUICK_CLAW", 5.0)), 1e-9);
	}

	@Test
	void muchLessSpeedAlsoSlowsABoostAtTheCap() {
		YourNumbers now = r19();
		assertEquals(4, now.get(NumberId.BOOST_TICKS));
		YourNumbers little = StatMap.apply(now, Map.of("mining_speed", -100.0), r19Context(), GAME, DATA);
		assertEquals(4, little.get(NumberId.BOOST_TICKS));
		YourNumbers much = StatMap.apply(now, Map.of("mining_speed", -5000.0), r19Context(), GAME, DATA);
		double stat = 120_000 / 11.0 - r19Context().boostGemSpeed() - 5000;
		assertEquals(120_000 / (stat * GAME.boostX(3) + r19Context().boostGemSpeed()), much.get(NumberId.BOOST_TICKS), 1e-9);
		YourNumbers weaker = StatMap.apply(now, Map.of("mining_speed", -4000.0, "msb_level", -1.0), r19Context(), GAME, DATA);
		assertEquals(120_000 / ((stat + 1000) * GAME.boostX(2) + r19Context().boostGemSpeed()), weaker.get(NumberId.BOOST_TICKS), 1e-9);
	}

	@Test
	void aWeakerBoostWithLessGemSpeedIsTheSameInOneOrTwoSteps() {
		Valued.Player p = new Valued.Player(r19(), r19Context(), R19_PRICES, GAME, DATA, Rules.State.NONE);
		Map<String, Double> gems = Map.of("mining_speed", -5000.0, "gem_speed", -600.0);
		Map<String, Double> level = Map.of("msb_level", -1.0);
		Map<String, Double> both = new HashMap<>(gems);
		both.putAll(level);
		double left = r19Context().boostGemSpeed() - 600;
		double stat = 120_000 / 11.0 - r19Context().boostGemSpeed() - 5000;
		double ticks = 120_000 / (stat * GAME.boostX(2) + left);
		assertEquals(ticks, p.with(both).get(NumberId.BOOST_TICKS), 1e-9);
		assertEquals(ticks, p.after(gems).with(level).get(NumberId.BOOST_TICKS), 1e-9);
	}

	@Test
	void shaftSpeedLeavesTheSpawnTimeAlone() {
		Map<String, Double> cooldown = Map.of("cooldown_reduction", -10.0);
		double spawn = StatMap.apply(r19(), cooldown, r19Context(), GAME, DATA).get(NumberId.SPAWN);
		YourNumbers both = StatMap.apply(r19(), Map.of("cooldown_reduction", -10.0, "shaft:mining_speed", -3000.0), r19Context(), GAME, DATA);
		assertEquals(spawn, both.get(NumberId.SPAWN), 1e-9);
	}

	@Test
	void sharesNeverGoUnderZero() {
		YourNumbers less = StatMap.apply(r19(), Map.of("gemstone_spread", -40.0, "pristine", -20.0), r19Context(), GAME, DATA);
		assertEquals(0, less.get(NumberId.SPREAD));
		assertEquals(0, less.get(NumberId.FLAWED));
	}

	@Test
	void fortuneTakenOffInStepsAddsUp() {
		Valued.Player p = new Valued.Player(mid(), GAME.start().withTunnel(null, 0, 50.0, null, null, null, null), PRICES, GAME, DATA, Rules.State.NONE);
		Map<String, Double> one = Map.of("tunnel:mining_fortune", -50.0);
		double steps = p.after(one).after(one).numbers().get(NumberId.COINS_PER_SPAWN);
		double once = p.after(Map.of("tunnel:mining_fortune", -100.0)).numbers().get(NumberId.COINS_PER_SPAWN);
		assertEquals(once, steps, once * 1e-9);
		assertEquals(mid().get(NumberId.COINS_PER_SPAWN) * (1 - GAME.baseDrops() * 100.0 / 100 / 50), once, once * 1e-9);
	}
}
