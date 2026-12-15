package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// vs guide_model.py (11-25, green loop + layouts 11-26), same model in python
class ShaftModelTest {
	private static final GameData DATA = GameData.defaults();
	// guide_model.py PRICES
	static final Map<String, Double> PRICES = Map.ofEntries(Map.entry("JASP", 3_180_000 / 80.0), Map.entry("ONYX", 38_400.0),
			Map.entry("PERI", 38_400.0), Map.entry("CITR", 38_400.0), Map.entry("AQUA", 38_400.0), Map.entry("TOPA", 32_000.0),
			Map.entry("AMBE", 2_220_000 / 80.0), Map.entry("SAPP", 2_150_000 / 80.0), Map.entry("AMET", 2_120_000 / 80.0),
			Map.entry("JADE", 25_600.0), Map.entry("OPAL", 25_600.0), Map.entry("RUBY", 1_700_000 / 80.0));
	private static final double CAMPFIRE = 2_810_000;

	// guide_model.py NICK
	static Map<NumberId, Double> nick() {
		Map<NumberId, Double> v = new EnumMap<>(NumberId.class);
		v.put(NumberId.FREEZE, 755.0);
		v.put(NumberId.SETUP, 72.0);
		v.put(NumberId.EFFICIENCY, 0.65);
		v.put(NumberId.BOOST, 0.22);
		v.put(NumberId.SPREAD, 0.17);
		v.put(NumberId.GEMS_PER_BLOCK, 110.0);
		v.put(NumberId.FLAWED, 0.15);
		v.put(NumberId.TICKS_4000, 11.0);
		v.put(NumberId.TICKS_3500, 10.0);
		v.put(NumberId.TICKS_3000, 8.0);
		v.put(NumberId.TICKS_2500, 7.0);
		v.put(NumberId.BOOST_TICKS, 4.0);
		v.put(NumberId.EXTRA_CORPSE, 0.32);
		v.put(NumberId.LAPIS_SHARE, 0.59);
		v.put(NumberId.SPAWN_GEM, 0.19);
		v.put(NumberId.OTHER, 72_100.0);
		v.put(NumberId.COINS_PER_SPAWN, 1_400_000.0);
		v.put(NumberId.LAPIS_LOOT, 174_400.0);
		v.put(NumberId.SPAWN, 106.0);
		v.put(NumberId.NOT_MINING, 27.0);
		// same as a skip = model before the way back, guide_model.py w/o "back"
		v.put(NumberId.BACK_MINED, 27.0);
		v.put(NumberId.CLOSE_CALL, 1_000_000.0);
		v.put(NumberId.KEY_CLOSE_CALL, 300_000.0);
		// research/16: wiki table at his prices, 5.80 rolls
		v.put(NumberId.KEY_LOOT, 2_989_000.0);
		v.put(NumberId.EXTRA_ROLL, 0.302);
		// log 2026-12-14_10-09-31 (glossy fortune X), research/11 s14 (refined mind V)
		v.put(NumberId.REFINED_MIND, 5.0);
		v.put(NumberId.GLOSSY_FORTUNE, 10.0);
		// not in guide_model.py, layout presets only
		v.put(NumberId.STEP_CLOSE, 0.875);
		v.put(NumberId.STEP_MOVES, 0.985);
		// lvl 100 golem, guide_model.py w/o "per_corpse"
		v.put(NumberId.PRISTINE_PER_CORPSE, 1.16);
		return v;
	}

	static YourNumbers numbers(Map<NumberId, Double> values, String spawnGem) {
		Map<NumberId, Num> nums = new EnumMap<>(NumberId.class);
		values.forEach((id, value) -> nums.put(id, new Num(value, Source.TRACKED, value, id == NumberId.TICKS_4000 ? 7 : 1, "shafts")));
		for (NumberId id : new NumberId[] {NumberId.TICKS_3500, NumberId.TICKS_3000, NumberId.TICKS_2500}) {
			nums.put(id, new Num(values.get(id), Source.CALCULATED, null, 0, null));
		}
		double freeze = values.get(NumberId.FREEZE);
		double perCold = ColdModel.exposure(freeze) / 100;
		nums.put(NumberId.CAMPFIRE, new Num(ColdModel.secondsUntil(150, perCold) - freeze, Source.CALCULATED, null, 0, null));
		return new YourNumbers(nums, spawnGem);
	}

	private static void gains(ShaftModel.Guide guide, String code, double[] gain, double[] campfire) {
		ShaftModel.Row row = guide.row(code);
		for (int k = 0; k <= 4; k++) {
			assertEquals(gain[k], row.lapis().get(k).gain(), 0.5, code + " " + k + " lapis");
			assertEquals(campfire[k], row.lapis().get(k).campfire(), 0.5, code + " campfire " + k + " lapis");
		}
	}

	// guide_model.py "nick, 82 s back" (11-26): mined = inside + 82 s, not 27
	@Test
	void theWayBackAfterAMinedShaftCounts() {
		Map<NumberId, Double> v = nick();
		v.put(NumberId.BACK_MINED, 82.0);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(755 + 82 - 27, guide.away(), 1e-9);
		assertEquals(55_463_152.3, guide.perHour(guide.leaving()), 1);
		assertEquals(45_351_257.9, guide.perHour(guide.skipAll()), 1);
		// green only = the headline + the share since alpha.14, yellow apart
		assertEquals(54_824_965.0, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.221597, guide.minedShare(), 1e-6);
		assertEquals(0.152949, guide.closeShare(), 1e-6);
		gains(guide, "JASP", new double[] {-88829.0, 730091.9, 1549012.7, 2367933.6, 3186854.5},
				new double[] {-2179514.7, -1889655.0, -1599795.4, -1309935.8, -1020076.2});
		gains(guide, "PERI", new double[] {-478821.8, 312286.7, 1103395.1, 1894503.6, 2685612.0},
				new double[] {-2317553.8, -2037538.5, -1757523.2, -1477507.9, -1197492.5});
		gains(guide, "JADE", new double[] {-2614683.0, -1975893.9, -1337104.7, -698315.6, -59526.5},
				new double[] {-3073548.6, -2847447.2, -2621345.8, -2395244.4, -2169142.9});
	}

	// guide_model.py "nick, golem 0.988" (12-15): his own frozen perfection, slice 2
	@Test
	void ownPristinePerCorpse() {
		Map<NumberId, Double> v = nick();
		v.put(NumberId.BACK_MINED, 82.0);
		v.put(NumberId.PRISTINE_PER_CORPSE, 0.988 * 1.16);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(55_407_449.6, guide.perHour(guide.leaving()), 1);
		assertEquals(54_767_851.4, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.221597, guide.minedShare(), 1e-6);
		assertEquals(0.152949, guide.closeShare(), 1e-6);
		gains(guide, "JASP", new double[] {-76295.9, 732797.9, 1541891.7, 2350985.5, 3160079.4},
				new double[] {-2175774.1, -1889392.8, -1603011.5, -1316630.2, -1030248.9});
		gains(guide, "PERI", new double[] {-466288.7, 315326.5, 1096941.6, 1878556.8, 2660171.9},
				new double[] {-2313813.3, -2037158.1, -1760503.0, -1483847.8, -1207192.7});
		assertEquals(809_093.8, guide.row("JASP").lapis().get(0).pristine(), 0.5);
		assertEquals(781_615.1, guide.row("PERI").lapis().get(0).pristine(), 0.5);
	}

	@Test
	void nicksNumbers() {
		ShaftModel.Guide guide = ShaftModel.run(numbers(nick(), "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(58_229_708.1, guide.perHour(guide.leaving()), 1);
		assertEquals(45_351_257.9, guide.perHour(guide.skipAll()), 1);
		assertEquals(57_084_153.1, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.223560, guide.minedShare(), 1e-6);
		assertEquals(0.165743, guide.closeShare(), 1e-6);
		// peridot = his spawn gem, 19%. others share the rest
		assertEquals(0.19, guide.row("PERI").chance(), 1e-9);
		assertEquals(0.81 / 16, guide.row("JASP").chance(), 1e-9);
		assertEquals(241.75, guide.campfire(), 1e-4);
		assertArrayEquals(new double[] {0.096136, 0.339285, 0.38861, 0.156581, 0.019388}, guide.lapisChance(), 1e-6);
		gains(guide, "JASP", new double[] {178316.5, 997237.4, 1816158.2, 2635079.1, 3453999.9},
				new double[] {-2365296.6, -2075436.9, -1785577.3, -1495717.7, -1205858.1});
		gains(guide, "PERI", new double[] {-211676.3, 579432.2, 1370540.6, 2161649.0, 2952757.5},
				new double[] {-2503335.7, -2223320.4, -1943305.1, -1663289.8, -1383274.4});
		gains(guide, "TOPA", new double[] {-1539915.0, -843530.1, -147145.2, 549239.6, 1245624.5},
				new double[] {-2973470.0, -2726982.4, -2480494.8, -2234007.2, -1987519.5});
		gains(guide, "JADE", new double[] {-2347537.5, -1708748.4, -1069959.2, -431170.1, 207619.0},
				new double[] {-3259330.5, -3033229.1, -2807127.7, -2581026.3, -2354924.9});
		gains(guide, "RUBY", new double[] {-3190477.1, -2611802.4, -2033127.6, -1454452.9, -875778.1},
				new double[] {-3557691.7, -3352867.9, -3148044.2, -2943220.4, -2738396.7});
		// key corpse: pristine whole shaft + loot - key at insta-buy (research/16)
		ShaftModel.Guide keyed = ShaftModel.run(numbers(nick(), "PERI"), PRICES, CAMPFIRE,
				Map.of("Tungsten", 3_213_703.1, "Umber", 3_705_229.4), DATA);
		assertEquals(791_108.4, keyed.row("PERI").lapis().get(2).pristine(), 0.5);
		assertEquals(818_920.9, keyed.row("JASP").lapis().get(0).pristine(), 0.5);
		assertEquals(791_108.4 + 2_989_000 - 3_213_703.1, keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), 0.5);
		assertEquals(791_108.4 + 2_989_000 - 3_705_229.4, keyed.keyGain(keyed.row("PERI"), 2, "Umber"), 0.5);
		assertNull(guide.keyGain(guide.row("PERI"), 2, "Umber"), "no key price");
		// each corpse adds the same flawed share, so same gain at every count
		for (int k = 0; k <= 4; k++) assertEquals(keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), keyed.keyGain(keyed.row("PERI"), k, "Tungsten"), 1e-6);
		// tungsten +566k green on the 300k key band (yellow on 1M), umber +75k yellow
		assertEquals(300_000, keyed.keyBand());
		assertEquals("§a", GuideText.colour(keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), keyed.keyBand()));
		assertEquals("§e", GuideText.colour(keyed.keyGain(keyed.row("PERI"), 2, "Umber"), keyed.keyBand()));
		assertEquals("§e", GuideText.colour(keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), keyed.band()));
		// red < 0, yellow < band, green from band
		assertEquals("§c", GuideText.colour(-1, 1_000_000));
		assertEquals("§e", GuideText.colour(0, 1_000_000));
		assertEquals("§e", GuideText.colour(999_999, 1_000_000));
		assertEquals("§a", GuideText.colour(1_000_000, 1_000_000));
		// plain words
		assertEquals("2 Lapis", GuideText.lapis(2));
		assertEquals("Always", GuideText.from(0));
		assertEquals("3 Lapis", GuideText.from(3));
		assertEquals("4 Lapis", GuideText.from(4));
		assertEquals("§7Never", GuideText.campfire(guide.row("JASP"), guide.band()));
		ShaftModel.Guide freeFire = ShaftModel.run(numbers(nick(), "PERI"), PRICES, 0.0, DATA);
		// campfire = 1st green count too (nick 11-26). free one: +445k at 0 is yellow, over 1M from 2 (+1.02M)
		assertEquals("§a2 Lapis", GuideText.campfire(freeFire.row("JASP"), freeFire.band()));
		assertEquals("§aAlways", GuideText.campfire(freeFire.row("JASP"), 400_000));
		// mine from = 1st green cell (nick 11-26). peridot +579k at 1 lapis is yellow, +1.37M at 2. jasper +997k at 1
		assertEquals("§a2 Lapis", GuideText.mineFrom(guide.row("PERI")));
		assertEquals("§a2 Lapis", GuideText.mineFrom(guide.row("JASP")));
		assertEquals("§cSkip", GuideText.mineFrom(guide.row("JADE")));
		Map<NumberId, Double> lowBand = nick();
		lowBand.put(NumberId.CLOSE_CALL, 150_000.0);
		assertEquals("§aAlways", GuideText.mineFrom(ShaftModel.run(numbers(lowBand, "PERI"), PRICES, CAMPFIRE, DATA).row("JASP")));
		// key corpse in a skipped shaft: loot - key, no pristine
		assertEquals(2_989_000 - 3_213_703.1, keyed.keyGainSkipped("Tungsten"), 0.5);
		assertNull(guide.keyGainSkipped("Tungsten"), "no key price");
		// ruby w/ a free campfire stays under the band (+72k at 4)
		assertEquals("§7Never", GuideText.campfire(freeFire.row("RUBY"), freeFire.band()));
		// none over 2M: never green
		assertEquals("§7Never", GuideText.campfire(freeFire.row("JASP"), 2_000_000));
		// campfire at 2.81M never pays for him. free: jasper +445k at 0 lapis,
		// over 1M from 2 (+1.02M), ruby only +72k at 4
		assertNull(guide.row("JASP").campfireFrom(guide.band()));
		ShaftModel.Guide free = ShaftModel.run(numbers(nick(), "PERI"), PRICES, 0.0, DATA);
		assertEquals(2, free.row("JASP").campfireFrom(free.band()));
		assertEquals(0, free.row("JASP").campfireFrom(0));
		assertEquals(4, free.row("RUBY").campfireFrom(0));
		// green from 1st count >= close call band
		// 0 + 0 typed: no div by 0 (review 1.4)
		Map<NumberId, Double> noLoop = nick();
		noLoop.put(NumberId.SPAWN, 0.0);
		noLoop.put(NumberId.NOT_MINING, 0.0);
		assertEquals(true, Double.isFinite(ShaftModel.run(numbers(noLoop, "PERI"), PRICES, CAMPFIRE, DATA).leaving()));
		assertEquals(2, guide.row("JASP").mineFrom());
		assertEquals(2, guide.row("PERI").mineFrom());
		assertNull(guide.row("JADE").mineFrom());
	}

	@Test
	void noSpawnGemIsEvenOdds() {
		ShaftModel.Guide guide = ShaftModel.run(numbers(nick(), null), PRICES, CAMPFIRE, DATA);
		assertEquals(57_199_569.4, guide.perHour(guide.leaving()), 1);
		assertEquals(45_286_865.6, guide.perHour(guide.skipAll()), 1);
		assertEquals(56_040_256.7, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.188292, guide.minedShare(), 1e-6);
		assertEquals(0.195230, guide.closeShare(), 1e-6);
		gains(guide, "TOPA", new double[] {-1323872.0, -627487.1, 68897.7, 765282.6, 1461667.5},
				new double[] {-2904293.3, -2657805.7, -2411318.1, -2164830.5, -1918342.9});
	}

	@Test
	void slowPlayer() {
		Map<NumberId, Double> v = nick();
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
		assertEquals(23_590_121.9, guide.perHour(guide.leaving()), 1);
		assertEquals(13_488_016.9, guide.perHour(guide.skipAll()), 1);
		// big gap: most of his cells are yellow
		assertEquals(19_734_520.4, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.157629, guide.minedShare(), 1e-6);
		assertEquals(0.495404, guide.closeShare(), 1e-6);
		assertEquals(200.0, guide.campfire(), 1e-4);
		gains(guide, "JADE", new double[] {-12307.6, 215785.4, 443878.4, 671971.4, 900064.4},
				new double[] {-2668721.6, -2582322.8, -2495923.9, -2409525.1, -2323126.2});
		gains(guide, "RUBY", new double[] {-223519.8, -10489.4, 202540.9, 415571.3, 628601.7},
				new double[] {-2748726.3, -2668032.9, -2587339.6, -2506646.3, -2425953.0});
	}

	private static YourNumbers.LayoutNum layout(double efficiency, double weight) {
		return new YourNumbers.LayoutNum(new Num(efficiency, Source.TRACKED, efficiency, 3, "shafts"), weight, 0, 0);
	}

	// guide_model.py "nick w/ layouts": peridot on 3 layouts, jade on its 1, rest on the one efficiency
	@Test
	void aGemTakesItsLayoutsByHowOftenTheyCome() {
		Map<NumberId, Double> v = nick();
		v.put(NumberId.BACK_MINED, 82.0);
		YourNumbers yours = numbers(v, "PERI").withLayouts(Map.of("PERI_1", layout(0.61, 0.5), "PERI_2", layout(0.66, 0.25),
				"PERI_C", layout(0.70, 0.25), "JADE_1", layout(0.70, 1)));
		ShaftModel.Guide guide = ShaftModel.run(yours, PRICES, CAMPFIRE, DATA);
		// best loop picks per layout since alpha.20 (peridot crystal yes, peridot 1 no)
		assertEquals(55_467_806.2, guide.perHour(guide.leaving()), 1);
		assertEquals(54_701_871.5, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.221597, guide.minedShare(), 1e-6);
		assertEquals(0.161858, guide.closeShare(), 1e-6);
		double[][] expected = {{-89876.1, 729044.8, 1547965.6, 2366886.5, 3185807.3}, {-565200.7, 219822.3, 1004845.3, 1789868.3, 2574891.3},
				{-1926709.5, -1238782.7, -550856.0, 137070.8, 824997.5}};
		String[] gems = {"JASP", "PERI", "JADE"};
		for (int i = 0; i < gems.length; i++) {
			for (int k = 0; k <= 4; k++) assertEquals(expected[i][k], guide.row(gems[i]).lapis().get(k).gain(), 0.5, gems[i] + " " + k);
		}
		// the shaft u are in: its own layout, vs the same leaving
		double[][] own = {{-1162523.0, -420098.2, 322326.7, 1064751.5, 1807176.4}, {-309205.4, 494074.0, 1297353.3, 2100632.7, 2903912.0},
				{373448.7, 1225411.7, 2077374.6, 2929337.5, 3781300.5}};
		String[] variants = {"1", "2", "C"};
		for (int i = 0; i < variants.length; i++) {
			for (int k = 0; k <= 4; k++) assertEquals(own[i][k], guide.row("PERI", variants[i]).lapis().get(k).gain(), 0.5, variants[i] + " " + k);
		}
		// 1 layout = the gems row. 70% at 8 ticks, not at jaspers 11
		assertEquals(guide.row("JADE").lapis().get(3).gain(), guide.row("JADE", "1").lapis().get(3).gain(), 1e-6);
		assertEquals(0.19 * 0.25, guide.row("PERI", "C").chance(), 1e-9);
		// no number for the layout = its gem
		assertEquals(guide.row("JASP"), guide.row("JASP", "1"));
		assertEquals(guide.row("PERI"), guide.row("PERI", null));
		// the crystal is green from 1l (+1.23M), type 1 only from 3l (+1.06M)
		assertEquals(1, guide.row("PERI", "C").mineFrom());
		assertEquals(3, guide.row("PERI", "1").mineFrom());
	}

	private static YourNumbers.LayoutNum layout(double efficiency, double weight, double route) {
		return new YourNumbers.LayoutNum(new Num(efficiency, Source.TRACKED, efficiency, 3, "shafts"), new Num(route, Source.CALCULATED, null, 0, null),
				weight, 0, 0);
	}

	// guide_model.py "routes": u leave when the route is done
	@Test
	void aShortRouteEndsTheShaftEarly() {
		Map<NumberId, Double> v = nick();
		v.put(NumberId.BACK_MINED, 82.0);
		YourNumbers yours = numbers(v, "PERI").withLayouts(Map.of("CITR_1", layout(0.65, 0.5, 784), "CITR_2", layout(0.65, 0.5, 556),
				"PERI_2", layout(0.66, 1, 1394), "JADE_1", layout(0.64, 1, 1100)));
		ShaftModel.Guide guide = ShaftModel.run(yours, PRICES, CAMPFIRE, DATA);
		assertEquals(55_414_449.6, guide.perHour(guide.leaving()), 1);
		assertEquals(54_550_056.8, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.193016, guide.minedShare(), 1e-6);
		assertEquals(0.144681, guide.closeShare(), 1e-6);
		double[][] expected = {{-1029031.9, -554910.4, -80788.8, 393332.7, 867454.2}, {-297200.2, 506079.2, 1309358.5, 2112637.9, 2915917.2},
				{-2588791.1, -2069852.1, -1550913.1, -1031974.1, -513035.1}};
		String[] gems = {"CITR", "PERI", "JADE"};
		for (int i = 0; i < gems.length; i++) {
			for (int k = 0; k <= 4; k++) assertEquals(expected[i][k], guide.row(gems[i]).lapis().get(k).gain(), 0.5, gems[i] + " " + k);
		}
		// citrine 1: 784 blocks are done after 9:11, he took 9:45 and 8:21 (research/17 s9)
		assertEquals(550.978, guide.row("CITR", "1").lapis().getFirst().seconds(), 0.001);
		assertEquals(411.683, guide.row("CITR", "2").lapis().getFirst().seconds(), 0.001);
		assertEquals(223368.2, guide.row("CITR", "1").lapis().get(2).gain(), 0.5);
		assertEquals(8504.2, guide.row("CITR", "2").lapis().get(3).gain(), 0.5);
		// a route he never finishes changes nothing
		assertEquals(755, guide.row("PERI", "2").lapis().getFirst().seconds(), 1e-9);
		// no campfire on a route thats done b4 the freeze: only its cost
		assertEquals(-CAMPFIRE, guide.row("CITR").lapis().get(4).campfire(), 1e-6);
		assertEquals(-1719009.0, guide.row("PERI").lapis().get(4).campfire(), 0.5);
	}

	// guide_model.py "every gem on a layout", numbers from b4 0.28.0-alpha.34 (lost ticks 2):
	// ticks lost per block cancel out when every gem has a layout, so no cell moved
	@Test
	void everyGemOnALayoutMovesNoCell() {
		Map<NumberId, Double> v = nick();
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
		assertEquals(55_511_369.8, guide.perHour(guide.leaving()), 1);
		assertEquals(53_234_111.0, guide.perHour(guide.greenOnly()), 1);
		assertEquals(0.125591, guide.minedShare(), 1e-6);
		assertEquals(0.218488, guide.closeShare(), 1e-6);
		gains(guide, "JASP", new double[] {341980.6, 1192398.4, 2042816.2, 2893234.1, 3743651.9},
				new double[] {-2026426.2, -1725418.1, -1424410.0, -1123402.0, -822393.9});
		gains(guide, "PERI", new double[] {-575002.5, 210020.5, 995043.5, 1780066.5, 2565089.5},
				new double[] {-2350995.2, -2073133.9, -1795272.5, -1517411.1, -1239549.8});
		gains(guide, "TOPA", new double[] {-916534.9, -155868.4, 604798.2, 1365464.7, 2126131.3},
				new double[] {-2471881.7, -2202641.4, -1933401.1, -1664160.7, -1394920.4});
		gains(guide, "SAPP", new double[] {-2013549.6, -1421220.2, -828890.7, -236561.3, 355768.1},
				new double[] {-2810000.0, -2810000.0, -2810000.0, -2810000.0, -2810000.0});
		gains(guide, "JADE", new double[] {-2607381.6, -2088442.6, -1569503.6, -1050564.6, -531625.6},
				new double[] {-2810000.0, -2810000.0, -2810000.0, -2810000.0, -2810000.0});
		gains(guide, "RUBY", new double[] {-3218799.9, -2622319.8, -2025839.7, -1429359.6, -832879.4},
				new double[] {-3286775.7, -3075649.6, -2864523.6, -2653397.6, -2442271.6});
	}

	@Test
	void gemLayouts() {
		// koenigs public routes (research/20 sheet)
		assertEquals(1346, DATA.layout("CITR_1").route());
		assertEquals(1250, DATA.layout("PERI_C").route());
		assertEquals(1.079, DATA.layout("TOPA_1").card().moves());
		for (GameData.Layout layout : DATA.layouts()) assertEquals(true, layout.card() != null, layout.id());
		assertEquals("PERI", DATA.layout("PERI_2").gem());
		assertEquals("2", DATA.layout("PERI_2").variant());
		assertEquals(24, DATA.layouts().size());
		assertEquals(3, DATA.layoutsOf("PERI").size());
		assertNull(DATA.layout("TUNG_1"));
		assertNull(DATA.layout(null));
		for (GameData.Gem gem : DATA.gems()) assertEquals(false, DATA.layoutsOf(gem.code()).isEmpty(), gem.code());
	}

	@Test
	void aGemWithoutAPriceIsLeftOut() {
		Map<String, Double> prices = new HashMap<>(PRICES);
		prices.remove("RUBY");
		ShaftModel.Guide guide = ShaftModel.run(numbers(nick(), "PERI"), prices, CAMPFIRE, DATA);
		assertNull(guide.row("RUBY").perFine());
		assertNull(guide.row("RUBY").mineFrom());
		// ruby never worth mining lol, leaving unchanged
		assertEquals(58_229_708.1, guide.perHour(guide.leaving()), 1);
	}
}
