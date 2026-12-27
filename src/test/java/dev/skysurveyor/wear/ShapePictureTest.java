package dev.skysurveyor.wear;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.wear.ShapePicture.Model;
import dev.skysurveyor.wear.ShapePicture.Pixels;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapePictureTest {
	private static final int WIDE = 60;
	private static final int HIGH = 40;
	// a cube of 8 whose front has the left half of the picture and its other sides the right half
	private static final String CUBE = """
			{"width":16,"height":8,"scale":1,"parts":[{"name":"cube","pivot":[0,0,0],"turn":[0,0,0],"parent":-1,"moves":[],
			"boxes":[[-4,0,-4,8,8,8,8,8,8,0,0,0,0,0,0,[[0,0,0],[8,0,0],[8,0,0],[8,0,0],[8,0,0],[8,0,0]]]]}]}""";

	private static int[] cube(int front, int rest, float yaw) {
		int[] argb = new int[16 * 8];
		for (int i = 0; i < argb.length; i++) argb[i] = i % 16 < 8 ? front : rest;
		return ShapePicture.of(List.of(new Model(Shape.parse(CUBE), new Pixels(16, 8, argb), null)), yaw, 0, WIDE, HIGH);
	}

	private static int middle(int[] picture) {
		return picture[HIGH / 2 * WIDE + WIDE / 2];
	}

	@Test
	void everythingFitsItsPicture() {
		for (Wearable wearable : Wearable.values()) {
			int[] picture = WearPictures.still(wearable, wearable.picture(Gem.TOPAZ), WIDE, HIGH);
			assertTrue(Arrays.stream(picture).filter(argb -> argb >>> 24 > 200).count() > 40, wearable.id + " is there");
			for (int x = 0; x < WIDE; x++) assertEquals(0, picture[x] | picture[(HIGH - 1) * WIDE + x], wearable.id + " sticks out");
			for (int y = 0; y < HIGH; y++) assertEquals(0, picture[y * WIDE] | picture[y * WIDE + WIDE - 1], wearable.id + " sticks out");
		}
	}

	@Test
	void nearestSideIsInFront() {
		int front = middle(cube(0xFFFF0000, 0xFF0000FF, 0));
		assertTrue((front >> 16 & 0xFF) > 150 && (front & 0xFF) == 0, Integer.toHexString(front));
		int back = middle(cube(0xFFFF0000, 0xFF0000FF, 180));
		assertTrue((back & 0xFF) > 150 && (back >> 16 & 0xFF) == 0, Integer.toHexString(back));
	}

	@Test
	void smallerPictureHasSoftEdges() {
		int[] picture = cube(0xFFFFFFFF, 0xFFFFFFFF, 20);
		assertTrue(Arrays.stream(picture).anyMatch(argb -> argb >>> 24 > 0 && argb >>> 24 < 255));
		assertEquals(0xFF, middle(picture) >>> 24);
	}
}
