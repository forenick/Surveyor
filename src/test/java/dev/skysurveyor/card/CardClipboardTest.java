package dev.skysurveyor.card;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardClipboardTest {
	private static final Path PNG = Path.of("/home/a/.minecraft/skysurveyor/cards/2026-12-18 21.04.10.png");

	@Test
	void osFromItsName() {
		assertEquals(CardClipboard.Os.WINDOWS, CardClipboard.os("Windows 11"));
		assertEquals(CardClipboard.Os.MAC, CardClipboard.os("Mac OS X"));
		assertEquals(CardClipboard.Os.LINUX, CardClipboard.os("Linux"));
		assertEquals(CardClipboard.Os.LINUX, CardClipboard.os("FreeBSD"));
		assertEquals(CardClipboard.Os.OTHER, CardClipboard.os("SunOS"));
		assertEquals(CardClipboard.Os.OTHER, CardClipboard.os(null));
	}

	@Test
	void windowsUsesAwt() {
		assertEquals(CardClipboard.Kind.AWT, CardClipboard.route(CardClipboard.Os.WINDOWS, Map.of(), PNG).kind());
	}

	@Test
	void waylandBeforeX11() {
		CardClipboard.Route both = CardClipboard.route(CardClipboard.Os.LINUX, Map.of("WAYLAND_DISPLAY", "wayland-1", "DISPLAY", ":0"), PNG);
		assertEquals(CardClipboard.Kind.STDIN, both.kind());
		assertEquals(List.of("wl-copy", "--type", "image/png"), both.command());
		CardClipboard.Route x11 = CardClipboard.route(CardClipboard.Os.LINUX, Map.of("DISPLAY", ":0", "WAYLAND_DISPLAY", " "), PNG);
		assertEquals(List.of("xclip", "-selection", "clipboard", "-t", "image/png"), x11.command());
		assertEquals(CardClipboard.Kind.NONE, CardClipboard.route(CardClipboard.Os.LINUX, Map.of(), PNG).kind());
		assertEquals(CardClipboard.Kind.NONE, CardClipboard.route(CardClipboard.Os.OTHER, Map.of("DISPLAY", ":0"), PNG).kind());
	}

	@Test
	@DisabledOnOs(OS.WINDOWS)
	void macReadsTheSavedFile() {
		CardClipboard.Route mac = CardClipboard.route(CardClipboard.Os.MAC, Map.of(), PNG);
		assertEquals(CardClipboard.Kind.COMMAND, mac.kind());
		assertEquals(List.of("osascript", "-e", "set the clipboard to (read (POSIX file \"" + PNG + "\") as «class PNGf»)"), mac.command());
		CardClipboard.Route odd = CardClipboard.route(CardClipboard.Os.MAC, Map.of(), Path.of("/Users/a\"b/c.png"));
		assertEquals("set the clipboard to (read (POSIX file \"/Users/a\\\"b/c.png\") as «class PNGf»)", odd.command().get(2));
	}

	@Test
	void onlyWindowsTurnsHeadlessOff() {
		String before = System.getProperty("java.awt.headless");
		try {
			System.setProperty("java.awt.headless", "true");
			CardClipboard.allowAwt("Linux");
			assertEquals("true", System.getProperty("java.awt.headless"));
			CardClipboard.allowAwt("Windows 10");
			assertEquals("false", System.getProperty("java.awt.headless"));
		} finally {
			if (before == null) System.clearProperty("java.awt.headless");
			else System.setProperty("java.awt.headless", before);
		}
	}

	@Test
	void aMissingToolIsNoCopy(@TempDir Path dir) throws Exception {
		Path png = Files.write(dir.resolve("card.png"), new byte[] {1, 2, 3});
		assertFalse(CardClipboard.run(new CardClipboard.Route(CardClipboard.Kind.STDIN, List.of("surveyor-no-such-tool")), png));
		assertFalse(CardClipboard.run(new CardClipboard.Route(CardClipboard.Kind.COMMAND, List.of("false")), png));
		assertTrue(CardClipboard.run(new CardClipboard.Route(CardClipboard.Kind.STDIN, List.of("cat")), png));
	}

	@Test
	void aBigCardReachesTheTool(@TempDir Path dir) throws Exception {
		byte[] bytes = new byte[200_000];
		new Random(7).nextBytes(bytes);
		Path png = Files.write(dir.resolve("card.png"), bytes);
		assertTrue(CardClipboard.run(new CardClipboard.Route(CardClipboard.Kind.STDIN, List.of("cmp", "-s", "-", png.toString())), png));
	}

	@Test
	@Timeout(20)
	void aStuckToolIsStopped(@TempDir Path dir) throws Exception {
		Path png = Files.write(dir.resolve("card.png"), new byte[200_000]);
		assertFalse(CardClipboard.run(new CardClipboard.Route(CardClipboard.Kind.STDIN, List.of("sleep", "60")), png));
	}
}
