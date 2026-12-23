package dev.skysurveyor.progression;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.ColdModel;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.TunnelNumbers;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.mining.MiningMeter;
import dev.skysurveyor.progression.Valued.Have;

import static dev.skysurveyor.progression.ProgressionTest.BAZAAR;
import static dev.skysurveyor.progression.ProgressionTest.R19_PRICES;
import static dev.skysurveyor.progression.ProgressionTest.mid;
import static dev.skysurveyor.progression.ProgressionTest.midPlayer;
import static dev.skysurveyor.progression.ProgressionTest.price;
import static dev.skysurveyor.progression.ProgressionTest.prototypeUpgrades;
import static dev.skysurveyor.progression.ProgressionTest.r19;
import static dev.skysurveyor.progression.ProgressionTest.r19Context;
import static dev.skysurveyor.progression.ProgressionTest.r19Player;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionPinTest {
	private static final GameData DATA = GameData.defaults();
	private static final Upgrades UPGRADES = Upgrades.defaults();
	private static final Upgrades.Game GAME = UPGRADES.game();

	private static final Map<String, Double> MID_GAINS = Map.ofEntries(Map.entry("drill_blue_cheese", 1299937.1865882427),
			Map.entry("drill_prismatic_5", 1166697.2369378356), Map.entry("drill_lapidary_5", 314228.6620208772), Map.entry("divan_helmet_topaz", 2333551.374862271),
			Map.entry("divan_helmet_recomb", 112557.76223463342), Map.entry("drill_lustrous", 536182.2576336905), Map.entry("glacial_2nd", -189655.14102166382),
			Map.entry("drill_flowstate_3", 609618.8059603343), Map.entry("fuel_tank_perfect", 123786.34589476434), Map.entry("helmet_ice_cold_5", 6591.878713152255),
			Map.entry("attr_freezing_spread", 65763.78491596202), Map.entry("drill_polarvoid", 114103.57383889647), Map.entry("mammoth", 35582.92100116134));

	private static final Map<String, Double> LUSTROUS = Map.of("mining_fortune", 50.0, "fortune_per_cold", -2.0, "mining_speed", 75.0);

	@Test
	void theThirteenUpgradesOfTheList() {
		Valued.Player player = midPlayer();
		assertEquals(19225824.670054466, player.leaving(), 0.01);
		assertEquals(50.57779782458563, StatMap.meanCold(mid()), 1e-9);
		prototypeUpgrades().forEach((id, stats) -> assertEquals(MID_GAINS.get(id), player.gain(stats), 0.5, id));
	}

	@Test
	void onePointOfSpeedIsNeverAWholeStep() {
		YourNumbers player = r19().withNum(NumberId.TICKS_4000, new Num(10.5, Source.TRACKED, 10.5, 5, "shafts"));
		YourNumbers faster = StatMap.apply(player, Map.of("mining_speed", 1.0), r19Context(), GAME, GameData.of(true));
		assertEquals(120_000 / (120_000 / 10.5 + 1), faster.get(NumberId.TICKS_4000), 1e-12);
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
		assertEquals(617612.079526464, cheese.get(NumberId.COINS_PER_SPAWN), 1e-6);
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
				Map.entry("cold_saved", 5966.408871355356), Map.entry("cooldown_reduction", 28115.686045509847), Map.entry("shaft_chance", 1209.4598059356213),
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
	void theGlacialStatsPullBothWays() {
		Valued v = Valued.of(midPlayer(), prototypeUpgrades().get("glacial_2nd"), BAZAAR.get("FRIGID_HUSK"));
		assertEquals(-189655.14102166382, v.gain(), 0.5);
		Map<String, Valued.StatPart> parts = new HashMap<>();
		for (Valued.StatPart p : v.parts()) parts.put(p.stat(), p);
		assertEquals(-294001.35, parts.get("mining_fortune").gain(), 0.01);
		assertEquals(197736.94, parts.get("fortune_per_cold").gain(), 0.01);
		assertEquals(-92735.93, parts.get("mining_speed").gain(), 0.01);
	}

	@Test
	void lustrousAgainstGlacial() {
		Valued.Player glacial = r19Player();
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
				27845, Map.of(), List.of(), 1);
		StatMap.Context before = RowsBuild.tracked(GAME.start(), TunnelNumbers.NONE, null);
		StatMap.Context after = RowsBuild.tracked(GAME.start(), logs, null);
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
		StatMap.Context fiesta = RowsBuild.tracked(GAME.start(), new TunnelNumbers(41.80530592734225, 5.124259292512121, 102.8246073298429, 0.27010582607882283,
				MiningMeter.BOOST, 55, 159, 27845, Map.of(), List.of(), 0.6), null);
		Valued.Player glossy = new Valued.Player(player, fiesta, R19_PRICES, GAME, DATA, Rules.State.NONE);
		double shaftSide = now.gain(Map.of("shaft:mining_fortune", 100.0));
		assertEquals(shaftSide + 0.6 * (1673391.0022767112 - shaftSide), glossy.gain(Map.of("mining_fortune", 100.0)), 2000);
		StatMap.Context thrower = RowsBuild.tracked(GAME.start(), TunnelNumbers.NONE, "Pickobulus");
		assertEquals(0.0, thrower.boostTunnel());
		assertEquals(1.0, thrower.handShare());
		assertEquals(GAME.start(), RowsBuild.tracked(GAME.start(), TunnelNumbers.NONE, MiningMeter.BOOST));
	}

	@Test
	void whatPointsAreWorthForPlayer() {
		Valued.Player p = r19Player();
		assertEquals(225971.21338674243, p.gain(Map.of("mining_speed", 100.0)), 0.5);
		assertEquals(1869666.3148778114, p.gain(Map.of("mining_fortune", 100.0)), 0.5);
		assertEquals(2681267.052872023, p.gain(Map.of("pristine", 1.0)), 0.5);
		assertEquals(53146.734168649346, p.gain(Map.of("cold_resistance", 10.0)), 0.5);
		assertEquals(312861.0645343031, p.gain(Map.of("gemstone_spread", 1.0)), 0.5);
		assertEquals(162189.38337554788, p.gain(Map.of("extra_corpse_chance", 10.0)), 0.5);
		assertEquals(399.2973099350929, p.gain(Map.of("shaft_chance", 1.0)), 0.5);
		assertEquals(890637.488906151, p.gain(Map.of("cooldown_reduction", 10.0)), 0.5);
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
	void fortuneAndPristineShareOneGemPart() {
		StatMap.Context half = r19Context().withGemShare(0.6);
		Map<String, Double> fortune = Map.of("tunnel:mining_fortune", 100.0);
		Map<String, Double> pristine = Map.of("tunnel:pristine", 2.0);
		Map<String, Double> both = Map.of("tunnel:mining_fortune", 100.0, "tunnel:pristine", 2.0);
		double base = r19().get(NumberId.COINS_PER_SPAWN);
		double byFortune = StatMap.apply(r19(), fortune, r19Context().withGemShare(1), GAME, DATA).get(NumberId.COINS_PER_SPAWN) / base;
		double byPristine = StatMap.apply(r19(), pristine, r19Context().withGemShare(1), GAME, DATA).get(NumberId.COINS_PER_SPAWN) / base;
		double expected = base * (0.4 + 0.6 * byFortune * byPristine);
		assertEquals(expected, StatMap.apply(r19(), both, half, GAME, DATA).get(NumberId.COINS_PER_SPAWN), 1e-6);
		Valued.Player player = new Valued.Player(r19(), half, R19_PRICES, GAME, DATA, Rules.State.NONE);
		assertEquals(expected, player.after(fortune).with(pristine).get(NumberId.COINS_PER_SPAWN), 1e-6, "one after the other");
		assertEquals(expected, player.after(pristine).with(fortune).get(NumberId.COINS_PER_SPAWN), 1e-6);
	}
}
