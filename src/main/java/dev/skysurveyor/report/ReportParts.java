package dev.skysurveyor.report;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.report.ReportText.Part;
import dev.skysurveyor.report.ReportText.Report;

// the data parts, no minecraft in here so the round trip test runs what the mod runs
public final class ReportParts {
	// same as journal.jsonl
	static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	// display choice, older shafts only while room is left
	private static final int MAX_OLDER = 300;

	private ReportParts() {
	}

	// the prices + names the coins asked for. bazaarAt etc only for the reader to print
	public record Prices(Function<Map<String, ItemPrice>, Function<Map<String, String>, Valuation>> recording, long bazaarAt, long binsAt,
			boolean empty) {
	}

	// view + journal lines of 1 session + its prices
	public static List<Part> session(SessionSummary session, SessionView.Shown shown, Prices prices, Scrub scrub) {
		List<Part> parts = new ArrayList<>();
		parts.add(new Part("view", scrub.json(GSON.toJson(shown.view()))));
		parts.add(new Part("session", lines(scrub, session.entries())));
		if (!session.mining().isEmpty()) parts.add(new Part("mining", lines(scrub, session.mining())));
		if (!session.breaks().isEmpty()) parts.add(new Part("breaks", lines(scrub, session.breaks())));
		parts.add(new Part("prices", scrub.json(prices(session, prices))));
		return parts;
	}

	static String lines(Scrub scrub, List<?> entries) {
		StringBuilder out = new StringBuilder();
		for (Object entry : entries) out.append(scrub.json(GSON.toJson(entry))).append('\n');
		return out.toString();
	}

	// todays prices + fetched names the sessions coins ask for, so the reader prices it the same
	static String prices(SessionSummary session, Prices source) {
		Map<String, ItemPrice> prices = new LinkedHashMap<>();
		Map<String, String> names = new HashMap<>();
		Valuation valuation = source.recording().apply(prices).apply(names);
		for (JournalEntry entry : session.entries()) valuation.value(entry);
		for (MiningEntry entry : session.mining()) valuation.value(entry);
		JsonObject json = new JsonObject();
		json.addProperty("bazaarAt", source.bazaarAt());
		json.addProperty("binsAt", source.binsAt());
		// empty = no prices yet, only saved ones count
		json.addProperty("empty", source.empty());
		json.add("prices", GSON.toJsonTree(prices));
		json.add("names", GSON.toJsonTree(names));
		return GSON.toJson(json);
	}

	// view for a valuation, mods MONEY::value or the reader's own
	public static SessionView.Shown shown(SessionSummary session, Function<JournalEntry, ShaftValue> values,
			Function<MiningEntry, Double> outside) {
		return SessionView.of(session, values, outside, java.time.ZoneId.systemDefault());
	}

	// newest shafts before the session, as many as fit
	public static Report withOlder(Report report, List<JournalEntry> older, Scrub scrub) {
		if (older.isEmpty() || ReportText.bytes(ReportText.text(report)) >= ReportText.MAX_BYTES) return report;
		List<JournalEntry> newest = older.subList(Math.max(0, older.size() - MAX_OLDER), older.size());
		int low = 0;
		int high = newest.size();
		Report best = report;
		while (low < high) {
			int count = (low + high + 1) / 2;
			Report tried = plus(report, new Part("older", lines(scrub, newest.subList(newest.size() - count, newest.size()))));
			if (ReportText.bytes(ReportText.text(tried)) <= ReportText.MAX_BYTES) {
				low = count;
				best = tried;
			} else {
				high = count - 1;
			}
		}
		return best;
	}

	private static Report plus(Report report, Part part) {
		List<Part> parts = new ArrayList<>(report.parts());
		parts.add(part);
		return new Report(report.id(), report.head(), report.sections(), parts, report.dropped());
	}

	// running one, else the newest. JournalStats.sessions = newest 1st
	public static SessionSummary pick(List<SessionSummary> sessions, Long activeId) {
		if (sessions.isEmpty()) return null;
		if (activeId != null) {
			for (SessionSummary session : sessions) {
				if (session.id() == activeId) return session;
			}
		}
		return sessions.getFirst();
	}
}
