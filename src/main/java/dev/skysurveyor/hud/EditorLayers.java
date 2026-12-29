package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudRenderer.Bounds;

final class EditorLayers {
	private EditorLayers() {
	}

	static List<Box> order(List<Box> boxes, Predicate<Box> shownHere) {
		List<Box> order = new ArrayList<>(boxes);
		order.sort(Comparator.comparingInt(box -> shownHere.test(box) ? 2 : box.showInMines ? 1 : 0));
		return order;
	}

	static List<Box> order(List<Box> boxes, Predicate<Box> shownHere, Box picked) {
		List<Box> order = order(boxes, shownHere);
		if (picked != null && order.remove(picked)) order.add(picked);
		return order;
	}

	static <T> T hit(List<T> backToFront, Predicate<T> contains) {
		T hit = null;
		for (T t : backToFront) {
			if (contains.test(t)) hit = t;
		}
		return hit;
	}

	static <T> T below(List<T> backToFront, Predicate<T> contains, T picked) {
		int at = backToFront.indexOf(picked);
		if (at < 0) return null;
		for (int i = 1; i < backToFront.size(); i++) {
			T t = backToFront.get(Math.floorMod(at - i, backToFront.size()));
			if (contains.test(t)) return t;
		}
		return null;
	}

	static String hiddenLine(List<Box> boxes, boolean inMines, boolean inShaft) {
		if (boxes.isEmpty() || boxes.stream().anyMatch(box -> box.visible(inMines, inShaft))) return null;
		List<String> places = new ArrayList<>();
		if (boxes.stream().anyMatch(box -> box.showInMines)) places.add("in the Mines");
		if (boxes.stream().anyMatch(box -> box.showInShaft)) places.add("in shafts");
		if (boxes.stream().anyMatch(box -> box.showElsewhere)) places.add("elsewhere");
		if (places.isEmpty()) return "No box shows anywhere. Click one and pick Show in.";
		String where = places.size() == 1 ? places.getFirst()
				: String.join(", ", places.subList(0, places.size() - 1)) + " and " + places.getLast();
		return "No box shows here. They show " + where + ".";
	}

	static String where(Box box) {
		List<String> places = new ArrayList<>();
		if (box.showInMines) places.add("mines");
		if (box.showInShaft) places.add("shafts");
		if (box.showElsewhere) places.add("elsewhere");
		if (places.isEmpty()) return "Nowhere";
		String where = places.size() == 3 ? "everywhere" : String.join(", ", places);
		return Character.toUpperCase(where.charAt(0)) + where.substring(1);
	}

	static List<Bounds> tags(List<Bounds> hidden, List<Bounds> blocked, int tagWidth, int tagHeight, int screenWidth,
			int screenHeight) {
		List<Bounds> taken = new ArrayList<>();
		for (Bounds b : blocked) taken.add(b.grown(1));
		List<Bounds> tags = new ArrayList<>();
		for (Bounds b : hidden) {
			int right = b.x() + b.width() - tagWidth;
			int above = b.y() - 2 - tagHeight;
			int below = b.y() + b.height() + 2;
			Bounds tag = null;
			for (int[] spot : new int[][] {{right, above}, {right, below}, {b.x(), above}, {b.x(), below}}) {
				int x = Math.max(0, Math.min(screenWidth - tagWidth, spot[0]));
				Bounds at = new Bounds(x, spot[1], tagWidth, tagHeight);
				if (at.y() < 0 || at.y() + tagHeight > screenHeight) continue;
				if (taken.stream().allMatch(t -> t.overlapArea(at) == 0)) {
					tag = at;
					break;
				}
			}
			tags.add(tag);
			if (tag != null) taken.add(tag.grown(1));
		}
		return tags;
	}
}
