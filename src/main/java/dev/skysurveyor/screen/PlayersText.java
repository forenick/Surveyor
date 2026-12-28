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
	private static final List<Integer> MARKS = List.of(2_500, 1_000, 500, 250, 100, 50, 25, 10, 5, 1);
	private static final int MARKS_SHOWN = 3;
	private static final long HOUR = 3_600_000;

	private PlayersText() {
	}

	static String weight(double weight) {
		return String.format(Locale.ROOT, "%,.1f", weight);
	}

	static String place(int place) {
		return "#" + Format.number(place);
	}

	static String perHour(Double pace) {
		return pace == null ? "" : Format.decimal(pace) + " / h";
	}

	// from 10 hours on the minutes say nothing, it's an estimate
	static String time(Long millis) {
		if (millis == null) return "-";
		return millis < 10 * HOUR ? Format.duration(millis) : Format.number(Math.round(millis / (double) HOUR)) + "h";
	}

	// null when nothing was mined
	static String session(double weight, long millis) {
		if (weight < 0.05) return null;
		String rate = perHour(JournalStats.perHour(weight, millis));
		return "§f" + weight(weight) + (rate.isEmpty() ? "" : " §7" + rate);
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
		for (int mark : MARKS) {
			if (marks.size() > MARKS_SHOWN) break;
			if (mark < place - 1) marks.add(new Mark(mark == 1 ? "#1" : "Top " + Format.number(mark), board.at(mark)));
		}
		return marks;
	}
}
