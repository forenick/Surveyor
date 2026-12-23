package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.money.Coins;
import dev.skysurveyor.settings.JournalLayout;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.coinText;

// the columns after the session itself. ids are saved, so they never change
final class SessionColumns {
	static final String GEMS = "gems";
	static final String RATE = "coinRate";
	static final String LAPIS = "lapis";
	static final ListTable.Column SESSION = new ListTable.Column("session", "Session", false, 13, 0);
	static final List<ListTable.Column> ALL = List.of(new ListTable.Column(GEMS, "Mined (Fine)", false, 13, 0),
			new ListTable.Column("length", "Length", true, 10, 3), new ListTable.Column("shafts", "Shafts", true, 9, 4),
			new ListTable.Column("coins", "Coins", true, 10, 0), new ListTable.Column(RATE, "Coins / h", true, 11, 2),
			new ListTable.Column("spawn", "Avg spawn", true, 10, 9), new ListTable.Column("rate", "Shafts / h", true, 10, 10),
			new ListTable.Column("powder", "Powder", true, 10, 7), new ListTable.Column(LAPIS, "Lapis", true, 8, 6),
			new ListTable.Column("mined", "Mined shafts", true, 10, 8), new ListTable.Column("perShaft", "Coins / shaft", true, 11, 5));
	static final List<String> DEFAULTS = List.of(GEMS, "length", "shafts", "coins", RATE);
	// the older screen has these two as columns, and takes them from the same saved list
	private static final List<String> SESSION_IDS = List.of("date", "start");

	private SessionColumns() {
	}

	static List<String> ids() {
		return ALL.stream().map(ListTable.Column::key).toList();
	}

	static ListTable.Column of(String id) {
		return ALL.stream().filter(c -> c.key().equals(id)).findFirst().orElseThrow();
	}

	static List<String> shown(JournalLayout layout) {
		return layout.sessions() == null ? DEFAULTS : LayoutEdit.shown(layout.sessions(), ids(), DEFAULTS);
	}

	// ids this list doesn't have stay in the file: another version may know them
	static JournalLayout with(JournalLayout layout, List<String> shown) {
		List<String> saved = new ArrayList<>(SESSION_IDS);
		saved.addAll(shown);
		for (String id : layout.sessionList()) if (!saved.contains(id) && !ids().contains(id)) saved.add(id);
		return layout.withSessions(saved);
	}

	static String text(String id, SessionSum sum, Double average, Long usualSpawn) {
		return switch (id) {
			case "length" -> "§7" + Format.duration(sum.totals().millis());
			case "shafts" -> "§7" + sum.totals().shafts();
			case "coins" -> coinText(sum.worth().coins());
			case RATE -> sum.worth().perHour() == null ? "§7-" : SessionSum.rateColour(sum.worth().perHour(), average) + Coins.format(sum.worth().perHour());
			case "spawn" -> sum.spawn(usualSpawn);
			case "rate" -> JournalText.shaftRate(sum.totals().shaftsPerHour());
			case "powder" -> "§b" + Format.number(sum.totals().powder());
			case LAPIS -> Integer.toString(sum.totals().lapis());
			case "mined" -> "§f" + sum.totals().mined();
			case "perShaft" -> coinText(sum.worth().perShaft());
			default -> "";
		};
	}
}
