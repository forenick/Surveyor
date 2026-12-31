package dev.skysurveyor.skills;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PowderMeterTest {
	private static final long SESSION = 1_000;
	private static final long SHAFT = 60_000;
	private static final Powder MINING = new Powder(3_837_635, 2_165_919, 57_003_305);
	private static final Powder SPAWNING = new Powder(1_293_539, 7_209_192, 55_093_485);

	private final List<PowderGain> saved = new ArrayList<>();
	private final PowderMeter meter = started(List.of());

	private PowderMeter started(List<PowderGain> file) {
		PowderMeter meter = new PowderMeter(TextPatterns.defaults(), saved::add);
		meter.loaded(file);
		return meter;
	}

	private static List<String> tab(Powder left) {
		return List.of("§r               §3§lInfo", "§9§lPowders:", String.format("§r Mithril: §2%,d", left.mithril()),
				String.format("§r Gemstone: §d%,d", left.gemstone()), String.format("§r Glacite: §b%,d", left.glacite()), "", "§9§lPickaxe Ability:");
	}

	private static Powder glacite(long count) {
		return new Powder(0, 0, count);
	}

	@Test
	void readsTheWidget() {
		TextPatterns patterns = TextPatterns.defaults();
		assertEquals(MINING, PowderMeter.parse(patterns, tab(MINING)));
		assertNull(PowderMeter.parse(patterns, List.of("§9§lPickaxe Ability:")));
		assertNull(PowderMeter.parse(patterns, List.of("§9§lPowders:", "§r Mithril: §23,825,102", "§r Gemstone: §d3,195,030", "")), "no Glacite there");
	}

	@Test
	void corpsePowderFromChatCountsOnce() {
		meter.onTab(tab(MINING), 61_000, SESSION, SHAFT, 0);
		meter.onTab(tab(MINING.plus(new Powder(2, 300, 12_000))), 70_000, SESSION, SHAFT, 10_000);
		assertEquals(new Powder(2, 300, 2_000), meter.session(SESSION), "the shaft going on");
		meter.onShaftSaved(SHAFT, 10_000, 90_000);
		assertEquals(new Powder(2, 300, 2_000), meter.session(SESSION));
		assertEquals(List.of(new PowderGain(90_000, SESSION, SHAFT, new Powder(2, 300, 12_000), 10_000, 0, MINING)), saved);
	}

	@Test
	void aCorpseRightBeforeLeavingShowsUpInTheNextWorld() {
		meter.onTab(tab(MINING), 61_000, SESSION, SHAFT, 0);
		meter.onShaftSaved(SHAFT, 10_000, 90_000);
		meter.onWorldChange(90_100);
		meter.onTab(tab(MINING.plus(glacite(12_500))), 200_000, SESSION, 199_000L, 0);
		assertEquals(glacite(2_500), meter.session(SESSION));
	}

	@Test
	void aShaftWhereTheWidgetNeverShowed() {
		meter.onTab(tab(MINING), 61_000, SESSION, null, 0);
		meter.onWorldChange(62_000);
		meter.onShaftSaved(SHAFT, 20_000, 90_000);
		meter.onWorldChange(90_100);
		meter.onTab(tab(MINING.plus(glacite(24_000))), 100_000, SESSION, null, 0);
		assertEquals(glacite(4_000), meter.session(SESSION));
	}

	@Test
	void closingTheGameRightAfterACorpse() {
		meter.onTab(tab(MINING), 61_000, SESSION, SHAFT, 0);
		meter.onShaftSaved(SHAFT, 10_000, 90_000);
		meter.onWorldChange(90_100);
		PowderMeter next = started(List.copyOf(saved));
		next.onTab(tab(MINING.plus(glacite(12_500))), 9_000_000, null, null, 0);
		assertEquals(glacite(2_500), next.since(0));
	}

	@Test
	void withoutTheWidgetNothingIsSaved() {
		meter.onTab(List.of("§9§lPickaxe Ability:"), 61_000, SESSION, SHAFT, 5_000);
		meter.onShaftSaved(SHAFT, 10_000, 90_000);
		meter.onWorldChange(90_100);
		assertEquals(List.of(), saved);
	}

	@Test
	void aTabListThatIsLateInTheNextShaft() {
		meter.onTab(tab(MINING), 61_000, SESSION, SHAFT, 0);
		meter.onShaftSaved(SHAFT, 10_000, 90_000);
		meter.onWorldChange(90_100);
		meter.onTab(tab(MINING), 200_000, SESSION, 199_000L, 0);
		meter.onTab(tab(MINING.plus(glacite(10_000))), 201_000, SESSION, 199_000L, 0);
		assertEquals(Powder.NONE, meter.session(SESSION));
		meter.onShaftSaved(199_000L, 0, 300_000);
		assertEquals(Powder.NONE, meter.session(SESSION));
	}

	@Test
	void aBrokenLineIsLeftOut() {
		assertTrue(new PowderGain(1, SESSION, 0, glacite(1_000), 1_000, 0, MINING).complete());
		assertFalse(new PowderGain(1, SESSION, 0, glacite(1_000), 10_000, 0, MINING).complete());
		assertFalse(new PowderGain(1, SESSION, 0, glacite(-5), 0, 0, MINING).complete());
	}

	@Test
	void swappingTreesHidesNothing() {
		meter.onTab(tab(SPAWNING), 61_000, SESSION, SHAFT, 0);
		meter.onTab(tab(MINING), 62_000, SESSION, SHAFT, 0);
		assertEquals(Powder.NONE, meter.session(SESSION), "a tree not seen before");
		meter.onTab(tab(MINING.plus(glacite(500))), 63_000, SESSION, SHAFT, 0);
		meter.onWorldChange(64_000);
		meter.onTab(tab(SPAWNING.plus(glacite(800))), 65_000, SESSION, null, 0);
		assertEquals(glacite(800), meter.session(SESSION), "300 came in while the widget didn't show");
		meter.onTab(tab(MINING.plus(glacite(850))), 66_000, SESSION, null, 0);
		assertEquals(glacite(850), meter.session(SESSION));
	}

	@Test
	void swappingTreesNearlyTheSameCountsNothingAgain() {
		Powder other = MINING.plus(glacite(50_000));
		meter.onTab(tab(MINING), 61_000, SESSION, SHAFT, 0);
		for (int i = 0; i < 5; i++) {
			meter.onTab(tab(other), 62_000, SESSION, SHAFT, 0);
			meter.onTab(tab(MINING), 63_000, SESSION, SHAFT, 0);
		}
		assertEquals(glacite(50_000), meter.session(SESSION), "only the first swap, nothing tells it from mining");
	}

	@Test
	void spentPowderIsNoLoss() {
		meter.onTab(tab(MINING), 61_000, SESSION, SHAFT, 0);
		meter.onTab(tab(MINING.minus(glacite(1_000_000))), 62_000, SESSION, SHAFT, 0);
		meter.onTab(tab(MINING.minus(glacite(999_000))), 63_000, SESSION, SHAFT, 0);
		assertEquals(glacite(1_000), meter.session(SESSION));
	}

	@Test
	void aRestartKnowsTheTrees() {
		meter.onTab(tab(SPAWNING), 61_000, SESSION, SHAFT, 0);
		meter.onTab(tab(SPAWNING.plus(glacite(100))), 62_000, SESSION, SHAFT, 0);
		meter.onShaftSaved(SHAFT, 0, 63_000);
		meter.onWorldChange(63_000);
		meter.onTab(tab(MINING), 64_000, SESSION, null, 0);
		meter.onTab(tab(MINING.plus(glacite(20))), 65_000, SESSION, null, 0);
		meter.onWorldChange(66_000);
		PowderMeter next = started(List.copyOf(saved));
		assertEquals(glacite(120), next.session(SESSION));
		next.onTab(tab(SPAWNING.plus(glacite(320))), 9_000_000, 8_000_000L, null, 0);
		assertEquals(glacite(320), next.since(0));
		assertEquals(Powder.NONE, next.session(8_000_000L), "came in before that session started");
	}

	@Test
	void outsideIsSavedOnceAMinute() {
		meter.onTab(tab(MINING), 61_000, SESSION, null, 0);
		meter.onTab(tab(MINING.plus(glacite(5))), 70_000, SESSION, null, 0);
		meter.onTab(tab(MINING.plus(glacite(9))), 80_000, SESSION, null, 0);
		meter.onTick(70_000 + PowderMeter.FLUSH_MILLIS - 1);
		assertEquals(List.of(), saved);
		meter.onTick(70_000 + PowderMeter.FLUSH_MILLIS);
		assertEquals(List.of(new PowderGain(130_000, SESSION, 0, glacite(9), 0, 0, MINING)), saved);
	}

	@Test
	void aShaftTheJournalNeverSaved() {
		meter.onTab(tab(MINING), 61_000, SESSION, SHAFT, 0);
		meter.onTab(tab(MINING.plus(glacite(12_000))), 70_000, SESSION, SHAFT, 10_000);
		meter.onWorldChange(80_000);
		assertEquals(glacite(12_000), meter.session(SESSION));
	}
}
