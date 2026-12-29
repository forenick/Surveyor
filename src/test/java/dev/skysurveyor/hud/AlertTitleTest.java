package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.settings.TitleSettings;
import dev.skysurveyor.sound.AlertSound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertTitleTest {
	private final List<AlertSound> played = new ArrayList<>();
	private final AlertTitle title = new AlertTitle(() -> TitleSettings.DEFAULTS, (client, sound) -> played.add(sound));

	private void show(AlertText alert, long now) {
		title.show(alert, TitleSettings.DEFAULTS.text(alert, null), now);
	}

	@Test
	void showsForFiveSeconds() {
		assertFalse(title.showing(AlertText.PITY, 0));
		show(AlertText.PITY, 1_000);
		assertTrue(title.showing(AlertText.PITY, 1_000));
		assertTrue(title.showing(AlertText.PITY, 5_999));
		assertFalse(title.showing(AlertText.PITY, 6_000));
	}

	@Test
	void showsForTheGivenTime() {
		title.show(AlertText.COOLDOWN_OVER, TitleSettings.DEFAULTS.text(AlertText.COOLDOWN_OVER, null), 1_000, 2_000);
		assertTrue(title.showing(AlertText.COOLDOWN_OVER, 2_999));
		assertFalse(title.showing(AlertText.COOLDOWN_OVER, 3_000));
	}

	@Test
	void secondAlertReplacesTheFirst() {
		show(AlertText.PITY, 1_000);
		show(AlertText.COOLDOWN_OVER, 2_000);
		assertFalse(title.showing(AlertText.PITY, 2_500));
		assertTrue(title.showing(AlertText.COOLDOWN_OVER, 2_500));
		assertTrue(title.showing(AlertText.COOLDOWN_OVER, 6_999));
	}

	@Test
	void clearHidesIt() {
		show(AlertText.PITY, 1_000);
		title.clear();
		assertFalse(title.showing(AlertText.PITY, 1_500));
	}

	@Test
	void soundGoesToThePlayer() {
		title.sound(null, AlertSound.PITY);
		title.sound(null, AlertSound.READY);
		assertEquals(List.of(AlertSound.PITY, AlertSound.READY), played);
	}
}
