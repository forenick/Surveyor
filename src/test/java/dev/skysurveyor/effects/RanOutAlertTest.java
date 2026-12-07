package dev.skysurveyor.effects;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.EntryTitle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RanOutAlertTest {
	private static final long SHOW = 5_000;
	private static final Consumable POTATO = Consumable.PRISTINE_POTATO;
	private static final Consumable FILET = Consumable.FILET_O_FORTUNE;

	private static final Set<Consumable> NONE = Set.of();

	private final RanOutAlert alert = new RanOutAlert(SHOW);

	@Test
	void inTheMinesRightAway() {
		assertNull(alert.tick(0, true, true, NONE));
		alert.onRanOut(List.of(POTATO));
		RanOutAlert.Alert shown = alert.tick(50, true, true, NONE);
		assertEquals(List.of(POTATO), shown.ended());
		assertTrue(shown.sound());
		assertNull(alert.tick(100, true, true, NONE), "once");
	}

	@Test
	void elsewhereWaitsForTheMinesOnce() {
		alert.onRanOut(List.of(POTATO));
		assertNull(alert.tick(0, false, true, NONE));
		assertNull(alert.tick(60_000, false, true, NONE));
		RanOutAlert.Alert shown = alert.tick(120_000, true, true, NONE);
		assertEquals(List.of(POTATO), shown.ended());
		assertNull(alert.tick(130_000, false, true, NONE));
		assertNull(alert.tick(140_000, true, true, NONE), "not again on the next arrival");
	}

	@Test
	void twoCloseTogetherIsOneTitle() {
		alert.onRanOut(List.of(POTATO));
		assertTrue(alert.tick(0, true, true, NONE).sound());
		alert.onRanOut(List.of(FILET));
		RanOutAlert.Alert both = alert.tick(3_000, true, true, NONE);
		assertEquals(List.of(POTATO, FILET), both.ended());
		assertFalse(both.sound(), "added to the one on screen");
	}

	@Test
	void afterTheTitleIsGoneANewOne() {
		alert.onRanOut(List.of(POTATO));
		alert.tick(0, true, true, NONE);
		alert.onRanOut(List.of(FILET));
		RanOutAlert.Alert next = alert.tick(SHOW, true, true, NONE);
		assertEquals(List.of(FILET), next.ended());
		assertTrue(next.sound());
	}

	@Test
	void bothElsewhereShowTogether() {
		alert.onRanOut(List.of(POTATO));
		alert.tick(0, false, true, NONE);
		alert.onRanOut(List.of(FILET));
		assertEquals(List.of(POTATO, FILET), alert.tick(10_000, true, true, NONE).ended());
	}

	@Test
	void eatenAgainBeforeArrivingIsNone() {
		alert.onRanOut(List.of(POTATO));
		assertNull(alert.tick(0, false, true, NONE));
		assertNull(alert.tick(10_000, false, true, Set.of(POTATO)), "new one eaten in the hub");
		assertNull(alert.tick(60_000, true, true, Set.of(POTATO)));
		assertNull(alert.tick(70_000, true, true, NONE), "not kept for later either");
	}

	@Test
	void twoWaitingOneRunsAgain() {
		alert.onRanOut(List.of(POTATO, FILET));
		assertNull(alert.tick(0, false, true, NONE));
		RanOutAlert.Alert shown = alert.tick(60_000, true, true, Set.of(FILET));
		assertEquals(List.of(POTATO), shown.ended());
		assertTrue(shown.sound());
	}

	@Test
	void switchOffIsNone() {
		alert.onRanOut(List.of(POTATO));
		assertNull(alert.tick(0, true, false, NONE));
		assertNull(alert.tick(100, true, true, NONE), "dropped, not saved for later");
		alert.onRanOut(List.of(FILET));
		assertNull(alert.tick(200, false, false, NONE));
		assertNull(alert.tick(300, true, true, NONE));
	}

	@Test
	void worldChangeHidesTheTitle() {
		alert.onRanOut(List.of(POTATO));
		alert.tick(0, true, true, NONE);
		alert.onWorldChange();
		alert.onRanOut(List.of(FILET));
		RanOutAlert.Alert next = alert.tick(1_000, true, true, NONE);
		assertEquals(List.of(FILET), next.ended());
		assertTrue(next.sound());
	}

	@Test
	void textHasALinePerEffect() {
		assertEquals(new EntryTitle.Text("§cPristine Potato ran out", List.of(), 1), RanOutAlert.text(List.of(POTATO)));
		assertEquals(new EntryTitle.Text("§cEffects ran out", List.of("§7Pristine Potato", "§7Filet O' Fortune"), 1),
				RanOutAlert.text(List.of(POTATO, FILET)));
	}

	// timers feed the alert like LiveRanOut does
	@Test
	void savedTimersNeverAlert() {
		EffectTimers timers = new EffectTimers(new EffectText(TextPatterns.defaults()));
		timers.restore(Map.of("pristine_potato", 60_000L));
		alert.onRanOut(timers.takeRanOut());
		assertNull(alert.tick(0, true, true, NONE));
	}
}
