package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShaftModelTest {
	private static final GameData DATA = GameData.defaults();
	static final Map<String, Double> PRICES = Map.ofEntries(Map.entry("JASP", 3_180_000 / 80.0), Map.entry("ONYX", 38_400.0),
			Map.entry("PERI", 38_400.0), Map.entry("CITR", 38_400.0), Map.entry("AQUA", 38_400.0), Map.entry("TOPA", 32_000.0),
			Map.entry("AMBE", 2_220_000 / 80.0), Map.entry("SAPP", 2_150_000 / 80.0), Map.entry("AMET", 2_120_000 / 80.0),
			Map.entry("JADE", 25_600.0), Map.entry("OPAL", 25_600.0), Map.entry("RUBY", 1_700_000 / 80.0));
	static final double CAMPFIRE = 2_810_000;

	static Map<NumberId, Double> player() {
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
		v.put(NumberId.BACK_MINED, 27.0);
		v.put(NumberId.CLOSE_CALL, 1_000_000.0);
		v.put(NumberId.KEY_CLOSE_CALL, 300_000.0);
		v.put(NumberId.KEY_LOOT, 2_989_000.0);
		v.put(NumberId.EXTRA_ROLL, 0.302);
		v.put(NumberId.REFINED_MIND, 5.0);
		v.put(NumberId.GLOSSY_FORTUNE, 10.0);
		v.put(NumberId.STEP_CLOSE, 0.875);
		v.put(NumberId.STEP_MOVES, 0.985);
		v.put(NumberId.PRISTINE_PER_CORPSE, 1.0);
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
		return new YourNumbers(nums, spawnGem, YourNumbers.PerState.NONE);
	}

	private static ShaftModel.Guide playerGuide(double campfire) {
		return ShaftModel.run(numbers(player(), "PERI"), PRICES, campfire, DATA);
	}

	@Test
	void theSpawnGemTakesItsShareOfTheOdds() {
		ShaftModel.Guide guide = playerGuide(CAMPFIRE);
		assertEquals(0.19, guide.row("PERI").chance(), 1e-9);
		assertEquals(0.81 / 16, guide.row("JASP").chance(), 1e-9);
	}

	@Test
	void theWayBackIsTimeAway() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.BACK_MINED, 82.0);
		assertEquals(755 + 82 - 27, ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA).away(), 1e-9);
	}

	@Test
	void aKeyGainIsTheSameAtAnyLapis() {
		ShaftModel.Guide keyed = ShaftModel.run(numbers(player(), "PERI"), PRICES, CAMPFIRE, Map.of("Tungsten", 3_213_703.1, "Umber", 3_705_229.4), MetalCorpses.NONE, DATA);
		ShaftModel.Row peridot = keyed.row("PERI");
		double tungsten = keyed.keyGain(peridot, 2, "Tungsten");
		for (int k = 0; k <= 4; k++) assertEquals(tungsten, keyed.keyGain(peridot, k, "Tungsten"), 1e-6);
		assertEquals(2_989_000 - 3_213_703.1, keyed.keyGainSkipped("Tungsten"), 0.5);
		assertEquals(300_000, keyed.keyBand());
		assertEquals(Verdict.State.MINE, Verdict.State.of(tungsten, keyed.keyBand()));
		assertEquals(Verdict.State.SKIP, Verdict.State.of(keyed.keyGain(peridot, 2, "Umber"), keyed.keyBand()));
		assertEquals(Verdict.State.CLOSE, Verdict.State.of(tungsten, keyed.yellowUpTo()));
	}

	@Test
	void noKeyPriceIsNoKeyGain() {
		ShaftModel.Guide guide = playerGuide(CAMPFIRE);
		assertNull(guide.keyGain(guide.row("PERI"), 2, "Umber"));
		assertNull(guide.keyGainSkipped("Tungsten"));
	}

	@Test
	void stateFollowsTheBand() {
		assertEquals(Verdict.State.SKIP, Verdict.State.of(-1, 1_000_000));
		assertEquals(Verdict.State.CLOSE, Verdict.State.of(0, 1_000_000));
		assertEquals(Verdict.State.CLOSE, Verdict.State.of(999_999, 1_000_000));
		assertEquals(Verdict.State.MINE, Verdict.State.of(1_000_000, 1_000_000));
	}

	@Test
	void aLowerBandMinesSooner() {
		assertEquals(1, playerGuide(CAMPFIRE).row("JASP").mineFrom());
		Map<NumberId, Double> v = player();
		v.put(NumberId.CLOSE_CALL, 250_000.0);
		assertEquals(0, ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA).row("JASP").mineFrom());
	}

	@Test
	void campfireFromFollowsItsPriceAndBand() {
		ShaftModel.Guide paid = playerGuide(CAMPFIRE);
		assertNull(paid.row("JASP").campfireFrom(paid::band));
		ShaftModel.Guide free = playerGuide(0);
		assertEquals(3, free.row("JASP").campfireFrom(free::band));
		assertNull(free.row("RUBY").campfireFrom(free::band));
		assertEquals(0, free.row("JASP").campfireFrom(s -> 400_000));
		assertNull(free.row("JASP").campfireFrom(s -> 2_000_000));
		assertEquals(0, free.row("JASP").campfireFrom(s -> 0));
		assertEquals(4, free.row("RUBY").campfireFrom(s -> 0));
	}

	@Test
	void aLoopWithoutTimeStaysFinite() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.SPAWN, 0.0);
		v.put(NumberId.NOT_MINING, 0.0);
		assertEquals(true, Double.isFinite(ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA).leaving()));
	}

	@Test
	void aLayoutRowIsItsShareOfTheGem() {
		YourNumbers yours = numbers(player(), "PERI").withLayouts(Map.of("PERI_1", layout(0.61, 0.5), "PERI_2", layout(0.66, 0.25),
				"PERI_C", layout(0.70, 0.25), "JADE_1", layout(0.70, 1)));
		ShaftModel.Guide guide = ShaftModel.run(yours, PRICES, CAMPFIRE, DATA);
		assertEquals(guide.row("JADE").lapis().get(3).gain(), guide.row("JADE", "1").lapis().get(3).gain(), 1e-6);
		assertEquals(0.19 * 0.25, guide.row("PERI", "C").chance(), 1e-9);
		assertEquals(guide.row("JASP"), guide.row("JASP", "1"));
		assertEquals(guide.row("PERI"), guide.row("PERI", null));
	}

	@Test
	void aRouteShorterThanTheFreezeEndsTheShaft() {
		YourNumbers yours = numbers(player(), "PERI").withLayouts(Map.of("CITR_1", layout(0.65, 0.5, 784), "CITR_2", layout(0.65, 0.5, 556),
				"PERI_2", layout(0.66, 1, 1394)));
		ShaftModel.Guide guide = ShaftModel.run(yours, PRICES, CAMPFIRE, DATA);
		assertEquals(755, guide.row("PERI", "2").lapis().getFirst().seconds(), 1e-9);
		assertEquals(-CAMPFIRE, guide.row("CITR").lapis().get(4).campfire(), 1e-6);
	}

	@Test
	void lapisInWords() {
		ShaftModel.Guide guide = playerGuide(0);
		assertEquals("Always", GuideText.from(MetalCorpses.NONE, 0));
		assertEquals("3 Lapis", GuideText.from(MetalCorpses.NONE, 3));
		assertEquals("§a2 Lapis", GuideText.mineFrom(guide, guide.row("PERI")));
		assertEquals("§cSkip", GuideText.mineFrom(guide, guide.row("JADE")));
		assertEquals("§a3 Lapis", GuideText.campfire(guide, guide.row("JASP")));
		assertEquals("§7Never", GuideText.campfire(guide, guide.row("RUBY")));
	}

	static YourNumbers.LayoutNum layout(double efficiency, double weight) {
		return layout(new Num(efficiency, Source.TRACKED, efficiency, 3, "shafts"), weight);
	}

	static YourNumbers.LayoutNum layout(Num efficiency, double weight) {
		return new YourNumbers.LayoutNum(efficiency, new Num(0, Source.CALCULATED, null, 0, null), weight, 0, 0, null);
	}

	static YourNumbers.LayoutNum layout(double efficiency, double weight, double route) {
		return new YourNumbers.LayoutNum(new Num(efficiency, Source.TRACKED, efficiency, 3, "shafts"), new Num(route, Source.CALCULATED, null, 0, null),
				weight, 0, 0, null);
	}

	@Test
	void gemLayouts() {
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
		ShaftModel.Guide guide = ShaftModel.run(numbers(player(), "PERI"), prices, CAMPFIRE, DATA);
		assertNull(guide.row("RUBY").perFine());
		assertNull(guide.row("RUBY").mineFrom());
		assertEquals(57_552_604.3, guide.perHour(guide.leaving()), 1);
	}

	@Test
	void theBandIsAShareOfTheCoins() {
		Map<NumberId, Double> v = player();
		v.put(NumberId.CLOSE_CALL, 0.05);
		ShaftModel.Guide guide = ShaftModel.run(numbers(v, "PERI"), PRICES, CAMPFIRE, DATA);
		ShaftModel.Shaft one = guide.row("PERI").lapis().get(1);
		assertEquals(0.05 * one.coins(), guide.band(one), 1e-6);
		assertEquals("5% of its coins", GuideText.yellowUpTo(guide));
		for (ShaftModel.Row row : guide.rows()) {
			Integer first = null;
			for (int k = 4; k >= 0; k--) if (row.lapis().get(k).gain() >= 0.05 * row.lapis().get(k).coins()) first = k;
			assertEquals(first, row.mineFrom(), row.gem().code());
		}
		ShaftModel.Guide coins = ShaftModel.run(numbers(player(), "PERI"), PRICES, CAMPFIRE, DATA);
		assertEquals(coins.leaving(), guide.leaving(), 1e-12);
		assertEquals(1_000_000, coins.band(one), 1e-9);
		assertEquals("1.0M", GuideText.yellowUpTo(coins));
	}

	@Test
	void theShareCountsEachLayoutLikeTheHud() {
		Num slow = new Num(0.62, Source.SET, null, 0, null);
		Num fast = new Num(0.68, Source.SET, null, 0, null);
		Map<NumberId, Double> v = player();
		v.put(NumberId.CLOSE_CALL, 0.05);
		YourNumbers yours = numbers(v, "PERI").withLayouts(Map.of("PERI_1", layout(slow, 0.5), "PERI_2",
				layout(fast, 0.5)));
		ShaftModel.Guide guide = ShaftModel.run(yours, Map.of("PERI", PRICES.get("PERI")), CAMPFIRE, DATA);
		double green = 0;
		double yellow = 0;
		boolean split = false;
		for (int k = 0; k <= ShaftModel.MAX_CORPSES; k++) {
			Verdict.State[] states = new Verdict.State[2];
			for (int i = 0; i < 2; i++) {
				ShaftModel.Row row = guide.row("PERI", String.valueOf(i + 1));
				ShaftModel.Shaft shaft = row.lapis().get(k);
				states[i] = Verdict.State.of(shaft.gain(), guide.band(shaft));
				double share = row.chance() * guide.chance()[k];
				if (states[i] == Verdict.State.MINE) green += share;
				if (states[i] == Verdict.State.CLOSE) yellow += share;
			}
			if (states[0] != states[1]) split = true;
		}
		assertEquals(true, split, "layouts on both sides of the line");
		assertEquals(green, guide.minedShare(), 1e-12);
		assertEquals(yellow, guide.closeShare(), 1e-12);
	}
}
