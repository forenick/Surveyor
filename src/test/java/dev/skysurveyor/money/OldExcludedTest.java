package dev.skysurveyor.money;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OldExcludedTest {
	@TestFactory
	Stream<DynamicTest> oldExcludedShaftsLoadUnchanged(@TempDir Path tmp) {
		return OldSaves.withFile(Excluded.FILE).stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			String old = OldSaves.read(dir.resolve(Excluded.FILE)).strip();
			Path folder = Files.createDirectory(tmp.resolve(dir.getFileName()));
			Path file = Files.copy(dir.resolve(Excluded.FILE), folder.resolve(Excluded.FILE));
			Excluded read = SmallFile.read(file, Excluded::fromJson, Excluded.NONE, "excluded shafts");
			assertEquals(old, read.toJson());
			JournalEntry shaft = EntryBuilder.entry().enteredAt(1).build();
			assertEquals(old, read.toggle(shaft).toggle(shaft).toJson());
			try (Stream<Path> files = Files.list(folder)) {
				assertEquals(List.of(file), files.toList(), "not moved aside");
			}
		}));
	}
}
