package dev.skysurveyor.card;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkinFillTest {
	@Test
	void heroMatchesCompose() throws IOException {
		assertMatches("hero", "surveyor", true);
	}

	@Test
	void slimHeroMatchesCompose() throws IOException {
		assertMatches("hero-slim", "parka", true);
	}

	@Test
	void headIconMatchesCompose() throws IOException {
		assertMatches("headicon", "parka", false);
	}

	@Test
	void slimMapsLineUpWithWide() throws IOException {
		SkinFill.Layer wide = png("/assets/skysurveyor/textures/card/hero-inner.png");
		SkinFill.Layer slim = png("/assets/skysurveyor/textures/card/hero-slim-inner.png");
		assertEquals(wide.width(), slim.width());
		assertEquals(wide.height(), slim.height());
	}

	@Test
	void legacySkinGetsLeftLimbsMirrored() {
		int[] old = new int[64 * 32];
		old[20 * 64 + 0] = 0xFF112233;
		old[20 * 64 + 40] = 0x00445566;
		int[] skin = SkinFill.skin64(64, 32, old);
		assertEquals(64 * 64, skin.length);
		assertEquals(0xFF112233, skin[52 * 64 + 27]);
		assertEquals(0xFF445566, skin[52 * 64 + 43]);
		assertEquals(0xFF445566, skin[20 * 64 + 40]);
	}

	@Test
	void legacyOpaqueHatIsCleared() {
		int[] old = new int[64 * 32];
		Arrays.fill(old, 0xFF808080);
		int[] skin = SkinFill.skin64(64, 32, old);
		assertEquals(0x00808080, skin[8 * 64 + 40]);
		assertEquals(0xFF808080, skin[8 * 64 + 8]);
		int[] modern = new int[64 * 64];
		Arrays.fill(modern, 0xFF808080);
		assertEquals(0xFF808080, SkinFill.skin64(64, 64, modern)[8 * 64 + 40]);
	}

	@Test
	void transparentOuterLeavesInnerAndEmptyPixelsStayEmpty() throws IOException {
		int[] skin = new int[64 * 64];
		Arrays.fill(skin, 0x00FFFFFF);
		SkinFill.Layer out = SkinFill.fill(SkinFill.skin64(64, 64, skin), pose("headicon", false));
		SkinFill.Layer inner = png("/assets/skysurveyor/textures/card/headicon-inner.png");
		for (int i = 0; i < out.argb().length; i++) {
			boolean covered = inner.argb()[i] >>> 24 > 127;
			assertEquals(covered ? 0xFF : 0, out.argb()[i] >>> 24);
		}
	}

	@Test
	void badSizesAreRefused() {
		assertThrows(IllegalArgumentException.class, () -> SkinFill.skin64(32, 32, new int[32 * 32]));
		assertThrows(IllegalArgumentException.class, () -> SkinFill.fill(new int[64 * 32], null));
	}

	private static void assertMatches(String pose, String skin, boolean prop) throws IOException {
		SkinFill.Layer skinPng = png("/card/skin-" + skin + ".png");
		int[] pixels = SkinFill.skin64(skinPng.width(), skinPng.height(), skinPng.argb());
		SkinFill.Layer got = SkinFill.fill(pixels, pose(pose, prop));
		SkinFill.Layer want = png("/card/" + pose + "-" + skin + ".png");
		assertEquals(want.width(), got.width());
		assertEquals(want.height(), got.height());
		int worst = 0;
		int off = 0;
		int covered = 0;
		for (int i = 0; i < want.argb().length; i++) {
			int a = want.argb()[i];
			int b = got.argb()[i];
			if (a >>> 24 != 0) covered++;
			if (a >>> 24 == 0 && b >>> 24 == 0) continue;
			int d = 0;
			for (int shift = 0; shift < 32; shift += 8) d = Math.max(d, Math.abs((a >>> shift & 0xFF) - (b >>> shift & 0xFF)));
			worst = Math.max(worst, d);
			if (d > 0) off++;
		}
		assertTrue(covered > 10_000, pose + " covers " + covered);
		assertTrue(worst <= 1, pose + " differs by " + worst);
		assertTrue(off < covered / 100, pose + " has " + off + " pixels off by one");
	}

	private static SkinFill.Pose pose(String name, boolean prop) throws IOException {
		String dir = "/assets/skysurveyor/textures/card/" + name;
		return new SkinFill.Pose(png(dir + "-inner.png"), png(dir + "-outer.png"), prop ? png(dir + "-prop.png") : null);
	}

	private static SkinFill.Layer png(String path) throws IOException {
		try (InputStream in = SkinFillTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			BufferedImage img = ImageIO.read(in);
			int w = img.getWidth();
			int h = img.getHeight();
			return new SkinFill.Layer(w, h, img.getRGB(0, 0, w, h, null, 0, w));
		}
	}
}
