package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.ProgressionList.Plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnedNamesTest {
	private static Plain part(String name) {
		return new Plain(null, 0, name, "", null, name, false);
	}

	@Test
	void sameGemsAreCounted() {
		List<Plain> parts = List.of(part("Jade Belt"), part("Perfect Jade"), part("Recombobulator"), part("Perfect Jade"));
		assertTrue(OwnedNames.isItem("Jade Belt", parts));
		assertEquals(List.of("2 Perfect Jade", "Recombobulator"), OwnedNames.of("Jade Belt", parts));
	}

	@Test
	void aKindHasNoItemOfItsOwn() {
		List<Plain> parts = List.of(part("Scatha Pet"));
		assertFalse(OwnedNames.isItem("Pets", parts));
		assertEquals(List.of("Scatha Pet"), OwnedNames.of("Pets", parts));
	}

	@Test
	void nothingOnItIsNoLine() {
		assertEquals(List.of(), OwnedNames.of("", List.of()));
	}

	@Test
	void whatDoesNotFitIsANumber() {
		List<String> names = List.of("aaaa", "bbbb", "cccc");
		assertEquals("aaaa, bbbb, cccc", OwnedNames.line(names, 16, String::length));
		assertEquals("aaaa, 2 more", OwnedNames.line(names, 15, String::length));
		assertEquals("3 more", OwnedNames.line(names, 6, String::length));
		assertEquals("", OwnedNames.line(List.of(), 5, String::length));
	}
}
