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

// against Docs/research/calc-prototype/guide_model.py (2026-11-25), the same model written apart in python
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
		v.put(NumberId.PER_CORPSE, 1.0);
		v.put(NumberId.LOST_TICKS, 2.0);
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
		// the same as after a skip = the model from before the way back was counted, guide_model.py w/o "back"
		v.put(NumberId.BACK_MINED, 27.0);
		v.put(NumberId.CLOSE_CALL, 1_000_000.0);
		v.put(NumberId.KEY_CLOSE_CALL, 300_000.0);
		// research/16: wiki table at his prices, 5.80 rolls
		v.put(NumberId.KEY_LOOT, 2_989_000.0);
		v.put(NumberId.EXTRA_ROLL, 0.302);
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

	// guide_model.py "nick, 82 s back" (2026-11-26): a mined shaft takes its time inside + 82 s, not + the 27 s of a skip
	@Test
	void theWayBackAfterAMinedShaftCounts() {
		Map<NumberId, Double> v = nick();
		v.put(NumberId.BACK_MINED, 82.0);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(755 + 82 - 27, guide.away());
		assertEquals(54_933_685.8, guide.perHour(guide.leaving()), 1);
		assertEquals(49_175_333.8, guide.perHour(guide.jasperOnly()), 1);
		assertEquals(0.370505, guide.minedShare(), 1e-6);
		gains(guide, "JASP", new double[] {30301.0, 736267.3, 1442233.5, 2148199.8, 2854166.0},
				new double[] {-2143959.5, -1894080.5, -1644201.6, -1394322.6, -1144443.6});
		gains(guide, "PERI", new double[] {-359691.8, 322298.2, 1004288.3, 1686278.3, 2368268.3},
				new double[] {-2281998.7, -2040606.2, -1799213.7, -1557821.1, -1316428.6});
		gains(guide, "JADE", new double[] {-2680323.4, -2141002.6, -1601681.7, -1062360.9, -523040.0},
				new double[] {-3103393.6, -2912499.2, -2721604.9, -2530710.6, -2339816.3});
	}

	@Test
	void nicksNumbers() {
		ShaftModel.Guide guide = ShaftModel.run(numbers(nick(), "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(57_652_526.8, guide.perHour(guide.leaving()), 1);
		assertEquals(49_975_012.9, guide.perHour(guide.jasperOnly()), 1);
		assertEquals(0.379413, guide.minedShare(), 1e-6);
		assertEquals(241.75, guide.campfire(), 1e-4);
		assertArrayEquals(new double[] {0.096136, 0.339285, 0.38861, 0.156581, 0.019388}, guide.lapisChance(), 1e-6);
		gains(guide, "JASP", new double[] {299364.3, 1005330.5, 1711296.8, 2417263.0, 3123229.3},
				new double[] {-2326537.2, -2076658.3, -1826779.3, -1576900.3, -1327021.3});
		gains(guide, "PERI", new double[] {-90628.5, 591361.5, 1273351.5, 1955341.6, 2637331.6},
				new double[] {-2464576.4, -2223183.9, -1981791.4, -1740398.9, -1499006.3});
		gains(guide, "TOPA", new double[] {-1461331.3, -863610.1, -265889.0, 331832.2, 929553.3},
				new double[] {-2949741.0, -2738175.7, -2526610.4, -2315045.1, -2103479.8});
		gains(guide, "JADE", new double[] {-2411260.2, -1871939.3, -1332618.4, -793297.6, -253976.7},
				new double[] {-3285971.3, -3095077.0, -2904182.7, -2713288.3, -2522394.0});
		gains(guide, "RUBY", new double[] {-3351526.4, -2870011.8, -2388497.2, -1906982.6, -1425467.9},
				new double[] {-3618781.5, -3448347.9, -3277914.2, -3107480.6, -2937047.0});
		// key corpse: pristine on the whole shaft (guide_model.py) + loot - key, keys at insta-buy (research/16)
		ShaftModel.Guide keyed = ShaftModel.run(numbers(nick(), "PERI"), PRICES, CAMPFIRE,
				Map.of("Tungsten", 3_213_703.1, "Umber", 3_705_229.4), DATA);
		assertEquals(681_990.0, keyed.row("PERI").lapis().get(2).pristine(), 0.5);
		assertEquals(705_966.3, keyed.row("JASP").lapis().get(0).pristine(), 0.5);
		assertEquals(681_990.0 + 2_989_000 - 3_213_703.1, keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), 0.5);
		assertEquals(681_990.0 + 2_989_000 - 3_705_229.4, keyed.keyGain(keyed.row("PERI"), 2, "Umber"), 0.5);
		assertNull(guide.keyGain(guide.row("PERI"), 2, "Umber"), "no key price");
		// one more corpse adds the same flawed share whatever was looted before, so a key gains the same at every count
		for (int k = 0; k <= 4; k++) assertEquals(keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), keyed.keyGain(keyed.row("PERI"), k, "Tungsten"), 1e-6);
		// tungsten +457k is green w/ the keys own 300k band (yellow w/ the shafts 1M), umber -34k is a loss: red
		assertEquals(300_000, keyed.keyBand());
		assertEquals("§a", GuideText.colour(keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), keyed.keyBand()));
		assertEquals("§c", GuideText.colour(keyed.keyGain(keyed.row("PERI"), 2, "Umber"), keyed.keyBand()));
		assertEquals("§e", GuideText.colour(keyed.keyGain(keyed.row("PERI"), 2, "Tungsten"), keyed.band()));
		// red under 0, yellow from 0 up to the band, green from the band
		assertEquals("§c", GuideText.colour(-1, 1_000_000));
		assertEquals("§e", GuideText.colour(0, 1_000_000));
		assertEquals("§e", GuideText.colour(999_999, 1_000_000));
		assertEquals("§a", GuideText.colour(1_000_000, 1_000_000));
		// labels the way players write them
		assertEquals("2l", GuideText.lapis(2));
		assertEquals("Always", GuideText.from(0));
		assertEquals("3l+", GuideText.from(3));
		assertEquals("4l", GuideText.from(4));
		assertEquals("§cNever", GuideText.campfire(guide.row("JASP"), guide.band()));
		ShaftModel.Guide freeFire = ShaftModel.run(numbers(nick(), "PERI"), PRICES, 0.0, DATA);
		// a free one pays from the start, +483k: a small gain, so yellow
		assertEquals("§eAlways", GuideText.campfire(freeFire.row("JASP"), freeFire.band()));
		assertEquals("§aAlways", GuideText.campfire(freeFire.row("JASP"), 400_000));
		// mine from = the first count that beats leaving, as the worth mining share counts it. peridot +591k at 1 lapis
		assertEquals("§e1l+", GuideText.mineFrom(guide.row("PERI"), guide.band()));
		assertEquals("§eAlways", GuideText.mineFrom(guide.row("JASP"), guide.band()));
		assertEquals("§aAlways", GuideText.mineFrom(guide.row("JASP"), 250_000));
		assertEquals("§cSkip", GuideText.mineFrom(guide.row("JADE"), guide.band()));
		// a key corpse in a shaft u skip: loot - key, no pristine
		assertEquals(2_989_000 - 3_213_703.1, keyed.keyGainSkipped("Tungsten"), 0.5);
		assertNull(guide.keyGainSkipped("Tungsten"), "no key price");
		// ruby w/ a free campfire still loses at every count (-127k at 4)
		assertEquals("§cNever", GuideText.campfire(freeFire.row("RUBY"), freeFire.band()));
		// none over a 2M band, but above 0 from the start: yellow
		assertEquals("§eAlways", GuideText.campfire(freeFire.row("JASP"), 2_000_000));
		// a campfire at 2.81M never pays for him. a free one: the numbers above + 2.81M, so jasper +483k at 0 lapis and
		// over the 1M band from 3 (+1.23M), ruby still loses at 4 (-127k)
		assertNull(guide.row("JASP").campfireFrom(guide.band()));
		ShaftModel.Guide free = ShaftModel.run(numbers(nick(), "PERI"), PRICES, 0.0, DATA);
		assertEquals(3, free.row("JASP").campfireFrom(free.band()));
		assertEquals(0, free.row("JASP").campfireFrom(0));
		assertNull(free.row("RUBY").campfireFrom(0));
		// green from the first lapis count at or above the close call band
		assertEquals(1, guide.row("JASP").mineFrom());
		assertEquals(2, guide.row("PERI").mineFrom());
		assertNull(guide.row("JADE").mineFrom());
	}

	@Test
	void noSpawnGemIsEvenOdds() {
		ShaftModel.Guide guide = ShaftModel.run(numbers(nick(), null), PRICES, CAMPFIRE, DATA);
		assertEquals(56_673_054.8, guide.perHour(guide.leaving()), 1);
		assertEquals(50_488_091.6, guide.perHour(guide.jasperOnly()), 1);
		assertEquals(0.317101, guide.minedShare(), 1e-6);
		gains(guide, "TOPA", new double[] {-1255914.3, -658193.1, -60471.9, 537249.2, 1134970.4},
				new double[] {-2883966.7, -2672401.4, -2460836.1, -2249270.9, -2037705.6});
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
		v.put(NumberId.LOST_TICKS, 1.0);
		v.put(NumberId.EXTRA_CORPSE, 0.25);
		v.put(NumberId.LAPIS_SHARE, 0.5);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, null), PRICES, CAMPFIRE, DATA);
		assertEquals(23_244_823.4, guide.perHour(guide.leaving()), 1);
		assertEquals(16_605_748.9, guide.perHour(guide.jasperOnly()), 1);
		assertEquals(0.653033, guide.minedShare(), 1e-6);
		assertEquals(200.0, guide.campfire(), 1e-4);
		gains(guide, "JADE", new double[] {-39296.6, 152138.0, 343572.6, 535007.1, 726441.7},
				new double[] {-2681560.6, -2609047.5, -2536534.5, -2464021.4, -2391508.3});
		gains(guide, "RUBY", new double[] {-260135.5, -82277.8, 95579.9, 273437.6, 451295.2},
				new double[] {-2765211.8, -2697841.4, -2630471.1, -2563100.7, -2495730.4});
	}

	@Test
	void aGemWithoutAPriceIsLeftOut() {
		Map<String, Double> prices = new HashMap<>(PRICES);
		prices.remove("RUBY");
		ShaftModel.Guide guide = ShaftModel.run(numbers(nick(), "PERI"), prices, CAMPFIRE, DATA);
		assertNull(guide.row("RUBY").perFine());
		assertNull(guide.row("RUBY").mineFrom());
		// ruby was never worth mining, so leaving stays the same
		assertEquals(57_652_526.8, guide.perHour(guide.leaving()), 1);
	}
}
