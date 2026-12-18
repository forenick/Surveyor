package dev.skysurveyor.card;

import java.util.function.ToIntFunction;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardTextTest {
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
		String shown = CardText.fit("§bAquamarine crystal", room, WIDTH);
		assertTrue(shown.startsWith("§bAqua") && shown.endsWith("…"), shown);
		assertTrue(WIDTH.applyAsInt(shown) <= room);
		assertTrue(WIDTH.applyAsInt(shown + "x") > room - 12, "cuts only what it must");
	}

	@Test
	void aShortNameStays() {
		assertEquals("§aJade 1", CardText.fit("§aJade 1", 150, WIDTH));
	}

	@Test
	void neverLeavesHalfAColourCode() {
		assertEquals("§bA…", CardText.fit("§bAb§cCd", WIDTH.applyAsInt("§bA…"), WIDTH));
	}
}
