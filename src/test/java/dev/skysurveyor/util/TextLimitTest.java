package dev.skysurveyor.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextLimitTest {
	@Test
	void cutsBetweenCharacters() {
		assertEquals("abc", TextLimit.cut("abc", 5));
		assertEquals("ab", TextLimit.cut("abc", 2));
		assertEquals("", TextLimit.cut("abc", 0));
		assertEquals("", TextLimit.cut("abc", -3));
		assertEquals("a", TextLimit.cut("a💎b", 2));
		assertEquals("a💎", TextLimit.cut("a💎b", 3));
		assertEquals("", TextLimit.cut("💎", 1));
	}
}
