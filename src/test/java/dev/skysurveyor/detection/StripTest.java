package dev.skysurveyor.detection;

import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StripTest {
	private static final Pattern FORMATTING = Pattern.compile("§(?:#[0-9A-Fa-f]{6}|.)");
	private static final String[] PARTS = {"§", "§a", "§#12AbeF", "§#12Ab", "#", "§§", "\n", "\r", "\u0085", "\u2028", "\u2029", "😀", "\uD83D", "\uDE00", "f", "0", "Mithril", " "};

	private static void same(String text) {
		assertEquals(FORMATTING.matcher(text).replaceAll(""), TextPatterns.strip(text), () -> "for " + text.codePoints().mapToObj(Integer::toHexString).toList());
	}

	@Test
	void stripsLikeThePattern() {
		assertEquals("[MVP] Glacite: 12", TextPatterns.strip("§b[MVP§b] §r§fGlacite: §#AABBCC12"));
		List.of("", "plain", "§", "a§", "§§a", "§#", "§#12345", "§#1234567", "§#12345g", "§\n§a", "a§\u2028b", "§😀x").forEach(StripTest::same);
	}

	@Test
	void anyMixOfPartsComesOutTheSame() {
		Random random = new Random(7);
		for (int i = 0; i < 50_000; i++) {
			StringBuilder text = new StringBuilder();
			for (int n = random.nextInt(8); n >= 0; n--) text.append(PARTS[random.nextInt(PARTS.length)]);
			same(text.toString());
		}
	}
}
