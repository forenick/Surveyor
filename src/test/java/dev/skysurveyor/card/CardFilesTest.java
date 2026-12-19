package dev.skysurveyor.card;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardFilesTest {
	@Test
	void twoCardsInOneSecondKeepBoth(@TempDir Path dir) throws Exception {
		ZonedDateTime time = ZonedDateTime.of(2026, 12, 19, 0, 7, 24, 0, ZoneOffset.UTC);
		Path cards = dir.resolve("cards");
		Path first = CardFiles.reserve(cards, time);
		Path second = CardFiles.reserve(cards, time.plusNanos(400_000_000));
		assertEquals("2026-12-19 00.07.24.png", first.getFileName().toString());
		assertEquals("2026-12-19 00.07.24_2.png", second.getFileName().toString());
		assertTrue(Files.isRegularFile(first));
		assertTrue(Files.isRegularFile(second));
	}
}
