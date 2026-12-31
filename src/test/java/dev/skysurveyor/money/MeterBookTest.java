package dev.skysurveyor.money;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeterBookTest {
	private static final long START = 1_000_000;

	private static RngMeter meter(String item, double stored) {
		return new RngMeter(item, 2_500_000, Map.of("Lapis", 500.0), 10, stored, true);
	}

	private static MeterBook loaded(MeterBook read) {
		MeterBook book = new MeterBook();
		book.load(read);
		return book;
	}

	@TestFactory
	Stream<DynamicTest> oldMetersLoadUnchanged(@TempDir Path tmp) {
		return OldSaves.withFile(RngMeter.FILE).stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			Path folder = Files.createDirectory(tmp.resolve(dir.getFileName()));
			Path file = Files.copy(dir.resolve(RngMeter.FILE), folder.resolve(RngMeter.FILE));
			MeterBook read = SmallFile.read(file, MeterBook::fromJson, MeterBook::toJson, new MeterBook(), "RNG meter");
			assertEquals(OldSaves.read(file).strip(), read.toJson());
			try (Stream<Path> files = Files.list(folder)) {
				assertEquals(List.of(file), files.toList(), "no backup needed");
			}
			MeterBook book = loaded(read);
			RngMeter before = book.meter();
			assertTrue(book.profile("a1", START));
			assertEquals(before, book.meter(), "goes to the first profile named");
		}));
	}

	@Test
	void everyProfileHasItsOwn() {
		MeterBook book = loaded(new MeterBook());
		book.profile("a1", START);
		book.meter(meter("Shattered Locket", 1_000));
		assertTrue(book.profile("b2", START + 60_000));
		assertEquals(RngMeter.NONE, book.meter());
		book.meter(meter("Skeleton Key", 20));
		MeterBook restarted = loaded(MeterBook.fromJson(book.toJson()));
		assertEquals(meter("Skeleton Key", 20), restarted.meter());
		assertFalse(restarted.profile("b2", START + 90_000));
		restarted.profile("a1", START + 120_000);
		assertEquals(meter("Shattered Locket", 1_000), restarted.meter());
		restarted.profile("b2", START + 180_000);
		assertEquals(meter("Skeleton Key", 20), restarted.meter());
	}

	@Test
	void aMenuReadBeforeTheNewProfileIsNamedStaysOutOfTheOldOne() {
		MeterBook book = loaded(new MeterBook());
		book.profile("a1", START);
		book.meter(meter("Shattered Locket", 1_000));
		book.onWorldChange(START + 60_000);
		book.meter(meter("Skeleton Key", 20));
		book.profile("b2", START + 65_000);
		book.profile("a1", START + 120_000);
		assertEquals(meter("Shattered Locket", 1_000), book.meter());
	}

	@Test
	void theSameProfileKeepsItsLoot() {
		MeterBook book = loaded(new MeterBook());
		book.profile("a1", START);
		book.meter(meter("Shattered Locket", 1_000));
		book.onWorldChange(START + 60_000);
		book.meter(meter("Shattered Locket", 1_500));
		assertFalse(book.profile("a1", START + 65_000));
		book.meter(meter("Shattered Locket", 2_000));
		book.profile("b2", START + 600_000);
		book.profile("a1", START + 700_000);
		assertEquals(meter("Shattered Locket", 2_000), book.meter());
	}

	@Test
	void aProfileNamedBeforeTheFileIsRead() {
		MeterBook saved = loaded(new MeterBook());
		saved.profile("a1", START);
		saved.meter(meter("Shattered Locket", 1_000));
		MeterBook book = new MeterBook();
		book.onWorldChange(START - 1_000);
		assertFalse(book.profile("b2", START));
		book.load(MeterBook.fromJson(saved.toJson()));
		assertEquals(RngMeter.NONE, book.meter());
		book.profile("a1", START + 60_000);
		assertEquals(meter("Shattered Locket", 1_000), book.meter());
	}

	@Test
	void anEmptyFileIsNoMeter() {
		assertEquals(RngMeter.NONE, MeterBook.fromJson("").meter());
	}
}
