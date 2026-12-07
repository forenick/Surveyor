package dev.skysurveyor.effects;

import java.util.List;
import java.util.Map;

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

	private final RanOutAlert alert = new RanOutAlert(SHOW);

	@Test
	void inTheMinesRightAway() {
		assertNull(alert.tick(0, true, true));
		alert.onRanOut(List.of(POTATO));
		RanOutAlert.Alert shown = alert.tick(50, true, true);
		assertEquals(List.of(POTATO), shown.ended());
		assertTrue(shown.sound());
		assertNull(alert.tick(100, true, true), "once");
	}

	@Test
	void elsewhereWaitsForTheMinesOnce() {
		alert.onRanOut(List.of(POTATO));
		assertNull(alert.tick(0, false, true));
		assertNull(alert.tick(60_000, false, true));
		RanOutAlert.Alert shown = alert.tick(120_000, true, true);
		assertEquals(List.of(POTATO), shown.ended());
		assertNull(alert.tick(130_000, false, true));
		assertNull(alert.tick(140_000, true, true), "not again on the next arrival");
	}

	@Test
	void twoCloseTogetherIsOneTitle() {
		alert.onRanOut(List.of(POTATO));
		assertTrue(alert.tick(0, true, true).sound());
		alert.onRanOut(List.of(FILET));
		RanOutAlert.Alert both = alert.tick(3_000, true, true);
		assertEquals(List.of(POTATO, FILET), both.ended());
		assertFalse(both.sound(), "added to the one on screen");
	}

	@Test
	void afterTheTitleIsGoneANewOne() {
		alert.onRanOut(List.of(POTATO));
		alert.tick(0, true, true);
		alert.onRanOut(List.of(FILET));
		RanOutAlert.Alert next = alert.tick(SHOW, true, true);
		assertEquals(List.of(FILET), next.ended());
		assertTrue(next.sound());
	}

	@Test
	void bothElsewhereShowTogether() {
		alert.onRanOut(List.of(POTATO));
		alert.tick(0, false, true);
		alert.onRanOut(List.of(FILET));
		assertEquals(List.of(POTATO, FILET), alert.tick(10_000, true, true).ended());
	}

	@Test
	void switchOffIsNone() {
		alert.onRanOut(List.of(POTATO));
		assertNull(alert.tick(0, true, false));
		assertNull(alert.tick(100, true, true), "dropped, not saved for later");
		alert.onRanOut(List.of(FILET));
		assertNull(alert.tick(200, false, false));
		assertNull(alert.tick(300, true, true));
	}

	@Test
	void worldChangeHidesTheTitle() {
		alert.onRanOut(List.of(POTATO));
		alert.tick(0, true, true);
		alert.onWorldChange();
		alert.onRanOut(List.of(FILET));
		RanOutAlert.Alert next = alert.tick(1_000, true, true);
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
		assertNull(alert.tick(0, true, true));
	}
}
