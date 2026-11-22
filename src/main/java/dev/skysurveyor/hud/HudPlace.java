package dev.skysurveyor.hud;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import dev.skysurveyor.hud.HudLayout.Anchor;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudRenderer.Bounds;

// where boxes land, w/ boxes stuck to each other. client thread
public final class HudPlace {
	// side of the other box this one sits on
	public enum Side {
		BELOW, ABOVE, RIGHT, LEFT;

		public boolean vertical() {
			return this == BELOW || this == ABOVE;
		}
	}

	public record Size(int width, int height) {
	}

	private HudPlace() {
	}

	// null = not stuck, box gone, or a loop
	public static Box parent(Box box, List<Box> boxes) {
		Box parent = find(box.stickTo, boxes);
		if (parent == null || box.stickSide == null) return null;
		Box up = parent;
		for (int i = 0; i <= boxes.size() && up != null; i++) {
			if (up == box) return null;
			up = up.stickSide == null ? null : find(up.stickTo, boxes);
		}
		return parent;
	}

	// box moves when mover does
	public static boolean follows(Box box, Box mover, List<Box> boxes) {
		Box up = box;
		for (int i = 0; i <= boxes.size() && up != null; i++) {
			up = parent(up, boxes);
			if (up == mover) return true;
		}
		return false;
	}

	private static Box find(String id, List<Box> boxes) {
		if (id == null) return null;
		for (Box box : boxes) {
			if (id.equals(box.id)) return box;
		}
		return null;
	}

	// every shown box + the ones they hang on. a hidden box takes no room: boxes stuck to it take its place
	public static Map<Box, Bounds> place(List<Box> boxes, Function<Box, Size> sizes, Predicate<Box> shown, int screenWidth,
			int screenHeight) {
		Map<Box, Bounds> placed = new IdentityHashMap<>();
		for (Box box : boxes) {
			if (shown.test(box)) place(box, boxes, sizes, shown, screenWidth, screenHeight, placed);
		}
		return placed;
	}

	private static Bounds place(Box box, List<Box> boxes, Function<Box, Size> sizes, Predicate<Box> shown, int screenWidth,
			int screenHeight, Map<Box, Bounds> placed) {
		Bounds done = placed.get(box);
		if (done != null) return done;
		Size size = sizes.apply(box);
		int w = size.width();
		int h = size.height();
		Box parent = parent(box, boxes);
		Bounds bounds;
		if (parent == null) {
			bounds = new Bounds(box.anchorX.start(box.offsetX, w, screenWidth), box.anchorY.start(box.offsetY, h, screenHeight), w, h);
		} else {
			Bounds p = place(parent, boxes, sizes, shown, screenWidth, screenHeight, placed);
			int gap = shown.test(parent) ? HudLayout.MARGIN : 0;
			int pw = gap == 0 ? 0 : p.width();
			int ph = gap == 0 ? 0 : p.height();
			int x = switch (box.stickSide) {
				case RIGHT -> p.x() + pw + gap;
				case LEFT -> p.x() + p.width() - pw - gap - w;
				default -> across(box.anchorX, box.offsetX, p.x(), p.width(), w);
			};
			int y = switch (box.stickSide) {
				case BELOW -> p.y() + ph + gap;
				case ABOVE -> p.y() + p.height() - ph - gap - h;
				default -> across(box.anchorY, box.offsetY, p.y(), p.height(), h);
			};
			bounds = new Bounds(Anchor.clamp(x, w, screenWidth), Anchor.clamp(y, h, screenHeight), w, h);
		}
		placed.put(box, bounds);
		return bounds;
	}

	private static int across(Anchor anchor, int offset, int start, int length, int size) {
		return switch (anchor) {
			case START -> start + offset;
			case MIDDLE -> start + (int) Math.round((length - size) / 2.0) + offset;
			case END -> start + length - size - offset;
		};
	}

	private static int offset(Anchor anchor, int at, int start, int length, int size) {
		return switch (anchor) {
			case START -> at - start;
			case MIDDLE -> at - start - (int) Math.round((length - size) / 2.0);
			case END -> start + length - size - at;
		};
	}

	// box at bounds, stuck to parent at parentBounds. across = which edges line up
	public static void stick(Box box, Box parent, Side side, Anchor across, Bounds parentBounds, Bounds bounds, int screenWidth,
			int screenHeight) {
		// along: own anchors kept as the spot w/o the other box
		free(box, bounds, screenWidth, screenHeight);
		box.stickTo = parent.id;
		box.stickSide = side;
		if (side.vertical()) {
			box.anchorX = across;
			box.offsetX = offset(across, bounds.x(), parentBounds.x(), parentBounds.width(), bounds.width());
		} else {
			box.anchorY = across;
			box.offsetY = offset(across, bounds.y(), parentBounds.y(), parentBounds.height(), bounds.height());
		}
	}

	// own anchors again, at bounds
	public static void free(Box box, Bounds bounds, int screenWidth, int screenHeight) {
		clear(box);
		box.anchorX = Anchor.forPosition(bounds.x(), bounds.width(), screenWidth);
		box.anchorY = Anchor.forPosition(bounds.y(), bounds.height(), screenHeight);
		box.offsetX = box.anchorX.offset(bounds.x(), bounds.width(), screenWidth);
		box.offsetY = box.anchorY.offset(bounds.y(), bounds.height(), screenHeight);
	}

	static void clear(Box box) {
		box.stickTo = null;
		box.stickSide = null;
	}
}
