package dev.skysurveyor.cosmetics.art;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DrawingTest {
	private static int[] frame(Drawing drawing, int width, int frame) {
		int wide = Canvas.wide(width);
		int[] out = new int[wide * Canvas.HIGH];
		drawing.frame(width, frame, 0, 0, (x, y, argb) -> out[y * wide + x] = argb);
		return out;
	}

	private static long change(int[] a, int[] b) {
		long sum = 0;
		for (int i = 0; i < a.length; i++) {
			for (int shift = 0; shift < 32; shift += 8) sum += Math.abs((a[i] >>> shift & 255) - (b[i] >>> shift & 255));
		}
		return sum;
	}

	@Test
	void theFieldBehindTheLettersIsFilledAndStaysDark() {
		for (Drawing drawing : Drawing.values()) {
			for (int width : new int[]{Drawing.fit(16), 100, 260}) {
				int[] pixels = frame(drawing, width, 13);
				for (int y = 2; y < 8 * Canvas.DETAIL; y++) {
					for (int x = 10; x < (width - 5) * Canvas.DETAIL; x++) {
						int pixel = pixels[(y + Canvas.ABOVE * Canvas.DETAIL) * Canvas.wide(width) + x + Canvas.BESIDE * Canvas.DETAIL];
						String where = drawing + " " + width + " at " + x + ", " + y;
						assertTrue(pixel >>> 24 == 255, where);
						if (y > 4 && y < 14) assertTrue(Shades.brightness(Shades.rgb(pixel)) < 0.2, where);
					}
				}
			}
		}
	}

	@Test
	void theLastFrameRunsOverIntoTheFirst() {
		for (Drawing drawing : Drawing.values()) {
			int[][] frames = new int[Drawing.FRAMES][];
			for (int i = 0; i < frames.length; i++) frames[i] = frame(drawing, 80, i);
			long[] steps = new long[frames.length - 1];
			for (int i = 0; i < steps.length; i++) steps[i] = change(frames[i], frames[i + 1]);
			long most = Arrays.stream(steps).max().orElseThrow();
			long around = change(frames[frames.length - 1], frames[0]);
			assertTrue(around > 0 && around < most * 1.2, drawing + ": " + around + " against " + most);
		}
	}
}
