package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.Shaft.ColdStep;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class FreezeClockTest {
	private static final double PER_COLD = ColdModel.perCold(131);

	private static List<ColdStep> shaft(double perCold, int upTo) {
		List<ColdStep> steps = new ArrayList<>();
		steps.add(new ColdStep(1_000, 0));
		for (int cold = 1; cold <= upTo; cold++) steps.add(new ColdStep(seen(cold, perCold), -cold));
		return steps;
	}

	private static long seen(double built, double perCold) {
		return (long) Math.ceil(ColdModel.secondsUntil(built, perCold)) * 1000;
	}

	@Test
	void fitsThePaceOfThisShaft() {
		assertEquals(763_333, FreezeClock.freezeAt(shaft(PER_COLD, 10), null), 8_000);
		assertEquals(763_333, FreezeClock.freezeAt(shaft(PER_COLD, 50), null), 3_000);
		assertEquals(763_333, FreezeClock.freezeAt(shaft(PER_COLD, 99), null), 1_500);
	}

	@Test
	void needsAFewChangesWithoutAJournal() {
		assertNull(FreezeClock.freezeAt(List.of(), null));
		assertNull(FreezeClock.freezeAt(shaft(PER_COLD, 4), null));
		assertNotNull(FreezeClock.freezeAt(shaft(PER_COLD, 6), null));
	}

	@Test
	void startsFromTheJournal() {
		assertEquals(763_333, FreezeClock.freezeAt(List.of(), PER_COLD), 1);
		assertEquals(763_333, FreezeClock.freezeAt(shaft(PER_COLD, 2), PER_COLD), 5_000);
	}

	@Test
	void thisShaftWinsOverTheJournal() {
		double buffed = ColdModel.perCold(141);
		assertEquals(785_556, FreezeClock.freezeAt(shaft(buffed, 60), PER_COLD), 4_000);
	}

	@Test
	void mobHitsDontCountAsPace() {
		List<ColdStep> steps = new ArrayList<>(shaft(PER_COLD, 2));
		long hit = steps.getLast().millis();
		steps.add(new ColdStep(hit + 1_000, -4));
		steps.add(new ColdStep(hit + 4_000, -5));
		double built = ColdModel.exposure((hit + 4_000) / 1000.0) / PER_COLD;
		for (int cold = 6; cold <= 40; cold++) steps.add(new ColdStep(seen(built + cold - 5, PER_COLD), -cold));
		long expected = Math.round(ColdModel.secondsUntil(built + 95, PER_COLD) * 1000);
		assertEquals(expected, FreezeClock.freezeAt(steps, null), 3_000);
	}

	@Test
	void earlyMobHitsDontSetThePace() {
		List<ColdStep> steps = new ArrayList<>(shaft(PER_COLD, 1));
		long hit = steps.getLast().millis();
		for (int cold = 2; cold <= 5; cold++) steps.add(new ColdStep(hit += 2_000, -cold));
		double built = ColdModel.exposure(hit / 1000.0) / PER_COLD;
		long expected = Math.round(ColdModel.secondsUntil(built + 95, PER_COLD) * 1000);
		assertEquals(expected, FreezeClock.freezeAt(steps, PER_COLD), 1_000);
		for (int cold = 6; cold <= 8; cold++) steps.add(new ColdStep(seen(built + cold - 5, PER_COLD), -cold));
		assertEquals(expected, FreezeClock.freezeAt(steps, PER_COLD), 5_000);
		assertEquals(2, FreezeClock.fit(steps, PER_COLD).gaps(), "only 7 and 8");
	}

	@Test
	void aCampfireMovesTheFreeze() {
		List<ColdStep> steps = new ArrayList<>(shaft(PER_COLD, 80));
		steps.add(new ColdStep(steps.getLast().millis() + 2_000, -30));
		assertEquals(1_008_000, FreezeClock.freezeAt(steps, null), 4_000);
	}

	@Test
	void noGuessWhenTheModStartedMidShaft() {
		List<ColdStep> steps = List.of(new ColdStep(1_000, -40), new ColdStep(6_000, -41), new ColdStep(11_000, -42),
				new ColdStep(16_000, -43), new ColdStep(21_000, -44), new ColdStep(26_000, -45), new ColdStep(31_000, -46));
		assertNull(FreezeClock.freezeAt(steps, PER_COLD));
	}

	@Test
	void priorIsTheMedianOfTheJournalsFreezes() {
		List<JournalEntry> entries = List.of(
				frozen(763_333).build(),
				EntryBuilder.entry().durationMillis(500_000).exit("BYE").build(),
				frozen(1_008_000).campfiresAt(List.of(700_000L)).campfireColds(List.of(-80)).build(),
				frozen(900_000).campfiresAt(List.of(300_000L)).campfireColds(List.of(-30)).build(),
				frozen(763_333).build());
		assertEquals(PER_COLD, FreezeClock.prior(entries), 0.001);
		assertNull(FreezeClock.prior(List.of()));
	}

	@Test
	void aShaftLeftColdSaysThePaceToo() {
		FreezeClock.Prior prior = FreezeClock.prior(List.of(left(637_394, -79)), 5);
		assertEquals(0, prior.froze());
		assertEquals(1, prior.left());
		assertEquals(756.2, ColdModel.secondsUntil(ColdModel.FREEZE_COLD, prior.perCold()), 0.1);
	}

	@Test
	void newestOfBothKindsTogether() {
		List<JournalEntry> entries = List.of(frozen(746_118).build(), frozen(774_173).build(), left(637_394, -79), frozen(745_132).build(),
				frozen(737_524).build(), frozen(743_206).build());
		FreezeClock.Prior prior = FreezeClock.prior(entries, 5);
		assertEquals(4, prior.froze());
		assertEquals(1, prior.left());
		assertEquals(5, prior.shafts());
		assertEquals(745.132, ColdModel.secondsUntil(ColdModel.FREEZE_COLD, prior.perCold()), 0.001);
		FreezeClock.Prior one = FreezeClock.prior(List.of(frozen(745_132).build()), 5);
		assertEquals(1, one.froze());
		assertEquals(0, one.left());
	}

	@Test
	void saysWhichShaftsItUsed() {
		assertEquals("4 you froze in, 1 you left at 50❄ or more", new FreezeClock.Prior(PER_COLD, 4, 1).mix());
		assertEquals("1 you froze in", new FreezeClock.Prior(PER_COLD, 1, 0).mix());
		assertEquals("1 you left at 50❄ or more", new FreezeClock.Prior(PER_COLD, 0, 1).mix());
	}

	@Test
	void tooWarmOrUnknownSaysNothing() {
		List<JournalEntry> entries = List.of(
				left(286_911, -29),
				EntryBuilder.entry().durationMillis(353_841).exit("WARP").coldAtExit(0).build(),
				EntryBuilder.entry().durationMillis(697_678).exit("UNKNOWN").coldAtExit(-90).build(),
				EntryBuilder.entry().durationMillis(700_000).exit("BYE").build(),
				left(600_000, -(FreezeClock.MIN_EXIT_COLD - 1)));
		assertNull(FreezeClock.prior(entries, 5));
	}

	@Test
	void campfiresAndWarpsCount() {
		FreezeClock.Prior death = FreezeClock.prior(
				List.of(frozen(1_042_739).campfiresAt(List.of(731_587L)).campfireColds(List.of(-89)).build()), 5);
		assertEquals(789.1, ColdModel.secondsUntil(ColdModel.FREEZE_COLD, death.perCold()), 0.1);
		long inside = Math.round(ColdModel.secondsUntil(110, PER_COLD) * 1000);
		JournalEntry warmed = EntryBuilder.entry().durationMillis(inside).exit("BYE").coldAtExit(-60).campfiresAt(List.of(700_000L))
				.campfireColds(List.of(-80)).build();
		assertEquals(PER_COLD, FreezeClock.prior(List.of(warmed), 5).perCold(), 0.001);
		JournalEntry wasted = EntryBuilder.entry().durationMillis(inside).exit("BYE").coldAtExit(-60).campfiresAt(List.of(300_000L))
				.campfireColds(List.of(-30)).build();
		assertNull(FreezeClock.prior(List.of(wasted), 5));
		JournalEntry warp = EntryBuilder.entry().durationMillis(Math.round(ColdModel.secondsUntil(60, PER_COLD) * 1000)).exit("WARP")
				.coldAtExit(-60).build();
		assertEquals(PER_COLD, FreezeClock.prior(List.of(warp), 5).perCold(), 0.001);
	}

	private static EntryBuilder frozen(long millis) {
		return EntryBuilder.entry().durationMillis(millis).exit("DEATH");
	}

	private static JournalEntry left(long millis, int cold) {
		return EntryBuilder.entry().durationMillis(millis).exit("BYE").coldAtExit(cold).build();
	}
}
