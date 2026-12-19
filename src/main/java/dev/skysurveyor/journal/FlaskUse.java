package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.List;

public record FlaskUse(int shafts, int known, long millis) {
	public record Stretch(int first, int last) {
		public int size() {
			return last - first + 1;
		}

		public boolean has(int index) {
			return index >= first && index <= last;
		}
	}

	public static FlaskUse of(List<JournalEntry> entries) {
		int shafts = 0;
		int known = 0;
		long millis = 0;
		for (JournalEntry entry : entries) {
			Long flask = entry.flaskMillis();
			if (flask == null) continue;
			known++;
			if (flask <= 0) continue;
			shafts++;
			millis += flask;
		}
		return new FlaskUse(shafts, known, millis);
	}

	public static List<Stretch> stretches(List<JournalEntry> entries) {
		List<Stretch> out = new ArrayList<>();
		int first = -1;
		for (int i = 0; i <= entries.size(); i++) {
			boolean on = i < entries.size() && ran(entries.get(i));
			if (on && first < 0) first = i;
			if (!on && first >= 0) {
				out.add(new Stretch(first, i - 1));
				first = -1;
			}
		}
		return out;
	}

	public static boolean ran(JournalEntry entry) {
		Long flask = entry.flaskMillis();
		return flask != null && flask > 0;
	}

	public boolean any() {
		return shafts > 0;
	}
}
