package dev.skysurveyor.card;

import java.nio.file.Path;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.GameData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LiveCardTest {
	private static final Path ASSETS = Path.of("/game/assets");

	@Test
	void skinCacheFileFollowsTheGamesLayout() {
		assertEquals(ASSETS.resolve("skins/ae/ae416fa57a1298cb72d0ec871e2d6b02712663ff"), LiveCard.cacheFile(ASSETS, "skins/ae416fa57a1298cb72d0ec871e2d6b02712663ff"));
	}

	@Test
	void otherPathsHaveNoCacheFile() {
		assertNull(LiveCard.cacheFile(ASSETS, "entity/player/wide/steve"));
		assertNull(LiveCard.cacheFile(ASSETS, "skins/../options.txt"));
		assertNull(LiveCard.cacheFile(ASSETS, "skins/"));
		assertNull(LiveCard.cacheFile(null, "skins/ae416fa57a1298cb72d0ec871e2d6b02712663ff"));
	}

	@Test
	void everyGemHasItsShaft() {
		GameData.defaults().gems().forEach(gem -> {
			SkinFill.Layer shaft = LiveCard.photo("/assets/skysurveyor/textures/card/shaft/" + gem.name().toLowerCase(Locale.ROOT) + ".jpg");
			assertEquals(354, shaft.width(), gem.name());
			assertEquals(492, shaft.height(), gem.name());
		});
	}
}
