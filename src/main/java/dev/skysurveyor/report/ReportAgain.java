package dev.skysurveyor.report;

import java.lang.reflect.Type;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import dev.skysurveyor.calc.CheckText;
import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.calc.TableChecks;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.money.ConsumableUse;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.RngMeter;
import dev.skysurveyor.money.Sale;
import dev.skysurveyor.money.Sales;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Spend;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.Settings;

public final class ReportAgain {
	private static final Gson GSON = ReportParts.GSON;
	private static final Type PRICES = new TypeToken<Map<String, ItemPrice>>() {
	}.getType();
	private static final Type NAMES = new TypeToken<Map<String, String>>() {
	}.getType();

	private ReportAgain() {
	}

	public record Result(Settings settings, SessionSummary session, SessionView.Shown again, List<String> diff, List<String> unpriced,
			List<String> missing) {
	}

	public static Result of(ReportText.Parsed report) {
		List<String> missing = new ArrayList<>();
		for (String part : List.of("config", "view", "session", "prices")) {
			if (!report.parts().containsKey(part)) missing.add(part);
		}
		if (!missing.isEmpty()) return new Result(null, null, null, List.of(), List.of(), missing);
		Settings settings = LiveSettings.fromJson(JsonParser.parseString(report.parts().get("config")).getAsJsonObject());
		JsonObject shown = JsonParser.parseString(report.parts().get("view")).getAsJsonObject();
		List<JournalEntry> entries = lines(report.parts().get("session"), JournalEntry.class);
		List<MiningEntry> mining = lines(report.parts().getOrDefault("mining", ""), MiningEntry.class);
		List<BreakEntry> breaks = lines(report.parts().getOrDefault("breaks", ""), BreakEntry.class);
		Saved saved = new Saved(JsonParser.parseString(report.parts().get("prices")).getAsJsonObject(), settings);
		Valuation valuation = saved.valuation();
		List<ConsumableUse> consumables = lines(report.parts().getOrDefault("consumables", ""), ConsumableUse.class);
		List<Sale> sales = lines(report.parts().getOrDefault("sales", ""), Sale.class);
		Spend spend = Spend.of(consumables, settings.money(), valuation.today()).withSales(Sales.of(sales, settings.money()));
		long id = shown.getAsJsonObject("session").get("id").getAsLong();
		JsonElement ended = shown.getAsJsonObject("session").get(SessionView.ENDED_AT);
		SessionBook ends = ended == null || ended.isJsonNull() ? SessionBook.NONE : SessionBook.NONE.withEnded(id, ended.getAsLong());
		List<SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks, settings.journal().tracking().breakMillis(), ends);
		SessionSummary session = sessions.stream().filter(s -> s.id() == id).findFirst().orElse(null);
		if (session == null) return new Result(settings, null, null, List.of("no session in the data"), List.of(), missing);
		Excluded excluded = report.parts().containsKey("excluded") ? Excluded.fromJson(report.parts().get("excluded")) : Excluded.NONE;
		SessionView.Shown again = SessionView.of(session, valuation, excluded, spend, ZoneId.systemDefault());
		List<String> unpriced = new ArrayList<>();
		for (JournalEntry entry : session.entries()) {
			ShaftValue value = valuation.value(entry);
			if (value == null) continue;
			for (ShaftValue.Line line : value.unpriced()) unpriced.add(entry.shaftId() + " " + line.item() + " x" + Math.round(line.count()));
		}
		return new Result(settings, session, again, SessionView.diff(shown, asShown(again.view(), shown)), unpriced, missing);
	}

	// a session without a rate has neither key, so that says nothing about how old the report is
	private static boolean fromBeforeAverages(JsonObject session) {
		return session.has("coinsPerHour") && !session.has(SessionView.AVERAGE_PER_HOUR);
	}

	// a report with rareAvg but no averagePerHour had rare drops at their average in coinsPerHour
	private static JsonObject asShown(JsonObject again, JsonObject shown) {
		JsonObject was = shown.getAsJsonObject("session");
		if (was.has(SessionView.AVERAGE_PER_HOUR)) return again;
		JsonObject view = again.deepCopy();
		JsonObject session = view.getAsJsonObject("session");
		JsonElement average = session.remove(SessionView.AVERAGE_PER_HOUR);
		if (was.has("rareAvg")) session.add("coinsPerHour", average);
		else for (String key : List.of("rareAvg", "rareDropped", "rngMeter")) session.remove(key);
		return view;
	}

	public record Files(String journal, String mining, String breaks) {
		public static final Files NONE = new Files(null, null, null);
	}

	public record Calc(List<String> diff, List<String> missing, JsonObject shown, JsonObject again, GuideRun.Setup setup, String from, List<String> checks) {
		Calc(List<String> diff, List<String> missing, JsonObject shown, JsonObject again, GuideRun.Setup setup, String from) {
			this(diff, missing, shown, again, setup, from, List.of());
		}
	}

	public static Calc calc(ReportText.Parsed report, Files files) {
		String part = report.parts().get("calc");
		if (part == null) return new Calc(List.of(), List.of("no calc part (made before 0.28.0-alpha.68, calculator not worked out, or dropped for size)"),
				null, null, null, null);
		if (!report.parts().containsKey("config")) return new Calc(List.of(), List.of("no config part"), null, null, null, null);
		JsonObject calc = JsonParser.parseString(part).getAsJsonObject();
		JsonObject shown = calc.has("shown") ? calc.getAsJsonObject("shown") : null;
		GuideRun.Setup setup = GSON.fromJson(calc.get("setup"), GuideRun.Setup.class);
		int shafts = calc.get("shafts").getAsInt();
		int miningCount = calc.get("mining").getAsInt();
		int breakCount = calc.get("breaks").getAsInt();
		List<JournalEntry> entries;
		List<MiningEntry> mining;
		List<BreakEntry> breaks;
		String from;
		if (files.journal() != null) {
			// the zip is written later than the report, its files can have grown
			entries = first(lines(files.journal(), JournalEntry.class), shafts);
			mining = first(lines(files.mining() == null ? "" : files.mining(), MiningEntry.class), miningCount);
			breaks = first(lines(files.breaks() == null ? "" : files.breaks(), BreakEntry.class), breakCount);
			from = "the zip's files";
		} else {
			entries = joined(report, "others", "session", JournalEntry.class, Comparator.comparingLong(JournalEntry::enteredAt));
			mining = joined(report, "others-mining", "mining", MiningEntry.class, Comparator.comparingLong(MiningEntry::at));
			breaks = joined(report, "others-breaks", "breaks", BreakEntry.class, Comparator.comparingLong(BreakEntry::from));
			from = "the text";
		}
		List<String> missing = new ArrayList<>();
		// only shafts: mining and breaks of sessions without a shaft never reach the calculator
		if (entries.size() < shafts) missing.add(from + " has " + entries.size() + " of " + shafts + " shafts, the zip has them all");
		if (!missing.isEmpty()) return new Calc(List.of(), missing, shown, null, setup, from);
		Settings settings = LiveSettings.fromJson(JsonParser.parseString(report.parts().get("config")).getAsJsonObject());
		Saved saved = new Saved(calc, settings);
		Valuation valuation = saved.valuation();
		String theirs = calc.has("failed") ? "failed when the report was made: " + calc.get("failed").getAsString() : null;
		GuideRun.Result run;
		try {
			run = GuideRun.run(entries, mining, breaks, setup, valuation::value, valuation::value, saved.rules());
		} catch (RuntimeException e) {
			return new Calc(Stream.of(theirs, "fails w/ our code: " + e).filter(Objects::nonNull).toList(), List.of(), shown, null, setup, from);
		}
		JsonObject again = CalcView.data(run.numbers(), run.guide());
		List<String> diff = new ArrayList<>();
		if (theirs != null) diff.add(theirs);
		if (settings.money().rareDrops() == MoneySettings.RareDrops.AS_DROPPED && report.parts().containsKey("view")
				&& fromBeforeAverages(JsonParser.parseString(report.parts().get("view")).getAsJsonObject().getAsJsonObject("session"))) {
			diff.add("rare drops counted as dropped back then, so corpse loot learned from them differs");
		}
		if (shown == null) diff.add("not shown: the calculator wasn't worked out yet when the report was made");
		else diff.addAll(SessionView.diff(shown, again, 1e-9));
		CheckText text = new CheckText(DayText.Sessions.of(entries, ZoneId.systemDefault(), setup.millis()));
		List<String> checks = text.lines(TableChecks.of(entries, mining, breaks, setup, valuation::value, valuation::value, saved.rules()), setup.leftOut(), entries);
		return new Calc(diff, List.of(), shown, again, setup, from, checks);
	}

	private record Saved(ShaftValue.Prices today, ItemIds ids, boolean empty, Settings settings) {
		Saved(JsonObject part, Settings settings) {
			this(prices(part), ItemIds.bundled(GSON.fromJson(part.get("names"), NAMES)),
					part.has("empty") && part.get("empty").getAsBoolean(), settings);
		}

		private static ShaftValue.Prices prices(JsonObject part) {
			Map<String, ItemPrice> saved = GSON.fromJson(part.get("prices"), PRICES);
			RngMeter meter = part.has(ReportParts.METER) ? GSON.fromJson(part.get(ReportParts.METER), RngMeter.class) : RngMeter.NONE;
			return ShaftValue.Prices.of(saved::get, meter);
		}

		Valuation valuation() {
			return new Valuation(empty ? null : today, settings.money(), ids);
		}

		PriceRules rules() {
			return empty ? null : new PriceRules(today, settings.money(), ids, TextPatterns.defaults());
		}
	}

	private static <T> List<T> joined(ReportText.Parsed report, String others, String own, Class<T> type, Comparator<T> byTime) {
		List<T> out = new ArrayList<>(lines(report.parts().getOrDefault(others, ""), type));
		out.addAll(lines(report.parts().getOrDefault(own, ""), type));
		out.sort(byTime);
		return out;
	}

	private static <T> List<T> first(List<T> list, int count) {
		return list.size() <= count ? list : list.subList(0, count);
	}

	static <T> List<T> lines(String text, Class<T> type) {
		List<T> out = new ArrayList<>();
		for (String line : text.split("\n")) {
			if (line.isBlank()) continue;
			out.add(GSON.fromJson(line, type));
		}
		return out;
	}
}
