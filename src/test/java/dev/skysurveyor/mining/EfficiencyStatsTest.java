package dev.skysurveyor.mining;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.journal.PersonalBests.Def;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Valuer;

import static dev.skysurveyor.journal.EntryBuilder.entry;
import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EfficiencyStatsTest {
	private static JournalEntry shaft(String id, int percent, long seconds) {
		int blocks = (int) Math.round(seconds * 20 / 13.0 * percent / 100);
		return entry().shaftId(id).mining(stats().millis(seconds * 1000).setup(30_000).blocks(blocks).spread(0).ticks(13.0).noBoost().blockTicks(null)
				.build()).build();
	}

	private static final List<JournalEntry> ENTRIES = List.of(shaft("JASP_1", 70, 700), shaft("JADE_1", 62, 700), shaft("JASP_C", 66, 700),
			shaft("JASP_C", 68, 700), entry().shaftId("TOPA_1").build(), shaft("RUBY_1", 90, 20), shaft("JADE_1", 40, 200));

	@Test
	void nothingMined() {
		assertSame(EfficiencyStats.Summary.NONE, EfficiencyStats.of(List.of(entry().shaftId("TOPA_1").build())));
	}

	@Test
	void medianOverShaftsWithANumber() {
		EfficiencyStats.Summary summary = EfficiencyStats.of(ENTRIES);
		assertEquals(5, summary.all().shafts());
		assertEquals(0.66, summary.all().median(), 0.005);
		assertEquals(13.0, summary.all().ticks());
	}

	@Test
	void perTypeBestFirstWithVariants() {
		List<EfficiencyStats.Type> types = EfficiencyStats.of(ENTRIES).types();
		assertEquals(List.of("JASP", "JADE"), types.stream().map(EfficiencyStats.Type::type).toList());
		EfficiencyStats.Type jasper = types.getFirst();
		assertEquals(3, jasper.all().shafts());
		assertEquals(0.68, jasper.all().median(), 0.005);
		assertEquals(List.of("1", "C"), List.copyOf(jasper.variants().keySet()));
		assertEquals(0.67, jasper.variants().get("C").median(), 0.005, "even count = middle two");
		assertEquals(0.51, types.get(1).all().median(), 0.005);
	}

	@Test
	void personalBestNeedsFiveMinutesOfMining() {
		Def def = new Def("shaft_efficiency", null, null, null);
		PersonalBests.Result best = PersonalBests.best(def, ENTRIES, List.of(), new SessionMoney(Valuer.ofNets(e -> null, m -> null), Excluded.NONE));
		assertEquals(0.70, best.value(), 0.005);
		assertEquals("JASP_1", best.entry().shaftId());
		assertNull(Efficiency.record(ENTRIES.get(6).mining()));
		assertNull(PersonalBests.best(def, List.of(ENTRIES.get(5), ENTRIES.get(6)), List.of(), new SessionMoney(Valuer.ofNets(e -> null, m -> null), Excluded.NONE)).value());
		assertEquals("70%", dev.skysurveyor.hud.HudData.pbText(def, best, 1));
	}

	@Test
	void usualIsTheMiddleOfEachType() {
		Map<String, Double> usual = EfficiencyStats.usual(ENTRIES);
		assertEquals(0.68, usual.get("JASP"), 0.005);
		assertEquals(0.51, usual.get("JADE"), 0.005);
		assertNull(usual.get("TOPA"));
	}

	@Test
	void slowAtFifteenPointsUnder() {
		assertTrue(EfficiencyStats.slow(0.68, 0.85));
		assertTrue(EfficiencyStats.slow(0.70, 0.85));
		assertFalse(EfficiencyStats.slow(0.71, 0.85));
		assertFalse(EfficiencyStats.slow(0.40, null));
		assertFalse(EfficiencyStats.slow(null, 0.85));
	}
}
