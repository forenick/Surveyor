package dev.skysurveyor.screen;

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
	private static final String COLEWEIGHT = "coleweight";
	static final ListTable.Column SESSION = new ListTable.Column("session", "Session", false, 13, 0);
	private static final List<ListTable.Column> ALL = List.of(new ListTable.Column(GEMS, "Mined (Fine)", false, 13, 0),
			new ListTable.Column("length", "Time", true, 10, 3), new ListTable.Column("shafts", "Shafts", true, 9, 4),
			new ListTable.Column("coins", "Coins", true, 10, 0), new ListTable.Column(RATE, "Coins / h", true, 11, 2),
			new ListTable.Column("spawn", "Avg spawn", true, 10, 10), new ListTable.Column("rate", "Shafts / h", true, 10, 11),
			new ListTable.Column("powder", "Powder", true, 10, 8), new ListTable.Column(LAPIS, "Lapis", true, 8, 7),
			new ListTable.Column("mined", "Mined shafts", true, 10, 9), new ListTable.Column("perShaft", "Coins / shaft", true, 11, 5),
			new ListTable.Column(COLEWEIGHT, "Coleweight", true, 10, 6));
	private static final List<String> DEFAULTS = List.of(GEMS, "length", "shafts", "coins", RATE);
	static final ColumnSet SET = new ColumnSet(ALL, DEFAULTS, JournalLayout.SESSIONS);

	private SessionColumns() {
	}

	static List<String> shown(JournalLayout layout) {
		return SET.shown(layout.sessions());
	}

	static JournalLayout with(JournalLayout layout, List<String> shown) {
		return layout.withSessions(SET.saved(shown, layout.sessionList()));
	}

	static String text(String id, SessionSum sum, Double average, Long usualSpawn) {
		return switch (id) {
			case "length" -> "§7" + Format.duration(sum.worth().moneyMillis());
			case "shafts" -> "§7" + sum.totals().shafts();
			case "coins" -> coinText(sum.worth().coins());
			case RATE -> sum.worth().perHour() == null ? "§7-" : SessionSum.rateColour(sum.worth().perHour(), average) + Coins.format(sum.worth().perHour());
			case "spawn" -> sum.spawn(usualSpawn);
			case "rate" -> JournalText.shaftRate(sum.totals().shaftsPerHour());
			case "powder" -> "§b" + Format.number(sum.totals().powder());
			case LAPIS -> Integer.toString(sum.totals().lapis());
			case "mined" -> "§f" + sum.totals().mined();
			case "perShaft" -> coinText(sum.worth().perShaft());
			case COLEWEIGHT -> PlayersText.shows(sum.coleweight()) ? PlayersText.gained(sum.coleweight()) : "§7-";
			default -> "";
		};
	}
}
