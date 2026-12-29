package dev.skysurveyor.cosmetics;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.server.LoginKey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LookListTest {
	private static final String A = "0123456789abcdef0123456789abcdef";
	private static final String B = "ffffffffffffffffffffffffffffffff";

	@Test
	void readsTheServersList() {
		LookList list = LookList.parse("{\"v\":1,\"looks\":[{\"uuid\":\"" + A + "\",\"name\":\"Miner\",\"look\":{\"title\":\"surveyor\"}}]}");
		UUID player = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
		assertEquals(Title.SURVEYOR, list.look(player).title());
		assertEquals(Title.NONE, list.look(UUID.randomUUID()).title());
		assertEquals(Title.NONE, list.without(player).look(player).title());
		assertEquals(A, LoginKey.hex(player));
	}

	@Test
	void readsPlatesAndFindsThemByName() {
		LookList list = LookList.parse("{\"looks\":[{\"uuid\":\"" + A + "\",\"name\":\"Miner\",\"look\":{\"plate\":\"glacite\"}}]}");
		assertEquals(new Look(Title.NONE, Plate.GLACITE), list.look(list.named("miner")));
		assertNull(list.named("Other"));
		assertEquals(Look.NONE, list.look(null));
	}

	@Test
	void skipsWhatItDoesntKnow() {
		LookList list = LookList.parse("{\"looks\":[{\"uuid\":\"x\",\"look\":{\"title\":\"surveyor\"}},7,{\"uuid\":\"" + A + "\",\"look\":{\"title\":\"later\"}},"
				+ "{\"uuid\":\"" + A + "\",\"look\":{\"plate\":\"ice\"}},{\"uuid\":\"" + B + "\",\"look\":{\"title\":\"surveyor\",\"plate\":\"ice\"}}]}");
		assertEquals(Title.NONE, list.look(LookList.uuid(A)).title());
		assertEquals(Title.SURVEYOR, list.look(LookList.uuid(B)).title());
		assertThrows(RuntimeException.class, () -> LookList.parse("<html>"));
	}
}
