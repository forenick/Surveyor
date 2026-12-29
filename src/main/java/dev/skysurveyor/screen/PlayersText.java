package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.skysurveyor.coleweight.Standing;
import dev.skysurveyor.coleweight.WeightBoard;
import dev.skysurveyor.coleweight.WeightBoard.Row;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.util.Format;

final class PlayersText {
	private static final int MARKS_SHOWN = 3;

	private PlayersText() {
	}

	static String weight(double weight) {
		return String.format(Locale.ROOT, "%,.1f", weight);
	}

	static String place(int place) {
		return "#" + Format.number(place);
	}

	// #2500, #2,500 or #2.500. 0 while there is no number yet, null for a name
	static Integer placeIn(String query) {
		if (!query.startsWith("#")) return null;
		String digits = query.replaceAll("\\D", "");
		return digits.isEmpty() ? 0 : digits.length() > 9 ? Integer.MAX_VALUE : Integer.valueOf(digits);
	}

	static String perHour(Double pace) {
		return pace == null ? "" : Format.decimal(pace) + " / h";
	}

	// empty without a pace
	static String time(Long millis) {
		return millis == null ? "" : Format.estimate(millis);
	}

	static String toGo(Standing you, Row row) {
		String time = time(you.millisTo(row));
		return "§f" + weight(you.to(row)) + (time.isEmpty() ? "" : " §7" + time);
	}

	static String gained(double weight) {
		return "§a+" + weight(weight);
	}

	static boolean shows(double weight) {
		return weight >= 0.05;
	}

	// null when nothing was mined
	static String session(double weight, long millis) {
		if (!shows(weight)) return null;
		String rate = perHour(JournalStats.perHour(weight, millis));
		return gained(weight) + (rate.isEmpty() ? "" : " §7" + rate);
	}

	// a gem mined moves it a hair, only what the page would show counts
	static boolean same(Standing a, Standing b) {
		if (a == null || b == null) return a == b;
		return a.place() == b.place() && weight(a.weight()).equals(weight(b.weight()));
	}

	record Mark(String name, Row row) {
	}

	// the next place first, then the round numbers above it
	static List<Mark> marks(WeightBoard board, int place) {
		List<Mark> marks = new ArrayList<>();
		if (place > 1) marks.add(new Mark(place(place - 1), board.at(place - 1)));
		for (int mark : WeightBoard.GOALS) {
			if (marks.size() > MARKS_SHOWN) break;
			if (mark < place - 1) marks.add(new Mark(mark == 1 ? "#1" : "Top " + Format.number(mark), board.at(mark)));
		}
		return marks;
	}
}
