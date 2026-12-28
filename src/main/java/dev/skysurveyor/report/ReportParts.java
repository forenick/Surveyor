package dev.skysurveyor.report;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import dev.skysurveyor.calc.CheckText;
import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.calc.TableChecks;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ConsumableUse;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.RngMeter;
import dev.skysurveyor.money.Sale;
import dev.skysurveyor.money.Spend;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.money.Valuer;
import dev.skysurveyor.report.ReportText.Part;
import dev.skysurveyor.report.ReportText.Report;

public final class ReportParts {
	static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	static final String METER = "meter";
	private static final int MAX_SESSIONS = 200;

	private ReportParts() {
	}

	public record Prices(BiFunction<Map<String, ItemPrice>, Map<String, String>, Valuation> recording, long bazaarAt, long binsAt,
			boolean empty) {
	}

	public static List<Part> session(SessionSummary session, SessionView.Shown shown, Prices prices, Scrub scrub) {
		return session(session, shown, prices, Excluded.NONE, scrub);
	}

	public static List<Part> session(SessionSummary session, SessionView.Shown shown, Prices prices, Excluded excluded, Scrub scrub) {
		return session(session, shown, prices, excluded, List.of(), scrub);
	}

	public static List<Part> session(SessionSummary session, SessionView.Shown shown, Prices prices, Excluded excluded,
			List<ConsumableUse> consumables, Scrub scrub) {
		return session(session, shown, prices, excluded, consumables, List.of(), scrub);
	}

	public static List<Part> session(SessionSummary session, SessionView.Shown shown, Prices prices, Excluded excluded,
			List<ConsumableUse> consumables, List<Sale> sales, Scrub scrub) {
		List<Part> parts = new ArrayList<>();
		if (!excluded.isEmpty()) parts.add(new Part("excluded", excluded.toJson()));
		parts.add(new Part("view", scrub.json(GSON.toJson(shown.view()))));
		parts.add(new Part("session", lines(scrub, session.entries())));
		if (!session.mining().isEmpty()) parts.add(new Part("mining", lines(scrub, session.mining())));
		if (!session.breaks().isEmpty()) parts.add(new Part("breaks", lines(scrub, session.breaks())));
		if (!consumables.isEmpty()) parts.add(new Part("consumables", lines(scrub, consumables)));
		if (!sales.isEmpty()) parts.add(new Part("sales", lines(scrub, sales)));
		parts.add(new Part("prices", scrub.json(prices(session, consumables, prices))));
		return parts;
	}

	static String lines(Scrub scrub, List<?> entries) {
		StringBuilder out = new StringBuilder();
		for (Object entry : entries) out.append(scrub.json(GSON.toJson(entry))).append('\n');
		return out.toString();
	}

	static String prices(SessionSummary session, List<ConsumableUse> consumables, Prices source) {
		Map<String, ItemPrice> prices = new LinkedHashMap<>();
		Map<String, String> names = new HashMap<>();
		Valuation valuation = source.recording().apply(prices, names);
		for (JournalEntry entry : session.entries()) valuation.value(entry);
		for (MiningEntry entry : session.mining()) valuation.value(entry);
		Spend.of(consumables, valuation.settings(), valuation.today());
		JsonObject json = new JsonObject();
		json.addProperty("bazaarAt", source.bazaarAt());
		json.addProperty("binsAt", source.binsAt());
		json.addProperty("empty", source.empty());
		meter(json, valuation);
		json.add("prices", GSON.toJsonTree(prices));
		json.add("names", GSON.toJsonTree(names));
		return GSON.toJson(json);
	}

	private static void meter(JsonObject json, Valuation valuation) {
		if (valuation.today() == null || valuation.today().meter().equals(RngMeter.NONE)) return;
		json.add(METER, GSON.toJsonTree(valuation.today().meter()));
	}

	public static SessionView.Shown shown(SessionSummary session, Valuer valuer) {
		return shown(session, valuer, Excluded.NONE);
	}

	public static SessionView.Shown shown(SessionSummary session, Valuer valuer, Excluded excluded) {
		return SessionView.of(session, valuer, excluded, java.time.ZoneId.systemDefault());
	}

	public static Report withOthers(Report report, List<SessionSummary> others, Scrub scrub) {
		if (others.isEmpty() || ReportText.bytes(ReportText.text(report)) >= ReportText.MAX_BYTES) return report;
		List<SessionSummary> newest = others.subList(0, Math.min(others.size(), MAX_SESSIONS));
		List<String[]> scrubbed = newest.stream()
				.map(session -> new String[] {lines(scrub, session.entries()), lines(scrub, session.mining()), lines(scrub, session.breaks())}).toList();
		int low = 0;
		int high = newest.size();
		Report best = report;
		while (low < high) {
			int count = (low + high + 1) / 2;
			Report tried = withSessions(report, scrubbed.subList(0, count));
			if (ReportText.bytes(ReportText.text(tried)) <= ReportText.MAX_BYTES) {
				low = count;
				best = tried;
			} else {
				high = count - 1;
			}
		}
		return best;
	}

	private static Report withSessions(Report report, List<String[]> newestFirst) {
		Report out = report;
		String[] names = {"others", "others-mining", "others-breaks"};
		for (int i = 0; i < names.length; i++) {
			StringBuilder joined = new StringBuilder();
			for (String[] session : newestFirst.reversed()) joined.append(session[i]);
			if (i == 0 || !joined.isEmpty()) out = plus(out, new Part(names[i], joined.toString()));
		}
		return out;
	}

	public record CalcSource(BiFunction<Map<String, ItemPrice>, Map<String, String>, Valuation> valuation,
			BiFunction<Map<String, ItemPrice>, Map<String, String>, PriceRules> rules, boolean empty) {
	}

	public static Part calc(GuideRun.Setup setup, JsonObject shown, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks,
			CalcSource source, Scrub scrub) {
		if (setup == null) return null;
		Map<String, ItemPrice> prices = new TreeMap<>();
		Map<String, String> names = new TreeMap<>();
		Valuation valuation = source.valuation().apply(prices, names);
		String failed = null;
		try {
			// the result is not used, this run only notes the prices and names it asks for
			GuideRun.run(entries, mining, breaks, setup, valuation::value, valuation::value, source.rules().apply(prices, names));
		} catch (RuntimeException e) {
			failed = e.toString();
		}
		JsonObject json = new JsonObject();
		json.add("setup", GSON.toJsonTree(setup));
		json.addProperty("shafts", entries.size());
		json.addProperty("mining", mining.size());
		json.addProperty("breaks", breaks.size());
		json.addProperty("empty", source.empty());
		meter(json, valuation);
		json.add("prices", GSON.toJsonTree(prices));
		json.add("names", GSON.toJsonTree(names));
		if (shown != null) json.add("shown", shown);
		if (failed != null) json.addProperty("failed", failed);
		return new Part("calc", scrub.json(GSON.toJson(json)));
	}

	static List<String> checks(GuideRun.Setup setup, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, CalcSource source) {
		if (setup == null) return List.of();
		Valuation valuation = source.valuation().apply(new TreeMap<>(), new TreeMap<>());
		CheckText text = new CheckText(DayText.Sessions.of(entries, ZoneId.systemDefault(), setup.millis()));
		try {
			PriceRules rules = source.rules().apply(new TreeMap<>(), new TreeMap<>());
			return text.lines(TableChecks.of(entries, mining, breaks, setup, valuation::value, valuation::value, rules), setup.leftOut(), entries);
		} catch (RuntimeException e) {
			return text.lines(null, setup.leftOut(), entries);
		}
	}

	private static Report plus(Report report, Part part) {
		List<Part> parts = new ArrayList<>(report.parts());
		parts.add(part);
		return new Report(report.id(), report.head(), report.sections(), parts, report.dropped());
	}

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
