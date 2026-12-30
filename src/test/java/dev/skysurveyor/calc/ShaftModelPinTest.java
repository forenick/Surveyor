package dev.skysurveyor.calc;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static dev.skysurveyor.calc.ShaftModelTest.CAMPFIRE;
import static dev.skysurveyor.calc.ShaftModelTest.PRICES;
import static dev.skysurveyor.calc.ShaftModelTest.layout;
import static dev.skysurveyor.calc.ShaftModelTest.numbers;
import static dev.skysurveyor.calc.ShaftModelTest.player;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShaftModelPinTest {
	private static final GameData DATA = GameData.defaults();

	private static void gains(ShaftModel.Guide guide, String code, double[] gain, double[] campfire) {
		ShaftModel.Row row = guide.row(code);
		for (int k = 0; k <= 4; k++) {
			assertEquals(gain[k], row.lapis().get(k).gain(), 0.5, code + " " + k + " lapis");
			assertEquals(campfire[k], row.lapis().get(k).campfire(), 0.5, code + " campfire " + k + " lapis");
		}
	}

	@Test
	void theWayBackAfterAMinedShaftCounts() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.BACK_MINED, 82.0);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(54_825_089.3, guide.perHour(guide.leaving()), 1);
		assertEquals(45_351_257.9, guide.perHour(guide.skipAll()), 1);
		assertEquals(54_168_486.7, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.221597, guide.minedShare(), 1e-6);
		assertEquals(0.157816, guide.closeShare(), 1e-6);
		gains(guide, "JASP", new double[] {54735.2, 760701.5, 1466667.7, 2172634.0, 2878600.2},
				new double[] {-2136666.9, -1886788.0, -1636909.0, -1387030.0, -1137151.0});
		gains(guide, "PERI", new double[] {-335257.6, 346732.4, 1028722.5, 1710712.5, 2392702.6},
				new double[] {-2274706.1, -2033313.6, -1791921.1, -1550528.6, -1309136.0});
		gains(guide, "JADE", new double[] {-2471118.8, -1920438.5, -1369758.2, -819078.0, -268397.7},
				new double[] {-3030700.9, -2835785.9, -2640870.9, -2445955.9, -2251040.9});
	}

	@Test
	void ownPristinePerCorpse() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.BACK_MINED, 82.0);
		v.put(NumberId.PRISTINE_PER_CORPSE, 0.988);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(54_777_499.6, guide.perHour(guide.leaving()), 1);
		assertEquals(54_119_250.8, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.221597, guide.minedShare(), 1e-6);
		assertEquals(0.157816, guide.closeShare(), 1e-6);
		gains(guide, "JASP", new double[] {65442.9, 762937.5, 1460432.2, 2157926.9, 2855421.5},
				new double[] {-2133471.2, -1886590.7, -1639710.3, -1392829.9, -1145949.5});
		gains(guide, "PERI", new double[] {-324549.9, 349256.2, 1023062.4, 1696868.5, 2370674.7},
				new double[] {-2271510.4, -2033014.5, -1794518.7, -1556022.9, -1317527.1});
		assertEquals(697_494.7, guide.row("JASP").lapis().get(0).pristine(), 0.5);
		assertEquals(673_806.2, guide.row("PERI").lapis().get(0).pristine(), 0.5);
	}

	@Test
	void playerNumbers() {
		ShaftModel.Guide guide = ShaftModel.run(numbers(player(), "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(57_552_604.3, guide.perHour(guide.leaving()), 1);
		assertEquals(45_351_257.9, guide.perHour(guide.skipAll()), 1);
		assertEquals(56_632_051.3, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.239755, guide.minedShare(), 1e-6);
		assertEquals(0.139658, guide.closeShare(), 1e-6);
		assertEquals(241.75, guide.campfire(), 1e-4);
		assertArrayEquals(new double[] {0.096136, 0.339285, 0.38861, 0.156581, 0.019388}, guide.chance(), 1e-6);
		gains(guide, "JASP", new double[] {320320.2, 1026286.5, 1732252.7, 2438219.0, 3144185.3},
				new double[] {-2319827.2, -2069948.2, -1820069.2, -1570190.2, -1320311.2});
		gains(guide, "PERI", new double[] {-69672.6, 612317.5, 1294307.5, 1976297.5, 2658287.6},
				new double[] {-2457866.3, -2216473.8, -1975081.3, -1733688.8, -1492296.3});
		gains(guide, "TOPA", new double[] {-1397911.3, -797579.5, -197247.7, 403084.1, 1003415.9},
				new double[] {-2928000.6, -2715511.3, -2503022.0, -2290532.6, -2078043.3});
		gains(guide, "JADE", new double[] {-2205533.8, -1654853.5, -1104173.2, -553492.9, -2812.6},
				new double[] {-3213861.1, -3018946.1, -2824031.1, -2629116.1, -2434201.1});
		gains(guide, "RUBY", new double[] {-3048473.4, -2549615.9, -2050758.3, -1551900.8, -1053043.3},
				new double[] {-3512222.3, -3335650.1, -3159077.9, -2982505.7, -2805933.5});
		ShaftModel.Guide keyed = ShaftModel.run(numbers(player(), "PERI"), PRICES, CAMPFIRE,
				Map.of("Tungsten", 3_213_703.1, "Umber", 3_705_229.4), MetalCorpses.NONE, DATA);
		assertEquals(681_990.0, keyed.row("PERI").lapis().get(2).pristine(), 0.5);
		assertEquals(705_966.3, keyed.row("JASP").lapis().get(0).pristine(), 0.5);
		assertEquals(681_990.0 + 2_989_000 - 3_213_703.1, keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), 0.5);
		assertEquals(681_990.0 + 2_989_000 - 3_705_229.4, keyed.keyGain(keyed.row("PERI"), 2, "Umber"), 0.5);
		assertEquals(1, guide.row("JASP").mineFrom());
		assertEquals(2, guide.row("PERI").mineFrom());
		assertNull(guide.row("JADE").mineFrom());
	}

	@Test
	void noSpawnGemIsEvenOdds() {
		ShaftModel.Guide guide = ShaftModel.run(numbers(player(), null), PRICES, CAMPFIRE, DATA);
		assertEquals(56_567_339.6, guide.perHour(guide.leaving()), 1);
		assertEquals(45_286_865.6, guide.perHour(guide.skipAll()), 1);
		assertEquals(55_439_267.7, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.188292, guide.minedShare(), 1e-6);
		assertEquals(0.172371, guide.closeShare(), 1e-6);
		gains(guide, "TOPA", new double[] {-1191279.4, -590947.6, 9384.2, 609716.0, 1210047.8},
				new double[] {-2861837.4, -2649348.0, -2436858.7, -2224369.4, -2011880.0});
	}

	@Test
	void slowPlayer() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.EFFICIENCY, 0.5);
		v.put(NumberId.TICKS_4000, 14.0);
		v.put(NumberId.TICKS_3500, 13.0);
		v.put(NumberId.TICKS_3000, 11.0);
		v.put(NumberId.TICKS_2500, 9.0);
		v.put(NumberId.BOOST_TICKS, 5.0);
		v.put(NumberId.SPAWN, 140.0);
		v.put(NumberId.COINS_PER_SPAWN, 400_000.0);
		v.put(NumberId.GEMS_PER_BLOCK, 80.0);
		v.put(NumberId.FREEZE, 600.0);
		v.put(NumberId.EXTRA_CORPSE, 0.25);
		v.put(NumberId.LAPIS_SHARE, 0.5);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, null), PRICES, CAMPFIRE, DATA);
		assertEquals(23_380_642.0, guide.perHour(guide.leaving()), 1);
		assertEquals(13_488_016.9, guide.perHour(guide.skipAll()), 1);
		assertEquals(18_982_291.3, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.133272, guide.minedShare(), 1e-6);
		assertEquals(0.539062, guide.closeShare(), 1e-6);
		assertEquals(200.0, guide.campfire(), 1e-4);
		gains(guide, "JADE", new double[] {22605.7, 219237.6, 415869.5, 612501.4, 809133.3},
				new double[] {-2657083.9, -2582602.1, -2508120.3, -2433638.6, -2359156.8});
		gains(guide, "RUBY", new double[] {-188606.5, -4959.6, 178687.3, 362334.1, 545981.0},
				new double[] {-2737088.5, -2667525.3, -2597962.1, -2528398.9, -2458835.7});
	}

	@Test
	void aGemTakesItsLayoutsByHowOftenTheyCome() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.BACK_MINED, 82.0);
		YourNumbers yours = numbers(v, "PERI").withLayouts(Map.of("PERI_1", layout(0.61, 0.5), "PERI_2", layout(0.66, 0.25),
				"PERI_C", layout(0.70, 0.25), "JADE_1", layout(0.70, 1)));
		ShaftModel.Guide guide = ShaftModel.run(yours, PRICES, CAMPFIRE, DATA);
		assertEquals(54_814_877.2, guide.perHour(guide.leaving()), 1);
		assertEquals(53_931_663.8, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.185920, guide.minedShare(), 1e-6);
		assertEquals(0.166809, guide.closeShare(), 1e-6);
		double[][] expected = {{57032.9, 762999.2, 1468965.4, 2174931.7, 2880897.9}, {-418291.7, 258452.3, 935196.3, 1611940.2, 2288684.2},
				{-1779800.5, -1186760.2, -593719.9, -679.6, 592360.7}};
		String[] gems = {"JASP", "PERI", "JADE"};
		for (int i = 0; i < gems.length; i++) {
			for (int k = 0; k <= 4; k++) assertEquals(expected[i][k], guide.row(gems[i]).lapis().get(k).gain(), 0.5, gems[i] + " " + k);
		}
		double[][] own = {{-1015614.0, -375592.6, 264428.9, 904450.3, 1544471.7}, {-162296.4, 530185.8, 1222668.0, 1915150.2, 2607632.4},
				{520357.7, 1254808.6, 1989259.4, 2723710.2, 3458161.0}};
		String[] variants = {"1", "2", "C"};
		for (int i = 0; i < variants.length; i++) {
			for (int k = 0; k <= 4; k++) assertEquals(own[i][k], guide.row("PERI", variants[i]).lapis().get(k).gain(), 0.5, variants[i] + " " + k);
		}
		assertEquals(1, guide.row("PERI", "C").mineFrom());
		assertEquals(4, guide.row("PERI", "1").mineFrom());
	}

	@Test
	void aShortRouteEndsTheShaftEarly() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.BACK_MINED, 82.0);
		YourNumbers yours = numbers(v, "PERI").withLayouts(Map.of("CITR_1", layout(0.65, 0.5, 784), "CITR_2", layout(0.65, 0.5, 556),
				"PERI_2", layout(0.66, 1, 1394), "JADE_1", layout(0.64, 1, 1100)));
		ShaftModel.Guide guide = ShaftModel.run(yours, PRICES, CAMPFIRE, DATA);
		assertEquals(54_785_244.6, guide.perHour(guide.leaving()), 1);
		assertEquals(53_934_621.3, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.193506, guide.minedShare(), 1e-6);
		assertEquals(0.154931, guide.closeShare(), 1e-6);
		double[][] expected = {{-935292.5, -526567.0, -117841.5, 290883.9, 699609.4}, {-155629.0, 536853.2, 1229335.4, 1921817.6, 2614299.8},
				{-2468101.8, -2020740.6, -1573379.4, -1126018.2, -678657.0}};
		String[] gems = {"CITR", "PERI", "JADE"};
		for (int i = 0; i < gems.length; i++) {
			for (int k = 0; k <= 4; k++) assertEquals(expected[i][k], guide.row(gems[i]).lapis().get(k).gain(), 0.5, gems[i] + " " + k);
		}
		assertEquals(550.978, guide.row("CITR", "1").lapis().getFirst().seconds(), 0.001);
		assertEquals(411.683, guide.row("CITR", "2").lapis().getFirst().seconds(), 0.001);
		assertEquals(176234.3, guide.row("CITR", "1").lapis().get(2).gain(), 0.5);
		assertEquals(-72736.2, guide.row("CITR", "2").lapis().get(3).gain(), 0.5);
		assertEquals(-1792850.3, guide.row("PERI").lapis().get(4).campfire(), 0.5);
	}

	@Test
	void everyGemOnALayoutMovesNoCell() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.BACK_MINED, 82.0);
		Map<String, YourNumbers.LayoutNum> layouts = new HashMap<>();
		layouts.put("JASP_1", layout(0.66, 0.5));
		layouts.put("JASP_C", layout(0.69, 0.5));
		layouts.put("ONYX_1", layout(0.63, 1));
		layouts.put("PERI_1", layout(0.61, 0.5));
		layouts.put("PERI_2", layout(0.66, 0.25));
		layouts.put("PERI_C", layout(0.70, 0.25));
		layouts.put("CITR_1", layout(0.65, 0.5, 784));
		layouts.put("CITR_2", layout(0.65, 0.5, 556));
		layouts.put("AQUA_2", layout(0.67, 1));
		layouts.put("TOPA_1", layout(0.71, 1));
		layouts.put("AMBE_1", layout(0.64, 1));
		layouts.put("SAPP_1", layout(0.66, 1, 1196));
		layouts.put("AMET_1", layout(0.62, 1));
		layouts.put("JADE_1", layout(0.64, 1, 1100));
		layouts.put("OPAL_1", layout(0.65, 1));
		layouts.put("RUBY_1", layout(0.68, 0.5));
		layouts.put("RUBY_2", layout(0.66, 0.5));
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, "PERI").withLayouts(layouts), PRICES, CAMPFIRE, DATA);
		assertEquals(54_875_086.1, guide.perHour(guide.leaving()), 1);
		assertEquals(53_714_760.7, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.155652, guide.minedShare(), 1e-6);
		assertEquals(0.158708, guide.closeShare(), 1e-6);
		gains(guide, "JASP", new double[] {485144.5, 1218263.3, 1951382.1, 2684500.9, 3417619.7},
				new double[] {-1983697.9, -1724208.2, -1464718.5, -1205228.8, -945739.1});
		gains(guide, "PERI", new double[] {-431838.6, 244905.3, 921649.3, 1598393.2, 2275137.2},
				new double[] {-2308267.0, -2068731.4, -1829195.7, -1589660.0, -1350124.4});
		gains(guide, "TOPA", new double[] {-773371.1, -117624.0, 538123.0, 1193870.0, 1849617.0},
				new double[] {-2429153.5, -2197049.8, -1964946.0, -1732842.3, -1500738.6});
		gains(guide, "SAPP", new double[] {-1886091.7, -1375462.9, -864834.0, -354205.2, 156423.6},
				new double[] {-2810000.0, -2810000.0, -2810000.0, -2810000.0, -2810000.0});
		gains(guide, "JADE", new double[] {-2485334.5, -2037973.3, -1590612.1, -1143250.9, -695889.7},
				new double[] {-2810000.0, -2810000.0, -2810000.0, -2810000.0, -2810000.0});
		gains(guide, "RUBY", new double[] {-3075636.1, -2561429.1, -2047222.1, -1533015.1, -1018808.1},
				new double[] {-3244047.4, -3062042.2, -2880037.1, -2698031.9, -2516026.7});
	}
}
