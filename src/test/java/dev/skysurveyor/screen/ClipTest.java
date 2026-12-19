package dev.skysurveyor.screen;

import java.util.function.ToIntFunction;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClipTest {
	private static final ToIntFunction<String> WIDTH = text -> {
		int width = 0;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '§') {
				i++;
				continue;
			}
			width += c == ' ' ? 4 : c == 'i' || c == 'l' ? 3 : 6;
		}
		return width * 2;
	};

	@Test
	void aLongShaftNameMakesRoomForItsFlaskTime() {
		int room = 202 - 12 - 10 - 18 - 6 - WIDTH.applyAsInt("§74m 7s");
		String shown = ScreenParts.clip(WIDTH, "§bAquamarine crystal", room);
		assertTrue(shown.startsWith("§bAqua") && shown.endsWith("…"), shown);
		assertTrue(WIDTH.applyAsInt(shown) <= room);
		assertTrue(WIDTH.applyAsInt(shown + "x") > room - 12, "cuts only what it must");
	}

	@Test
	void aShortNameStays() {
		assertEquals("§aJade 1", ScreenParts.clip(WIDTH, "§aJade 1", 150));
	}

	@Test
	void neverLeavesHalfAColourCode() {
		assertEquals("§bA…", ScreenParts.clip(WIDTH, "§bAb§cCd", WIDTH.applyAsInt("§bA…")));
	}

	@Test
	void noSpaceBeforeTheDots() {
		assertEquals("§bAquamarine…", ScreenParts.clip(WIDTH, "§bAquamarine crystal", WIDTH.applyAsInt("§bAquamarine …")));
	}
}
