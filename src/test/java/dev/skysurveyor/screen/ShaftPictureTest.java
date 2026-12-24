package dev.skysurveyor.screen;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.GameData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShaftPictureTest {
	@Test
	void everyGemHasOne() {
		for (GameData.Gem gem : GameData.defaults().gems()) {
			assertNotNull(getClass().getResource("/assets/skysurveyor/textures/gui/shaft/" + gem.name().toLowerCase(Locale.ROOT) + ".png"), gem.name());
		}
	}

	@Test
	void shrinksWithTheRoomThenGoes() {
		assertEquals(128, ShaftPicture.of("Jade", 0, 206, 400).verticalSizing().get().value);
		assertEquals(90, ShaftPicture.of("Jade", 0, 206, 90).verticalSizing().get().value);
		assertNull(ShaftPicture.of("Jade", 0, 206, 40));
	}
}
