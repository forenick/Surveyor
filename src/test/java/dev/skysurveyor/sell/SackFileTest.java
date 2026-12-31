package dev.skysurveyor.sell;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.sell.SackBook.Saved;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
		after.restore(read.get(read.last()));
		assertEquals(before.saved(), after.saved());
		assertEquals(before.counted(), after.counted());
		assertEquals(72_423, after.held("Flawed Jade Gemstone"));
		assertEquals(Boolean.TRUE, after.ignored("Flawless Jade Gemstone"));
		assertEquals(Map.of("Flawless Onyx Gemstone", 3L), after.offers());
		assertNull(after.sellSacks());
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
		assertEquals(5, file.get(file.last()).sacks().get("Fine Ruby Gemstone").count());
		assertEquals(188, file.get("a1").sacks().get("Fine Jade Gemstone").count());
		assertNull(file.get("c3"));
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

	@Test
	void restoresOnlyTheConfirmedProfile() {
		SackFile file = SackFile.NONE.with(filled("a1").saved());
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(file);
		assertTrue(book.sacks().isEmpty());
		keeper.profile("b2");
		assertTrue(book.sacks().isEmpty());
		book.gemSack(List.of(new SackText.Tier("Fine Ruby Gemstone", 5)), 300);
		SackFile out = keeper.toSave(1_000_000, true);
		assertEquals(188, out.get("a1").sacks().get("Fine Jade Gemstone").count());
		assertEquals(5, out.get("b2").sacks().get("Fine Ruby Gemstone").count());
		keeper.profile("a1");
		assertEquals(188, book.held("Fine Jade Gemstone"));
		assertEquals(0, book.held("Fine Ruby Gemstone"));
		keeper.profile("b2");
		assertEquals(5, book.held("Fine Ruby Gemstone"));
	}

	@Test
	void sackReadBeforeTheProfileKeepsTheRest() {
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE.with(filled("a1").saved()));
		book.sellSacks(text.sellLore(List.of("§r §a71,680§7x §a Flawed Jade Gemstone §7for §621,813,512 coins", "§r §a90§7x §9 Fine Onyx Gemstone §7for §63,285,000 coins",
				"", "§7You earn: §624,816,136 coins")), 500);
		keeper.profile("a1");
		assertEquals(72_423, book.held("Flawed Jade Gemstone"));
		assertEquals(90, book.held("Fine Onyx Gemstone"));
		assertEquals(568_486, book.held("Rough Jade Gemstone"));
		assertEquals(filled("a1").counted(), book.counted());
		assertEquals(Map.of("Flawless Onyx Gemstone", 3L), book.offers());
		assertEquals(568_486, keeper.toSave(1_000_000, true).get("a1").sacks().get("Rough Jade Gemstone").count());
	}

	@Test
	void loreShortOfOrdersKeepsTheSavedCount() {
		SackBook saved = new SackBook();
		saved.profile("a1");
		saved.gemSack(List.of(new SackText.Tier("Fine Onyx Gemstone", 1_245)), 100);
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE.with(saved.saved()));
		book.sellSacks(text.sellLore(List.of("§r §a1,165§7x §9\ue007 Fine Onyx Gemstone §7for §643,105,350 coins", "", "§7You earn: §642,620,414 coins", "",
				"§cSome items can't be sold!", "§7(Not enough orders)")), 500);
		keeper.profile("a1");
		assertEquals(1_245, book.held("Fine Onyx Gemstone"));
	}

	@Test
	void profileBeforeLoadStillRestores() {
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.profile("a1");
		assertNull(keeper.toSave(1_000_000, true));
		keeper.load(SackFile.NONE.with(filled("a1").saved()));
		assertEquals(188, book.held("Fine Jade Gemstone"));
	}

	@Test
	void nothingSavedWithoutAProfile() {
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE);
		book.gemSack(List.of(new SackText.Tier("Fine Ruby Gemstone", 5)), 300);
		assertNull(keeper.toSave(1_000_000, true));
	}

	@Test
	void failedWriteTriedAgain() {
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE);
		keeper.profile("a1");
		book.gemSack(List.of(new SackText.Tier("Fine Ruby Gemstone", 5)), 300);
		assertNotNull(keeper.toSave(1_000_000, false));
		assertNull(keeper.toSave(1_000_001, true));
		keeper.failed();
		assertNotNull(keeper.toSave(1_000_002, false));
		book.inventory(java.util.Map.of("Dirt", 1L), 0);
		assertNull(keeper.toSave(2_000_000, true));
	}

	@Test
	void sackReadBeforeTheNewProfileIsNamedStaysOutOfTheOldOne() {
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE);
		keeper.profile("a1");
		book.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 1_000)), 100);
		keeper.onWorldChange(1_000_000);
		book.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 50)), 1_002_000);
		assertNull(keeper.toSave(1_002_000, false));
		assertEquals(1_000, keeper.toSave(1_002_000, true).get("a1").sacks().get("Fine Jade Gemstone").count());
		keeper.profile("b2");
		assertEquals(1_000, keeper.toSave(1_100_000, true).get("a1").sacks().get("Fine Jade Gemstone").count());
	}

	@Test
	void whatWasReadBeforeTheNewProfileIsNamedGoesToThatOne() {
		SackBook two = new SackBook();
		two.profile("b2");
		two.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 10), new SackText.Tier("Fine Ruby Gemstone", 5)), 50);
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE.with(two.saved()));
		keeper.profile("a1");
		book.gemSack(List.of(new SackText.Tier("Fine Onyx Gemstone", 1_000)), 100);
		keeper.onWorldChange(1_000_000);
		book.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 50)), 1_002_000);
		keeper.profile("b2");
		assertEquals(Map.of("Fine Jade Gemstone", 50L, "Fine Ruby Gemstone", 5L), book.sackCounts());
		assertTrue(book.counted());
	}

	@Test
	void sameProfileKeepsWhatWasReadAfterAWorldChange() {
		for (boolean named : new boolean[] {true, false}) {
			SackBook book = new SackBook();
			SackKeeper keeper = new SackKeeper(book);
			keeper.load(SackFile.NONE);
			keeper.profile("a1");
			keeper.onWorldChange(1_000_000);
			book.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 50)), 1_002_000);
			if (named) keeper.profile("a1");
			assertEquals(50, keeper.toSave(1_015_000, false).get("a1").sacks().get("Fine Jade Gemstone").count());
		}
	}

	@Test
	void sacksMessageBeforeTheProfileCounts() {
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE.with(filled("a1").saved()));
		book.sacksMessage(5, List.of(new ItemCount("Fine Jade Gemstone", 20)), List.of(), 10_000);
		keeper.profile("a1");
		assertEquals(208, book.held("Fine Jade Gemstone"));
	}

	@Test
	void whatCameInBeforeTheNewProfileIsNamedGoesToThatOne() {
		SackBook two = new SackBook();
		two.profile("b2");
		two.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 10), new SackText.Tier("Fine Ruby Gemstone", 5)), 50);
		SackBook book = new SackBook();
		SackKeeper keeper = new SackKeeper(book);
		keeper.load(SackFile.NONE.with(two.saved()));
		keeper.profile("a1");
		book.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 1_000)), 100);
		keeper.onWorldChange(1_000_000);
		book.sacksMessage(5, List.of(new ItemCount("Fine Jade Gemstone", 7)), List.of(), 1_003_000);
		book.sacksMessage(3, List.of(new ItemCount("Fine Jade Gemstone", 20)), List.of(new ItemCount("Fine Ruby Gemstone", 1)), 1_008_000);
		keeper.profile("b2");
		assertEquals(Map.of("Fine Jade Gemstone", 30L, "Fine Ruby Gemstone", 4L), book.sackCounts(), "the first message is partly from before the switch");
		assertEquals(1_000, keeper.toSave(1_100_000, true).get("a1").sacks().get("Fine Jade Gemstone").count());
	}
}
