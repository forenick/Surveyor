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
import dev.skysurveyor.calc.TunnelNumbers;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.mining.MiningMeter;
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
	private static final Map<String, Double> BAZAAR = Map.of("ENCHANTMENT_LAPIDARY_5", 1365547.8, "ENCHANTMENT_PRISTINE_1", 1840999.1, "PERFECT_TOPAZ_GEM",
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
		return new Valued.Player(mid(), midContext(), PRICES, GAME, DATA, Rules.State.NONE);
	}

	static Valued.Player midPlayer(Rules.State rules) {
		return new Valued.Player(mid(), midContext(), PRICES, GAME, DATA, rules);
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

	private static final Map<String, Double> LUSTROUS = Map.of("mining_fortune", 50.0, "fortune_per_cold", -2.0, "mining_speed", 75.0);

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

	private static final Map<String, Double> MID_GAINS = Map.ofEntries(Map.entry("drill_blue_cheese", 1308040.808003476),
			Map.entry("drill_prismatic_5", 1166697.2369378356), Map.entry("drill_lapidary_5", 314228.6620208772), Map.entry("divan_helmet_topaz", 2333551.374862271),
			Map.entry("divan_helmet_recomb", 112557.76223463342), Map.entry("drill_lustrous", 536182.2576336905), Map.entry("glacial_2nd", -189655.14102166382),
			Map.entry("drill_flowstate_3", 609618.8059603343), Map.entry("fuel_tank_perfect", 123786.34589476434), Map.entry("helmet_ice_cold_5", 6591.878713152255),
			Map.entry("attr_freezing_spread", 65763.78491596202), Map.entry("drill_polarvoid", 114103.57383889647), Map.entry("mammoth", 35582.92100116134));

	@Test
	void theThirteenUpgradesOfTheList() {
		Valued.Player player = midPlayer();
		assertEquals(19225824.670054466, player.leaving(), 0.01);
		assertEquals(50.57779782458563, StatMap.meanCold(mid()), 1e-9);
		prototypeUpgrades().forEach((id, stats) -> assertEquals(MID_GAINS.get(id), player.gain(stats), 0.5, id));
	}

	@Test
	void theNumbersThatMove() {
		YourNumbers lustrous = midPlayer().with(prototypeUpgrades().get("drill_lustrous"));
		assertEquals(80.4, lustrous.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(628769.2307692308, lustrous.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(14.494192395512755, lustrous.get(NumberId.TICKS_4000), 1e-12);
		assertEquals(10.82136474948706, lustrous.get(NumberId.TICKS_3000), 1e-12);
		assertEquals(4.858339736757307, lustrous.get(NumberId.BOOST_TICKS), 1e-12);
		assertEquals(0.5792328107670501, lustrous.get(NumberId.EFFICIENCY), 1e-12);
		assertEquals(127.18832522585129, lustrous.get(NumberId.SPAWN), 1e-9);
		YourNumbers cheese = midPlayer().with(prototypeUpgrades().get("drill_blue_cheese"));
		assertEquals(78.52, cheese.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(618023.8209128149, cheese.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(0.106, cheese.get(NumberId.FLAWED), 1e-12);
		assertEquals(0.081, cheese.get(NumberId.SPREAD), 1e-12);
		assertEquals(641.0, cheese.get(NumberId.FREEZE), 1e-9);
		assertEquals(4.257683795189273, cheese.get(NumberId.BOOST_TICKS), 1e-12);
		assertEquals(0.16666666666666666, cheese.get(NumberId.BOOST), 1e-12);
		assertEquals(0.5243316849620003, cheese.get(NumberId.EFFICIENCY), 1e-12);
		assertEquals(0.225, cheese.get(NumberId.EXTRA_CORPSE), 1e-12);
		assertEquals(119.18392407646604, cheese.get(NumberId.SPAWN), 1e-9);
		assertEquals(ColdModel.campfireSeconds(641.0, 1), cheese.get(NumberId.CAMPFIRE), 1e-9);
		assertEquals(78.0, mid().get(NumberId.GEMS_PER_BLOCK));
	}

	@Test
	void whatOnePointAdds() {
		Valued.Player player = midPlayer();
		Map<String, Double> points = Map.ofEntries(Map.entry("mining_speed", 1541.6847614737605), Map.entry("gem_speed", 1541.6847614737605),
				Map.entry("mining_fortune", 7361.593), Map.entry("gemstone_fortune", 7361.593), Map.entry("fortune_per_cold", 112208.165),
				Map.entry("pristine", 1166697.2369378356), Map.entry("gemstone_spread", 28447.163147763633), Map.entry("cold_resistance", 3298.1465315380374),
				Map.entry("cold_saved", 5966.408871355356), Map.entry("cooldown_reduction", 28115.686045509847), Map.entry("shaft_chance", 11305.729029878365),
				Map.entry("extra_corpse_chance", 17908.193907135937), Map.entry("msb_level", 984212.5067564567));
		points.forEach((stat, gain) -> assertEquals(gain, player.point(stat), 0.5, stat));
	}

	@Test
	void anUpgradeWithTwoStats() {
		Valued v = Valued.of(midPlayer(), prototypeUpgrades().get("drill_lustrous"), BAZAAR.get("GLEAMING_CRYSTAL"));
		assertEquals(536182.2576336905, v.gain(), 0.5);
		assertEquals(65999998.6, v.price());
		assertEquals(65999998.6 / 536182.2576336905, v.payback(), 1e-6);
		assertEquals(536182.2576336905 / 65.9999986, v.perMillion(), 1e-3);
		assertEquals(2, v.parts().size());
		Valued.StatPart speed = v.parts().get(0);
		Valued.StatPart fortune = v.parts().get(1);
		assertEquals("mining_speed", speed.stat());
		assertEquals(60, speed.points());
		assertEquals(92630.46, speed.gain(), 0.01);
		assertEquals("mining_fortune", fortune.stat());
		assertEquals(441695.57, fortune.gain(), 0.01);
		double sum = speed.gain() + fortune.gain();
		assertEquals(65999998.6 * fortune.gain() / sum / 60, fortune.pointPrice(), 1e-6);
		assertEquals(65999998.6 * speed.gain() / sum / 60, speed.pointPrice(), 1e-6);
		assertTrue(Math.abs(sum - v.gain()) < 0.02 * v.gain());
	}

	@Test
	void aNegativeGain() {
		Valued v = Valued.of(midPlayer(), prototypeUpgrades().get("glacial_2nd"), BAZAAR.get("FRIGID_HUSK"));
		assertEquals(-189655.14102166382, v.gain(), 0.5);
		assertNull(v.payback());
		assertTrue(v.perMillion() < 0);
		Map<String, Valued.StatPart> parts = new HashMap<>();
		for (Valued.StatPart p : v.parts()) parts.put(p.stat(), p);
		assertEquals(-294001.35, parts.get("mining_fortune").gain(), 0.01);
		assertEquals(197736.94, parts.get("fortune_per_cold").gain(), 0.01);
		assertEquals(-92735.93, parts.get("mining_speed").gain(), 0.01);
		assertNull(parts.get("mining_fortune").pointPrice());
		assertNull(parts.get("mining_speed").pointPrice());
		assertEquals(12017077.8 / 1.7, parts.get("fortune_per_cold").pointPrice(), 1e-3);
		assertEquals(-40, parts.get("mining_fortune").points());
	}

	@Test
	void lustrousAgainstGlacial() {
		Valued.Player glacial = new Valued.Player(r19(), r19Context(), R19_PRICES, GAME, DATA, Rules.State.NONE);
		assertEquals(52322075.05803134, glacial.leaving(), 0.01);
		assertEquals(52261034.63000173 - 52322075.05803134, glacial.gain(LUSTROUS), 0.5);
		YourNumbers lus = glacial.with(LUSTROUS);
		assertEquals(106.304, lus.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		assertEquals(1475202.4228750875, lus.get(NumberId.COINS_PER_SPAWN), 1e-6);
		assertEquals(10.924891371818745, lus.get(NumberId.TICKS_4000), 1e-12);
		assertEquals(7.947019867549669, lus.get(NumberId.TICKS_3000), 1e-12);
		assertEquals(0.5574911667831602, lus.get(NumberId.EFFICIENCY), 1e-12);
		assertEquals(0.5574911667831602, lus.layouts().get("JASP_1").efficiency().value(), 1e-12);
		assertEquals(103.0406191742092, lus.get(NumberId.SPAWN), 1e-9);
		Valued.Player kept = new Valued.Player(r19(), r19Context().withTicks(true, false, 0), R19_PRICES, GAME, DATA, Rules.State.NONE);
		assertEquals(52289030.17793769 - 52322075.05803134, kept.gain(LUSTROUS), 0.5);
		assertEquals(0.5579399141630901, kept.with(LUSTROUS).get(NumberId.EFFICIENCY), 1e-15);
		Valued.Player whole = new Valued.Player(r19(), r19Context().withTicks(false, false, 0.0057), R19_PRICES, GAME, DATA, Rules.State.NONE);
		assertEquals(52145873.751861535 - 52322075.05803134, whole.gain(LUSTROUS), 0.5);
		assertEquals(11.0, whole.with(LUSTROUS).get(NumberId.TICKS_4000));
		assertEquals(103.14720718827462, whole.with(LUSTROUS).get(NumberId.SPAWN), 1e-9);
		for (Valued.Player p : List.of(glacial, kept, whole)) assertTrue(Math.abs(p.gain(LUSTROUS) / p.leaving()) < 0.004);
		YourNumbers base = r19();
		Valued.Player fallback = new Valued.Player(base.withNum(NumberId.SETUP, new Num(72, Source.TRACKED, 72.0, 5, "shafts")), GAME.start(), R19_PRICES, GAME,
				DATA, Rules.State.NONE);
		assertEquals(49155171.64518727, fallback.leaving(), 0.01);
		assertEquals(49133074.11014345 - 49155171.64518727, fallback.gain(LUSTROUS), 0.5);
	}

	@Test
	void glacialRowBeforeAndAfterTracking() {
		YourNumbers player = r19().withNum(NumberId.SETUP, new Num(72, Source.TRACKED, 72.0, 5, "shafts"));
		TunnelNumbers logs = new TunnelNumbers(41.80530592734225, 5.124259292512121, 102.8246073298429, 0.27010582607882283, MiningMeter.BOOST, 55, 159,
				27845, Map.of(), List.of());
		StatMap.Context before = ProgressionRows.tracked(GAME.start(), TunnelNumbers.NONE, null);
		StatMap.Context after = ProgressionRows.tracked(GAME.start(), logs, null);
		assertEquals(GAME.start(), before);
		assertEquals(41.80530592734225, after.coldShaft());
		assertEquals(5.124259292512121, after.coldTunnel());
		assertEquals(102.8246073298429, after.gpbTunnel());
		assertEquals(0.27010582607882283, after.boostTunnel());
		assertEquals(1 - 0.27010582607882283, after.handShare());
		assertNull(after.speedTunnel());
		assertNull(after.boostRate());
		Valued.Player was = new Valued.Player(player, before, R19_PRICES, GAME, DATA, Rules.State.NONE);
		Valued.Player now = new Valued.Player(player, after, R19_PRICES, GAME, DATA, Rules.State.NONE);
		Map<String, Double> row = Valued.step(UPGRADES, UPGRADES.get("glacial_drill"), 0, i -> new Have(-1, 3, true, null));
		assertEquals(49155171.64518727, was.leaving(), 0.01);
		assertEquals(was.leaving(), now.leaving());
		assertEquals(Map.of("shaft:mining_fortune", -50.0, "shaft:fortune_per_cold", 2.0, "shaft:mining_speed", -75.0), row);
		assertEquals(368989.27736759186, was.gain(row), 0.5);
		assertEquals(256741.49093736708, now.gain(row), 0.5);
		assertEquals(47.368512671356356, StatMap.meanCold(player), 1e-9);
		assertEquals(-22097.53504382074, was.gain(LUSTROUS), 0.5);
		assertEquals(90998.99661221355, now.gain(LUSTROUS), 0.5);
		assertTrue(Math.abs(now.gain(LUSTROUS) / now.leaving()) < 0.004);
		assertEquals(1643806.8141949922, was.gain(Map.of("mining_fortune", 100.0)), 0.5);
		assertEquals(1673391.0022767112, now.gain(Map.of("mining_fortune", 100.0)), 0.5);
		assertEquals(227515.48650632054, was.gain(Map.of("mining_speed", 100.0)), 0.5);
		assertEquals(219843.9932923913, now.gain(Map.of("mining_speed", 100.0)), 0.5);
		StatMap.Context thrower = ProgressionRows.tracked(GAME.start(), TunnelNumbers.NONE, "Pickobulus");
		assertEquals(0.0, thrower.boostTunnel());
		assertEquals(1.0, thrower.handShare());
		assertEquals(GAME.start(), ProgressionRows.tracked(GAME.start(), TunnelNumbers.NONE, MiningMeter.BOOST));
	}

	@Test
	void whatPointsAreWorthForPlayer() {
		Valued.Player p = new Valued.Player(r19(), r19Context(), R19_PRICES, GAME, DATA, Rules.State.NONE);
		assertEquals(225971.21338674243, p.gain(Map.of("mining_speed", 100.0)), 0.5);
		assertEquals(1869666.3148778114, p.gain(Map.of("mining_fortune", 100.0)), 0.5);
		assertEquals(2681267.052872023, p.gain(Map.of("pristine", 1.0)), 0.5);
		assertEquals(53146.734168649346, p.gain(Map.of("cold_resistance", 10.0)), 0.5);
		assertEquals(312861.0645343031, p.gain(Map.of("gemstone_spread", 1.0)), 0.5);
		assertEquals(162189.38337554788, p.gain(Map.of("extra_corpse_chance", 10.0)), 0.5);
		assertEquals(10457.81611351515, p.gain(Map.of("shaft_chance", 1.0)), 0.5);
		assertEquals(890637.488906151, p.gain(Map.of("cooldown_reduction", 10.0)), 0.5);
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
	void aRowFromTheFile() {
		Upgrades.Upgrade lapidary = UPGRADES.get("drill_lapidary");
		Have second = new Have(1);
		Valued v = Valued.of(midPlayer(), Valued.step(UPGRADES, lapidary, 4, i -> i.equals("drill_lapidary") ? second : Have.NONE),
				price(lapidary, 4, second, BAZAAR));
		assertEquals(314228.6620208772, v.gain(), 0.5);
		assertEquals(1365547.8, v.price());
		assertEquals(4.3, v.payback(), 0.05);
		assertEquals(220847.79, v.parts().get(0).gain(), 0.01);
		assertEquals(92630.46, v.parts().get(1).gain(), 0.01);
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
