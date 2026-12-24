package dev.skysurveyor.wear;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import javax.imageio.ImageIO;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapeTest {
	private static final String BOX = """
			{"width":16,"height":16,"scale":1,"parts":[
			{"name":"a","pivot":[0,10,0],"turn":[0,0,0],"parent":-1,"moves":[["rz",90,1,0,"sin"]],"boxes":[]},
			{"name":"b","pivot":[0,2,0],"turn":[0,0,0],"parent":0,"walks":true,"moves":[["px",4,1,0,"sin"]],
			"boxes":[[0,0,0,2,4,6,2,4,6,0,0,0,1,2,3,[[0,0,0],[2,0,1],[0,4,2],[6,4,3],0,[0,10,0]]]]}]}""";

	@Test
	void everyWearableHasItsShapeAndPictures() throws IOException {
		for (Wearable wearable : Wearable.values()) {
			Shape shape = Shapes.read(wearable);
			assertTrue(shape.parts.stream().anyMatch(p -> !p.sides().isEmpty()), wearable.id);
			for (Gem gem : wearable.gem ? List.of(Gem.values()) : List.of(Gem.AMETHYST)) {
				picture(wearable.picture(gem));
				if (shape.glows) picture(wearable.picture(gem) + "_glow");
			}
		}
	}

	private static void picture(String name) throws IOException {
		try (InputStream in = ShapeTest.class.getResourceAsStream("/assets/skysurveyor/textures/cosmetic/" + name + ".png")) {
			assertNotNull(in, name);
			BufferedImage image = ImageIO.read(in);
			assertTrue(image.getWidth() >= 16, name);
		}
	}

	@Test
	void sidesFaceOutward() {
		for (Wearable wearable : Wearable.values()) {
			for (Shape.Part part : Shapes.read(wearable).parts) {
				for (Shape.Side side : part.sides()) {
					float[] c = side.corners();
					Vector3f down = new Vector3f(c[5] - c[0], c[6] - c[1], c[7] - c[2]);
					Vector3f across = new Vector3f(c[10] - c[5], c[11] - c[6], c[12] - c[7]);
					Vector3f out = down.cross(across);
					if (out.length() > 1e-4) assertTrue(out.dot(side.normal()) > 0, wearable.id + " " + side.normal());
				}
			}
		}
	}

	@Test
	void picturePlaces() {
		Shape shape = Shape.parse(BOX);
		List<Shape.Side> sides = shape.parts.get(1).sides();
		assertEquals(5, sides.size(), "a side without a picture isn't drawn");
		float[] front = sides.getFirst().corners();
		assertEquals(List.of(0f, 4f, 6f, 0f, 0f), List.of(front[0], front[1], front[2], front[3], front[4]), "top left of the front");
		assertEquals(List.of(2f, 0f, 6f, 2 / 16f, 4 / 16f), List.of(front[10], front[11], front[12], front[13], front[14]), "bottom right of the front");
		assertTrue(sides.get(1).clear() && !sides.get(1).glows());
		assertTrue(sides.get(2).glows() && !sides.get(2).clear());
	}

	@Test
	void partsMoveWithTheirParent() {
		Shape shape = Shape.parse(BOX);
		near(new Vector3f(0, 12, 0), shape.pose(0, 1)[1]);
		// a quarter turn to the left puts b at the left of a, and its own step of 4 points up then
		near(new Vector3f(-2, 14, 0), shape.pose(0.25, 1)[1]);
		near(new Vector3f(-2, 10, 0), shape.pose(0.25, 0)[1]);
	}

	private static void near(Vector3f expected, Matrix4f pose) {
		Vector3f at = pose.transformPosition(new Vector3f());
		assertTrue(at.distance(expected) < 1e-3, at + " instead of " + expected);
	}
}
