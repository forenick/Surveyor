package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.skysurveyor.coleweight.Lookups;
import dev.skysurveyor.coleweight.PlayerNumbers;
import dev.skysurveyor.coleweight.Standing;
import dev.skysurveyor.coleweight.WeightBoard;
import dev.skysurveyor.coleweight.WeightBoard.Row;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.util.Format;

final class PlayersText {
	private static final int MARKS_SHOWN = 3;
	private static final int PARTS_SHOWN = 6;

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

	record Part(String name, double them, Double you) {
	}

	// their biggest first, what's left is one row. you = null without your own
	static List<Part> parts(PlayerNumbers them, PlayerNumbers you) {
		boolean both = you != null && you.weight() != null;
		List<Part> parts = new ArrayList<>();
		double left = them.weight();
		double yours = both ? you.weight() : 0;
		for (Map.Entry<String, Double> part : them.parts().entrySet().stream()
				.sorted(Map.Entry.<String, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).limit(PARTS_SHOWN).toList()) {
			double own = both ? you.parts().getOrDefault(part.getKey(), 0.0) : 0;
			parts.add(new Part(part.getKey().replace("Experience", "XP"), part.getValue(), both ? own : null));
			left -= part.getValue();
			yours -= own;
		}
		if (left >= 0.5 || yours >= 0.5) parts.add(new Part("Other", Math.max(left, 0), both ? Math.max(yours, 0) : null));
		return parts;
	}

	// null when there is nothing to say
	static String problem(Lookups.State state) {
		if (state == null) return null;
		return switch (state) {
			case NO_PROFILE -> "§7No SkyBlock profile";
			case NO_LOGIN -> "§cMinecraft account login failed";
			case TOO_MANY -> "§cToo many, try again in a minute";
			case FAILED -> "§cServer not reached, try again later";
			case ASKING, FOUND -> null;
		};
	}

	static boolean isName(String text) {
		return text.matches("\\w{3,16}");
	}

	static boolean shows(double weight) {
		return weight >= 0.05;
	}

	// the lookup's parts add up to another total than the one on screen
	static boolean apart(PlayerNumbers looked, Double shown) {
		return looked != null && looked.weight() != null && shown != null && Math.round(shown) != Math.round(looked.weight());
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
