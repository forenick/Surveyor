package dev.skysurveyor.journal;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OldArchivedTest {
	@TestFactory
	Stream<DynamicTest> oldArchivedSessionsLoadUnchanged(@TempDir Path tmp) {
		return OldSaves.withFile(Archived.FILE).stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			String old = OldSaves.read(dir.resolve(Archived.FILE)).strip();
			Path folder = Files.createDirectory(tmp.resolve(dir.getFileName()));
			Path file = Files.copy(dir.resolve(Archived.FILE), folder.resolve(Archived.FILE));
			Archived read = SmallFile.read(file, Archived::fromJson, Archived.NONE, "archived sessions");
			assertEquals(old, read.toJson());
			assertEquals(old, read.with(List.of(1L)).without(List.of(1L)).toJson());
			try (Stream<Path> files = Files.list(folder)) {
				assertEquals(List.of(file), files.toList(), "not moved aside");
			}
		}));
	}
}
