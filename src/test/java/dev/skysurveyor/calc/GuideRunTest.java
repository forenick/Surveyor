package dev.skysurveyor.calc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftId;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.settings.Settings;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideRunTest {
	private static final YourNumbers PLAYER = ShaftModelTest.numbers(ShaftModelTest.player(), "PERI");
	private static final Map<String, ItemPrice> PRICES = Map.of("FINE_JADE_GEM", new ItemPrice(26_000.0, 28_000.0, null, 2_400.0),
			"FLAWLESS_JADE_GEM", new ItemPrice(2_100_000.0, 2_400_000.0, null));

	private static ShaftModel.Guide model(YourNumbers numbers) {
		return ShaftModel.run(numbers, ShaftModelTest.PRICES, 2_810_000.0, GameData.defaults());
	}

	private static YourNumbers with(NumberId id, double value) {
		return PLAYER.withNum(id, new Num(value, Source.TRACKED, value, 1, "shafts"));
	}

	private static String failure(YourNumbers numbers) {
		return assertThrows(IllegalStateException.class, () -> GuideRun.check(model(numbers), numbers)).getMessage();
	}

	@Test
	void goodNumbersPass() {
		assertDoesNotThrow(() -> GuideRun.check(model(PLAYER), PLAYER));
		YourNumbers route = PLAYER.withLayouts(Map.of("PERI_1", ShaftModelTest.layout(new Num(0.55, Source.SET, null, 0, null), 0.5)));
		assertDoesNotThrow(() -> GuideRun.check(model(route), route));
	}

	@Test
	void aNanFailsTheBuildAndSaysWhich() {
		assertEquals(Verdict.State.SKIP, Verdict.State.of(model(with(NumberId.EFFICIENCY, Double.NaN)).row("PERI").lapis().getFirst().gain(), 1));
		assertEquals("Calculator gave leaving NaN, inputs not finite: EFFICIENCY NaN (TRACKED)", failure(with(NumberId.EFFICIENCY, Double.NaN)));
		assertEquals("Calculator gave leaving NaN, inputs not finite: SPAWN NaN (TRACKED), COINS_PER_SPAWN NaN (TRACKED)",
				failure(with(NumberId.COINS_PER_SPAWN, Double.NaN).withNum(NumberId.SPAWN, new Num(Double.NaN, Source.TRACKED, null, 1, "spawns"))));
	}

	@Test
	void negativeCoinsFailToo() {
		assertEquals("Calculator gave Jasper 0 Lapis coins", failure(with(NumberId.GEMS_PER_BLOCK, -110)).replaceAll(" -.*", ""));
	}

	@Test
	void theWholeBuildFails() {
		PriceRules rules = new PriceRules(PRICES::get, Settings.DEFAULTS.money(), ItemIds.bundled(Map.of()), TextPatterns.defaults());
		assertNotNull(run(Map.of(), rules).guide());
		String message = assertThrows(IllegalStateException.class, () -> run(Map.of("ticks_3000", 0.0), rules)).getMessage();
		assertTrue(message.startsWith("Calculator gave leaving"), message);
	}

	private static GuideRun.Result run(Map<String, Double> typed, PriceRules rules) {
		GuideRun.Setup setup = new GuideRun.Setup(typed, KeyLoot.PRISTINE_ONLY, StatsRange.ALL_TIME, 0, null, null, 0, 0, AverageSpawn.AVERAGE, LeftOut.NONE, false, false);
		return GuideRun.run(List.of(), List.of(), List.of(), setup, e -> null, e -> null, rules);
	}

	private static ShaftModel.Guide allCorpses(KeyLoot choice, Map<String, Double> typed) {
		Map<String, ItemPrice> prices = new HashMap<>(PRICES);
		prices.put("SUSPICIOUS_SCRAP", new ItemPrice(146_312.1, 158_628.6, null));
		prices.put("TUNGSTEN_KEY", new ItemPrice(3_100_000.0, 3_213_703.1, null));
		prices.put("UMBER_KEY", new ItemPrice(3_600_000.0, 3_705_229.4, null));
		PriceRules rules = new PriceRules(prices::get, Settings.DEFAULTS.money(), ItemIds.bundled(Map.of()), TextPatterns.defaults());
		GuideRun.Setup setup = new GuideRun.Setup(typed, choice, StatsRange.ALL_TIME, 0, null, null, 0, 0, AverageSpawn.AVERAGE, LeftOut.NONE, false, true);
		return GuideRun.run(List.of(), List.of(), List.of(), setup, e -> null, e -> null, rules).guide();
	}

	@Test
	void pristineOnlyKeepsAverageLootInTheLoop() {
		ShaftModel.Guide wiki = allCorpses(KeyLoot.WIKI, Map.of());
		ShaftModel.Guide pristine = allCorpses(KeyLoot.PRISTINE_ONLY, Map.of());
		assertTrue(wiki.keyLoot() > 0);
		assertEquals(wiki.leaving(), pristine.leaving(), 1e-9);
		assertEquals(wiki.rows(), pristine.rows());
		assertEquals(-3_213_703.1, pristine.keyGainSkipped("Tungsten"), 1e-6, "the shaft you're in still counts only its Pristine");
	}

	@Test
	void typedKeyLootCountsInTheLoopToo() {
		assertEquals(1_000_000, allCorpses(KeyLoot.PRISTINE_ONLY, Map.of("key_loot", 1_000_000.0)).metal().loot());
	}

	@Test
	void noVerdictAfterAFailedBuild() {
		LiveGuide live = new LiveGuide(Runnable::run, null, null, null, () -> null);
		try {
			LiveGuide.Snapshot snapshot = new LiveGuide.Snapshot(null, 0, List.of(), List.of(), List.of(), null, null, SessionBook.NONE);
			LiveGuide.Built good = new LiveGuide.Built(PLAYER, model(PLAYER), PastShafts.Check.NONE, Set.of(), GuideProgress.DONE, null, null, null,
					TunnelNumbers.NONE, null, null, null, null);
			live.land(snapshot, good);
			assertEquals(Verdict.State.CLOSE, verdict(live).state());
			live.land(snapshot, null);
			assertTrue(live.failed());
			assertNull(verdict(live));
			assertNotNull(live.cachedGuide(), "the tab keeps it, grey");
			live.land(snapshot, good);
			assertEquals(Verdict.State.CLOSE, verdict(live).state());
		} finally {
			live.close();
		}
	}

	private static Verdict verdict(LiveGuide live) {
		return Verdict.of(live.verdictGuide(), live.cachedNumbers(), new ShaftId("PERI_1", "PERI", "1"), List.of(new Corpse("Lapis", false)));
	}

	private static String extras(double keyLoot, Double key, Double campfire) {
		YourNumbers numbers = PLAYER.withNum(NumberId.KEY_LOOT, new Num(keyLoot, Source.SET, null, 0, null));
		ShaftModel.Guide guide = ShaftModel.run(numbers, ShaftModelTest.PRICES, campfire, key == null ? Map.of() : Map.of("Umber", key), MetalCorpses.NONE, GameData.defaults());
		try {
			GuideRun.check(guide, numbers);
			return null;
		} catch (IllegalStateException e) {
			return e.getMessage().replaceAll(", inputs.*", "");
		}
	}

	@Test
	void brokenKeyAndCampfirePricesFailTheBuild() {
		assertNull(extras(3_000_000, 3_700_000.0, 2_810_000.0));
		assertNull(extras(3_000_000, null, null), "no price");
		assertNull(extras(0, 50_000_000.0, 90_000_000.0), "negative gains");
		assertNull(extras(3_000_000, 0.0, 0.0));
		for (double bad : new double[] {-1, Double.NaN, Double.POSITIVE_INFINITY}) {
			assertEquals("Calculator gave Umber key price " + bad, extras(3_000_000, bad, 2_810_000.0));
			assertEquals("Calculator gave campfire cost " + bad, extras(3_000_000, 3_700_000.0, bad));
			assertEquals("Calculator gave key loot " + bad, extras(bad, 3_700_000.0, 2_810_000.0));
		}
	}

	@Test
	void aBrokenKeyOrCampfireGainFailsTheBuild() {
		ShaftModel.Guide good = model(PLAYER);
		ShaftModel.Row row = good.rows().getFirst();
		ShaftModel.Shaft s = row.lapis().getFirst();
		for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY}) {
			assertEquals("campfire gain " + bad, gain(good, row, new ShaftModel.Shaft(s.seconds(), s.fine(), s.gems(), s.other(), s.gain(), bad, s.extraSecond(),
					s.pristine(), s.away(), s.route())));
			assertEquals("key gain " + bad, gain(good, row, new ShaftModel.Shaft(s.seconds(), s.fine(), s.gems(), s.other(), s.gain(), s.campfire(), s.extraSecond(),
					bad, s.away(), s.route())));
		}
	}

	private static String gain(ShaftModel.Guide g, ShaftModel.Row row, ShaftModel.Shaft shaft) {
		ShaftModel.Row broken = new ShaftModel.Row(row.gem(), row.ticks(), row.boostTicks(), row.perFine(), List.of(shaft), row.mineFrom(), row.chance());
		ShaftModel.Guide guide = new ShaftModel.Guide(g.leaving(), g.greenOnly(), g.skipAll(), g.minedShare(), g.closeShare(), g.freeze(), g.campfire(),
				g.yellowUpTo(), List.of(broken), Map.of(), g.chance(), g.campfireCost(), g.keyLoot(), g.keyCosts(), g.keyBand(), g.away(), g.walk(), g.metal());
		return assertThrows(IllegalStateException.class, () -> GuideRun.check(guide, PLAYER)).getMessage()
				.replaceAll("^Calculator gave .* 0 Lapis |, inputs.*", "");
	}
}
