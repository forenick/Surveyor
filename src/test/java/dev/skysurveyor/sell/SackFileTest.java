package dev.skysurveyor.sell;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.sell.SackBook.Saved;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SackFileTest {
	private final SackText text = new SackText(TextPatterns.defaults());

	private SackBook filled(String profile) {
		SackBook book = new SackBook();
		book.profile(profile);
		book.gemSack(text.gemSack(SackBookTest.GEM_SACK), 100);
		book.sellSacks(text.sellSacks(SackBookTest.LORE_12_18), 200);
		book.ignored("Flawless Jade Gemstone", true);
		book.offer(new SackText.Offer(SackText.OfferChange.SETUP, "Flawless Onyx Gemstone", 3));
		return book;
	}

	@Test
	void sacksSurviveARestart() {
		SackBook before = filled("a1");
		String json = SackFile.NONE.with(before.saved()).toJson();
		SackFile read = SackFile.fromJson(json);
		assertEquals(json, read.toJson());
		SackBook after = new SackBook();
		after.restore(read.lastSaved());
		assertEquals(before.saved(), after.saved());
		assertEquals(before.counted(), after.counted());
		assertEquals(72_423, after.held("Flawed Jade Gemstone"));
		assertEquals(Boolean.TRUE, after.ignored("Flawless Jade Gemstone"));
		assertEquals(Map.of("Flawless Onyx Gemstone", 3L), after.offers());
		assertEquals(before.sellSacks(), after.sellSacks());
		assertEquals("a1", after.profile());
	}

	@Test
	void profilesKeptApart() {
		SackFile file = SackFile.NONE.with(filled("a1").saved());
		SackBook other = new SackBook();
		other.profile("b2");
		other.gemSack(List.of(new SackText.Tier("Fine Ruby Gemstone", 5)), 300);
		file = SackFile.fromJson(file.with(other.saved()).toJson());
		assertEquals("b2", file.last());
		assertEquals(5, file.lastSaved().sacks().get("Fine Ruby Gemstone").count());
		assertEquals(188, file.get("a1").sacks().get("Fine Jade Gemstone").count());
		assertNull(file.get("c3"));
	}

	@Test
	void noProfileEntryDropsOnceKnown() {
		SackBook early = new SackBook();
		early.gemSack(List.of(new SackText.Tier("Fine Ruby Gemstone", 5)), 300);
		SackFile file = SackFile.NONE.with(early.saved());
		assertEquals(1, file.profiles().size());
		early.profile("a1");
		file = file.with(early.saved());
		assertEquals(Map.of("a1", early.saved()), file.profiles());
	}

	@Test
	void restoreReplacesWhatWasThere() {
		SackBook book = filled("a1");
		Saved empty = new SackBook().saved();
		book.restore(empty);
		assertTrue(book.sacks().isEmpty());
		assertFalse(book.counted());
		assertNull(book.sellSacks());
	}

	@Test
	void brokenFileMovedAside(@TempDir Path dir) throws IOException {
		Path file = dir.resolve(SackFile.FILE);
		Files.writeString(file, "{\"profiles\":{\"a1\":{\"sacks\":{\"x\":{\"count\":\"lots\"}}}}}");
		assertEquals(SackFile.NONE, SmallFile.read(file, SackFile::fromJson, SackFile::toJson, SackFile.NONE, "sack contents"));
		assertFalse(Files.exists(file));
		try (var files = Files.list(dir)) {
			assertTrue(files.anyMatch(p -> p.getFileName().toString().endsWith(".bad")));
		}
	}
}
