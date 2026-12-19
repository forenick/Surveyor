package dev.skysurveyor.card;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResampleTest {
	@Test
	void halvingAveragesFourPixels() {
		SkinFill.Layer src = new SkinFill.Layer(2, 2, new int[] {0xFF000000, 0xFFFFFFFF, 0xFF000000, 0xFFFFFFFF});
		assertEquals(0xFF808080, Resample.area(src, 1, 1).argb()[0]);
	}

	@Test
	void seeThroughPixelsDoNotDarkenTheColour() {
		SkinFill.Layer src = new SkinFill.Layer(2, 1, new int[] {0xFFFF0000, 0x00000000});
		assertEquals(0x80FF0000, Resample.area(src, 1, 1).argb()[0]);
		assertEquals(0, Resample.area(new SkinFill.Layer(1, 1, new int[] {0}), 1, 1).argb()[0]);
	}

	@Test
	void unevenScalesCoverEveryPixelOnce() {
		int[] white = new int[5 * 3];
		Arrays.fill(white, 0xFFFFFFFF);
		for (int p : Resample.area(new SkinFill.Layer(5, 3, white), 2, 2).argb()) assertEquals(0xFFFFFFFF, p);
	}

	@Test
	void squarePadsInTheMiddle() {
		SkinFill.Layer sq = Resample.square(new SkinFill.Layer(1, 3, new int[] {1, 2, 3}));
		assertEquals(3, sq.width());
		assertEquals(3, sq.height());
		assertEquals(0, sq.argb()[0]);
		assertEquals(1, sq.argb()[1]);
		assertEquals(3, sq.argb()[7]);
	}
}
