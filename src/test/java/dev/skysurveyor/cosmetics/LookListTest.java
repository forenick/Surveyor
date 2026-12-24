package dev.skysurveyor.cosmetics;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LookListTest {
	private static final String A = "0123456789abcdef0123456789abcdef";
	private static final String B = "ffffffffffffffffffffffffffffffff";

	@Test
	void readsTheServersList() {
		LookList list = LookList.parse("{\"v\":1,\"looks\":[{\"uuid\":\"" + A + "\",\"name\":\"Miner\",\"look\":{\"title\":\"surveyor\"}}]}");
		UUID player = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
		assertEquals(Title.SURVEYOR, list.title(player));
		assertEquals(Title.NONE, list.title(UUID.randomUUID()));
		assertEquals(Title.NONE, list.without(player).title(player));
		assertEquals(A, LookList.hex(player));
	}

	@Test
	void skipsWhatItDoesntKnow() {
		LookList list = LookList.parse("{\"looks\":[{\"uuid\":\"x\",\"look\":{\"title\":\"surveyor\"}},7,{\"uuid\":\"" + A + "\",\"look\":{\"title\":\"later\"}},"
				+ "{\"uuid\":\"" + A + "\",\"look\":{\"plate\":\"ice\"}},{\"uuid\":\"" + B + "\",\"look\":{\"title\":\"surveyor\",\"plate\":\"ice\"}}]}");
		assertEquals(Title.NONE, list.title(LookList.uuid(A)));
		assertEquals(Title.SURVEYOR, list.title(LookList.uuid(B)));
		assertThrows(RuntimeException.class, () -> LookList.parse("<html>"));
	}
}
