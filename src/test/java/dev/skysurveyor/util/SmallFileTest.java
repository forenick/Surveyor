package dev.skysurveyor.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmallFileTest {
	@Test
	void saysWhenItCouldNotSave(@TempDir Path folder) throws IOException {
		Path file = folder.resolve("plans.json");
		assertTrue(SmallFile.write(file, "{}"));
		assertEquals("{}", Files.readString(file));
		assertFalse(SmallFile.write(file.resolve("under-a-file.json"), "{}"));
	}
}
