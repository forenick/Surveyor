package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

public final class BarFit {
	public record Fit(boolean word, List<Integer> rows) {
	}

	private BarFit() {
	}

	public static Fit fit(int room, int word, List<Integer> left, int gap, int right) {
		int all = 0;
		for (int width : left) all += width + gap;
		if (word + all + right <= room) return new Fit(word > 0, List.of(left.size()));
		if (all + right <= room) return new Fit(false, List.of(left.size()));
		List<Integer> rows = new ArrayList<>();
		int used = right;
		int count = 0;
		for (int width : left) {
			if (count > 0 && used + width > room) {
				rows.add(count);
				used = 0;
				count = 0;
			}
			used += width + gap;
			count++;
		}
		rows.add(count);
		return new Fit(false, rows);
	}
}
