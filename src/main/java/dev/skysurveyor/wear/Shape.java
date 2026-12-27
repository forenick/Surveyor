package dev.skysurveyor.wear;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;

// boxes in parts that hang on each other, in pixels of 16 to a block: y is up, the front looks at +z
final class Shape {
	private static final int CLEAR = 1;
	private static final int GLOWS = 2;
	private static final float DEGREES = (float) Math.PI / 180;

	// four corners against the clock seen from outside: place, then where in the picture
	record Side(float[] corners, Vector3f normal, boolean clear, boolean glows) {
	}

	record Part(String name, float[] pivot, float[] turn, int parent, List<Move> moves, List<Side> sides) {
		// how far it goes down, back and ahead of its pivot, in its own pixels
		float down() {
			return reach(1, -1);
		}

		float back() {
			return reach(2, -1);
		}

		float ahead() {
			return reach(2, 1);
		}

		private float reach(int axis, int way) {
			float far = 0;
			for (Side side : sides) {
				for (int v = axis; v < side.corners().length; v += 5) far = Math.max(far, side.corners()[v] * way);
			}
			return far;
		}
	}

	// one part on its way: where it hangs, how it's turned in degrees and how big it is
	static final class Joint {
		final float[] place;
		final float[] turn;
		final float[] size = {1, 1, 1};

		private Joint(Part part) {
			place = part.pivot().clone();
			turn = part.turn().clone();
		}
	}

	interface Mover {
		void move(int part, Joint joint);
	}

	final float scale;
	// null for what isn't a pet
	final Gait gait;
	// its highest point at rest, in its own pixels
	final float top;
	final boolean clear;
	final boolean glows;
	final List<Part> parts = new ArrayList<>();

	private Shape(JsonObject json) {
		scale = json.get("scale").getAsFloat();
		gait = json.has("gait") ? Gait.valueOf(json.get("gait").getAsString().toUpperCase(Locale.ROOT)) : null;
		float width = json.get("width").getAsFloat();
		float height = json.get("height").getAsFloat();
		for (JsonElement element : json.getAsJsonArray("parts")) {
			JsonObject part = element.getAsJsonObject();
			List<Move> moves = new ArrayList<>();
			for (JsonElement move : part.getAsJsonArray("moves")) moves.add(Move.parse(move.getAsJsonArray()));
			List<Side> sides = new ArrayList<>();
			for (JsonElement box : part.getAsJsonArray("boxes")) addBox(sides, box.getAsJsonArray(), width, height);
			parts.add(new Part(part.get("name").getAsString(), floats(part.getAsJsonArray("pivot"), 0), floats(part.getAsJsonArray("turn"), 0),
					part.get("parent").getAsInt(), moves, sides));
		}
		clear = parts.stream().flatMap(p -> p.sides().stream()).anyMatch(Side::clear);
		glows = parts.stream().flatMap(p -> p.sides().stream()).anyMatch(Side::glows);
		top = bounds(pose(0))[1].y;
	}

	static Shape parse(String json) {
		return new Shape(JsonParser.parseString(json).getAsJsonObject());
	}

	// a box is place, size, size in the picture, turn, the point it turns round, then a picture place per side
	private static void addBox(List<Side> sides, JsonArray box, float width, float height) {
		float[] at = floats(box, 0);
		float[] size = floats(box, 3);
		float[] pixels = floats(box, 6);
		float[] turn = floats(box, 9);
		float[] round = floats(box, 12);
		Matrix4f place = new Matrix4f().translate(round[0], round[1], round[2]);
		turn(place, turn[0], turn[1], turn[2]).translate(-round[0], -round[1], -round[2]).translate(at[0], at[1], at[2]);
		JsonArray pictures = box.get(15).getAsJsonArray();
		for (Face face : Face.values()) {
			JsonElement picture = pictures.get(face.ordinal());
			if (!picture.isJsonArray()) continue;
			float[] uv = floats(picture.getAsJsonArray(), 0);
			float[] corners = new float[20];
			for (int i = 0; i < 4; i++) {
				Vector3f corner = place.transformPosition(face.corner(i, size));
				corners[i * 5] = corner.x;
				corners[i * 5 + 1] = corner.y;
				corners[i * 5 + 2] = corner.z;
				corners[i * 5 + 3] = (uv[0] + (i > 1 ? pixels[face.across] : 0)) / width;
				corners[i * 5 + 4] = (uv[1] + (i == 1 || i == 2 ? pixels[face.down] : 0)) / height;
			}
			int flags = (int) uv[2];
			sides.add(new Side(corners, place.transformDirection(new Vector3f(face.normal)), (flags & CLEAR) != 0, (flags & GLOWS) != 0));
		}
	}

	private static float[] floats(JsonArray from, int start) {
		float[] three = new float[3];
		for (int i = 0; i < 3; i++) three[i] = from.get(start + i).getAsFloat();
		return three;
	}

	private static Matrix4f turn(Matrix4f matrix, float x, float y, float z) {
		return matrix.rotateZYX(z * DEGREES, y * DEGREES, x * DEGREES);
	}

	// in the order of the pictures. corners are 0 or 1 of the size, from the picture's top left down, right and up
	private enum Face {
		FRONT(0, 1, "011001101111", 0, 0, 1), BACK(0, 1, "110100000010", 0, 0, -1), RIGHT(2, 1, "111101100110", 1, 0, 0),
		LEFT(2, 1, "010000001011", -1, 0, 0), TOP(0, 2, "010011111110", 0, 1, 0), BOTTOM(0, 2, "001000100101", 0, -1, 0);

		private final int across;
		private final int down;
		private final String corners;
		private final Vector3f normal;

		Face(int across, int down, String corners, int x, int y, int z) {
			this.across = across;
			this.down = down;
			this.corners = corners;
			normal = new Vector3f(x, y, z);
		}

		Vector3f corner(int i, float[] size) {
			return new Vector3f(on(i * 3) * size[0], on(i * 3 + 1) * size[1], on(i * 3 + 2) * size[2]);
		}

		private int on(int at) {
			return corners.charAt(at) - '0';
		}
	}

	// where every part is at this moment
	Matrix4f[] pose(double seconds) {
		return pose(seconds, new Matrix4f(), (part, joint) -> {
		});
	}

	// with more on top of its own moves, whole is for all of it together
	Matrix4f[] pose(double seconds, Matrix4f whole, Mover mover) {
		Matrix4f[] pose = new Matrix4f[parts.size()];
		for (int i = 0; i < pose.length; i++) {
			Part part = parts.get(i);
			Joint joint = new Joint(part);
			for (Move move : part.moves()) {
				(move.kind() == 't' ? joint.turn : move.kind() == 'p' ? joint.place : joint.size)[move.axis()] += move.at(seconds);
			}
			mover.move(i, joint);
			Matrix4f matrix = new Matrix4f(part.parent() < 0 ? whole : pose[part.parent()]).translate(joint.place[0], joint.place[1], joint.place[2]);
			pose[i] = turn(matrix, joint.turn[0], joint.turn[1], joint.turn[2]).scale(joint.size[0], joint.size[1], joint.size[2]);
		}
		return pose;
	}

	// its lowest and its highest corner, in its own pixels
	Vector3f[] bounds(Matrix4f[] pose) {
		Vector3f low = new Vector3f(Float.POSITIVE_INFINITY);
		Vector3f high = new Vector3f(Float.NEGATIVE_INFINITY);
		Vector3f point = new Vector3f();
		for (int i = 0; i < pose.length; i++) {
			for (Side side : parts.get(i).sides()) {
				float[] c = side.corners();
				for (int v = 0; v < c.length; v += 5) {
					pose[i].transformPosition(c[v], c[v + 1], c[v + 2], point);
					low.min(point);
					high.max(point);
				}
			}
		}
		return new Vector3f[] {low, high};
	}
}
