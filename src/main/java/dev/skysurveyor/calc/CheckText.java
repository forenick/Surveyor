package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.util.Format;

public record CheckText(DayText.Sessions sessions) {
	private static String gem(JournalEntry shaft) {
		GameData.Gem gem = GameData.defaults().gem(shaft.shaftType());
		return gem == null ? "Mineshaft" : gem.name();
	}

	private String ago(JournalEntry shaft) {
		return Format.ago(sessions.now() - shaft.enteredAt());
	}

	public String session(long id) {
		return sessions.name(id);
	}

	public String shaft(JournalEntry shaft) {
		return gem(shaft) + ", " + ago(shaft);
	}

	public String row(TableChecks.Without row) {
		if (row.shaft() != null) return "Without " + shaft(row.shaft());
		String name = session(row.session());
		return "Without " + (name.startsWith("Today") || name.startsWith("Yesterday") ? name.toLowerCase(Locale.ROOT) : name);
	}

	public String line(TableChecks.Without row) {
		return "Without " + (row.shaft() == null ? sessions.your(row.session()) : "your " + gem(row.shaft()) + " shaft, " + ago(row.shaft()));
	}

	public static String changed(TableChecks.Changed changed) {
		return changed.cells() + " cells changed with your last shaft";
	}

	public List<String> lines(TableChecks checks, LeftOut leftOut, List<JournalEntry> journal) {
		List<String> lines = new ArrayList<>();
		LeftOut known = leftOut.known(journal);
		if (!known.isEmpty()) {
			List<String> names = new ArrayList<>(known.sessions().stream().map(this::session).toList());
			journal.stream().filter(entry -> known.shafts().contains(entry.enteredAt())).forEach(entry -> names.add(shaft(entry)));
			lines.add(known.text() + ": " + String.join("; ", names));
		}
		if (checks == null) return lines;
		if (checks.changed() != null) {
			lines.add(changed(checks.changed()) + (checks.changed().most() == null ? "" : ", " + checks.changed().most().text()));
		}
		for (TableChecks.Without row : checks.rows()) {
			List<String> parts = new ArrayList<>(List.of(row.cells() + " cells"));
			row.moved().forEach(moved -> parts.add(moved.text()));
			lines.add(row(row) + ": " + String.join(", ", parts));
		}
		if (checks.changed() == null && checks.rows().isEmpty()) lines.add("No session or shaft decides the table");
		return lines;
	}
}
