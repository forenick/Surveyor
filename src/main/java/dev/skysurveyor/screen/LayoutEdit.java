package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

final class LayoutEdit {
	// saved in the layout lists, ids after it sit on the right, so it can't be renamed
	static final String RIGHT = "right";

	private LayoutEdit() {
	}

	static List<String> shown(List<String> saved, List<String> catalogue, List<String> defaults) {
		List<String> shown = new ArrayList<>();
		for (String id : saved) {
			if (catalogue.contains(id) && !shown.contains(id)) shown.add(id);
		}
		return shown.stream().allMatch(RIGHT::equals) ? defaults : shown;
	}

	static List<String> sided(List<String> shown) {
		if (shown.contains(RIGHT)) return shown;
		List<String> list = new ArrayList<>(shown);
		list.add(RIGHT);
		return list;
	}

	static List<String> withSide(List<String> catalogue) {
		List<String> list = new ArrayList<>(catalogue);
		list.add(RIGHT);
		return list;
	}

	static List<String> hidden(List<String> shown, List<String> catalogue) {
		return catalogue.stream().filter(id -> !id.equals(RIGHT) && !shown.contains(id)).toList();
	}

	static List<String> show(List<String> shown, String id, int to) {
		List<String> list = new ArrayList<>(shown);
		int from = list.indexOf(id);
		if (from >= 0) {
			list.remove(from);
			if (from < to) to--;
		}
		list.add(Math.clamp(to, 0, list.size()), id);
		return list;
	}

	static List<String> show(List<String> shown, String id) {
		int marker = shown.indexOf(RIGHT);
		return show(shown, id, marker < 0 ? shown.size() : marker);
	}

	static List<String> hide(List<String> shown, String id) {
		if (id.equals(RIGHT) || columns(shown) <= 1 || !shown.contains(id)) return shown;
		return shown.stream().filter(other -> !other.equals(id)).toList();
	}

	private static long columns(List<String> shown) {
		return shown.stream().filter(id -> !id.equals(RIGHT)).count();
	}

	// ids a newer version wrote stay at the end, so going back loses nothing
	static List<String> saved(List<String> shown, List<String> before, List<String> catalogue) {
		List<String> saved = new ArrayList<>(shown);
		if (!saved.isEmpty() && saved.getLast().equals(RIGHT)) saved.removeLast();
		for (String id : before) {
			if (!catalogue.contains(id) && !saved.contains(id)) saved.add(id);
		}
		return saved;
	}

	static int gap(double mouseY, List<int[]> topAndHeight) {
		int gap = 0;
		for (int[] row : topAndHeight) {
			if (mouseY >= row[0] + row[1] / 2.0) gap++;
		}
		return gap;
	}

	static int titleTo(List<String> shown, List<String> titles, int gap, int left, boolean pastMiddle) {
		if (gap == left && shown.contains(RIGHT)) return shown.indexOf(RIGHT) + (pastMiddle ? 1 : 0);
		if (gap < titles.size()) return shown.indexOf(titles.get(gap));
		return shown.indexOf(titles.getLast()) + 1;
	}
}
