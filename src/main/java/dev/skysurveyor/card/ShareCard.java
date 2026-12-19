package dev.skysurveyor.card;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.FiestaUse;
import dev.skysurveyor.journal.FlaskUse;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.screen.JournalText;
import dev.skysurveyor.util.Format;

public record ShareCard(long start, long end, long lengthMillis, int shafts, Use fiesta, String coins, String perHour, String allTime,
		List<Cell> cells, List<Row> rows, int more) {
	public static final int ROWS = 9;
	public static final int ALL_TIME_SESSIONS = 5;
	static final double FLASK_PART = 0.9;

	public record Use(int shafts, int of) {
		public boolean any() {
			return shafts > 0;
		}

		public boolean all() {
			return shafts > 0 && shafts == of;
		}
	}

	public record Cell(String id, String label, String value) {
	}

	public record Journal(int sessions, Double coinsPerHour, Long averageSpawn, int metalTier) {
	}

	public record Row(String name, Long spawnMillis, String spawn, boolean faster, double bar, String inside, String corpses, String mined,
			String efficiency, String coins, String cold, boolean flask, String flaskTime, boolean fiesta) {
	}

	public static ShareCard of(SessionSummary session, Worth worth, Function<JournalEntry, Double> shaftCoins, Journal journal) {
		JournalText.Card card = JournalText.Card.of(session, worth);
		FiestaUse fiestaUse = FiestaUse.of(session.entries());
		FlaskUse flask = FlaskUse.of(session.entries());

		List<Cell> cells = new ArrayList<>();
		cells.add(new Cell("spawn", "Avg spawn", JournalText.cardValue("spawn", card)));
		cells.add(new Cell("lapis", "Lapis", lapis(session)));
		cells.add(new Cell("powder", "Powder", JournalText.cardValue("powder", card)));
		String efficiency = JournalText.cardValue("eff", card);
		if (efficiency != null) cells.add(new Cell("eff", "Efficiency", efficiency));
		if (flask.any()) cells.add(new Cell("flask", "Flask", "§f" + flask.shafts() + " of " + flask.known()));

		long slowest = JournalText.slowestSpawn(session.entries());
		List<Row> rows = new ArrayList<>();
		List<JournalEntry> shown = shown(session.entries());
		for (JournalEntry entry : shown) rows.add(row(entry, journal, slowest, shaftCoins.apply(entry)));

		String allTime = journal.sessions() >= ALL_TIME_SESSIONS && journal.coinsPerHour() != null ? JournalText.rate(journal.coinsPerHour()) : null;
		return new ShareCard(session.start(), session.end(), session.lengthMillis(), session.shafts(), new Use(fiestaUse.shafts(), fiestaUse.known()),
				JournalText.cardValue("coins", card), JournalText.rate(worth.perHour()), allTime, List.copyOf(cells), List.copyOf(rows),
				session.entries().size() - shown.size());
	}

	static List<JournalEntry> shown(List<JournalEntry> entries) {
		if (entries.size() <= ROWS) return entries;
		int room = ROWS - 1;
		int mined = (int) entries.stream().filter(entry -> !NotMined.of(entry)).count();
		int notMined = Math.max(0, room - mined);
		List<JournalEntry> shown = new ArrayList<>();
		for (JournalEntry entry : entries) {
			if (shown.size() == room) break;
			if (!NotMined.of(entry)) shown.add(entry);
			else if (notMined > 0) {
				shown.add(entry);
				notMined--;
			}
		}
		return shown;
	}

	private static String lapis(SessionSummary session) {
		CorpseCount lapis = CorpseCounts.of(session.entries()).get(CorpseType.LAPIS.label());
		return lapis == null ? "§8-" : "§9" + lapis.looted() + "/" + lapis.total();
	}

	private static Row row(JournalEntry entry, Journal journal, long slowest, Double coins) {
		Long spawn = entry.searchMillis();
		boolean faster = spawn != null && JournalText.fasterSpawn(spawn, journal.averageSpawn());
		double bar = spawn == null ? 0 : spawn / (double) Math.max(1, slowest);
		Long flaskMillis = entry.flaskMillis();
		boolean flask = flaskMillis != null && flaskMillis > 0;
		String flaskTime = flask && flaskMillis < entry.durationMillis() * FLASK_PART ? "§7" + Format.duration(flaskMillis) : null;
		return new Row(JournalText.shaftCell(entry), spawn, JournalText.spawnCell(spawn), faster, bar, "§f" + Format.duration(entry.durationMillis()),
				JournalText.shortCorpses(entry), JournalText.mined(entry, journal.metalTier()), JournalText.efficiency(entry), JournalText.coinText(coins),
				JournalText.coldOrFroze(entry), flask, flaskTime, Boolean.TRUE.equals(entry.fiesta()));
	}
}
