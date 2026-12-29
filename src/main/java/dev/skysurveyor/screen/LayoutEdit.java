package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

final class LayoutEdit {
	private LayoutEdit() {
	}

	static List<String> shown(List<String> saved, List<String> catalogue, List<String> defaults) {
		List<String> shown = saved.stream().filter(catalogue::contains).distinct().toList();
		return shown.isEmpty() ? defaults : shown;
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

	static List<String> hide(List<String> shown, String id) {
		if (shown.size() <= 1) return shown;
		return shown.stream().filter(other -> !other.equals(id)).toList();
	}

	static int gap(double mouseY, List<int[]> topAndHeight) {
		int gap = 0;
		for (int[] row : topAndHeight) {
			if (mouseY >= row[0] + row[1] / 2.0) gap++;
		}
		return gap;
	}
}
