package dev.skysurveyor.calc;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftId;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.settings.Settings;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// review-calc-stability slice 1: a broken build is no table, not a red one
class GuideRunTest {
	private static final YourNumbers NICK = ShaftModelTest.numbers(ShaftModelTest.nick(), "PERI");
	// made up
	private static final Map<String, ItemPrice> PRICES = Map.of("FINE_JADE_GEM", new ItemPrice(26_000.0, 28_000.0, null, 2_400.0),
			"FLAWLESS_JADE_GEM", new ItemPrice(2_100_000.0, 2_400_000.0, null));

	private static ShaftModel.Guide model(YourNumbers numbers) {
		return ShaftModel.run(numbers, ShaftModelTest.PRICES, 2_810_000.0, GameData.defaults());
	}

	private static YourNumbers with(NumberId id, double value) {
		return NICK.withNum(id, new Num(value, Source.TRACKED, value, 1, "shafts"));
	}

	private static String failure(YourNumbers numbers) {
		return assertThrows(IllegalStateException.class, () -> GuideRun.check(model(numbers), numbers)).getMessage();
	}

	@Test
	void goodNumbersPass() {
		assertDoesNotThrow(() -> GuideRun.check(model(NICK), NICK));
		// no limit = an infinite route, meant
		YourNumbers route = NICK.withLayouts(Map.of("PERI_1", new YourNumbers.LayoutNum(new Num(0.55, Source.SET, null, 0, null), 0.5, 0, 0)));
		assertDoesNotThrow(() -> GuideRun.check(model(route), route));
	}

	@Test
	void aNanFailsTheBuildAndSaysWhich() {
		// was: every cell red, +0
		assertEquals(Verdict.State.SKIP, Verdict.State.of(model(with(NumberId.EFFICIENCY, Double.NaN)).row("PERI").lapis().getFirst().gain(), 1));
		assertEquals("Calculator gave leaving NaN, inputs not finite: EFFICIENCY NaN (TRACKED)", failure(with(NumberId.EFFICIENCY, Double.NaN)));
		assertEquals("Calculator gave leaving NaN, inputs not finite: SPAWN NaN (TRACKED), COINS_PER_SPAWN NaN (TRACKED)",
				failure(with(NumberId.COINS_PER_SPAWN, Double.NaN).withNum(NumberId.SPAWN, new Num(Double.NaN, Source.TRACKED, null, 1, "spawns"))));
	}

	@Test
	void negativeCoinsFailToo() {
		assertEquals("Calculator gave Jasper 0 Lapis coins", failure(with(NumberId.GEMS_PER_BLOCK, -110)).replaceAll(" -.*", ""));
	}

	// whole build: 0 ticks = infinite blocks
	@Test
	void theWholeBuildFails() {
		PriceRules rules = new PriceRules(PRICES::get, Settings.DEFAULTS.money(), ItemIds.bundled(Map.of()), TextPatterns.defaults());
		assertNotNull(run(Map.of(), rules).guide());
		String message = assertThrows(IllegalStateException.class, () -> run(Map.of("ticks_3000", 0.0), rules)).getMessage();
		assertTrue(message.startsWith("Calculator gave leaving"), message);
	}

	private static GuideRun.Result run(Map<String, Double> typed, PriceRules rules) {
		GuideRun.Setup setup = new GuideRun.Setup(typed, KeyLoot.PRISTINE_ONLY, StatsRange.ALL_TIME, 0, null, null, 0, 0);
		return GuideRun.run(List.of(), List.of(), List.of(), setup, e -> null, e -> null, rules);
	}

	@Test
	void noVerdictAfterAFailedBuild() {
		LiveGuide live = new LiveGuide(Runnable::run);
		try {
			LiveGuide.Snapshot snapshot = new LiveGuide.Snapshot(null, 0, List.of(), List.of(), List.of(), null, null);
			LiveGuide.Built good = new LiveGuide.Built(NICK, model(NICK), PastShafts.Check.NONE, Set.of(), GuideProgress.DONE, null, null, null,
					TunnelNumbers.NONE);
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

	// like the hud + entry title
	private static Verdict verdict(LiveGuide live) {
		return Verdict.of(live.verdictGuide(), live.cachedNumbers(), new ShaftId("PERI_1", "PERI", "1"), List.of(new Corpse("Lapis", false)));
	}
}
