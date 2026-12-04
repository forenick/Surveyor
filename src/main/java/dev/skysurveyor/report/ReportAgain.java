package dev.skysurveyor.report;

import java.lang.reflect.Type;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;

// the reader's side: a reports data parts worked out w/ our code, against what the player saw
public final class ReportAgain {
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	private static final Type PRICES = new TypeToken<Map<String, ItemPrice>>() {
	}.getType();
	private static final Type NAMES = new TypeToken<Map<String, String>>() {
	}.getType();

	private ReportAgain() {
	}

	// diff empty = same as shown. unpriced = per shaft, items w/o a price. missing = parts it needed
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
		List<JournalEntry> entries = lines(report.parts().get("session"), JournalEntry.class);
		List<MiningEntry> mining = lines(report.parts().getOrDefault("mining", ""), MiningEntry.class);
		List<BreakEntry> breaks = lines(report.parts().getOrDefault("breaks", ""), BreakEntry.class);
		JsonObject prices = JsonParser.parseString(report.parts().get("prices")).getAsJsonObject();
		Map<String, ItemPrice> today = GSON.fromJson(prices.get("prices"), PRICES);
		Map<String, String> names = GSON.fromJson(prices.get("names"), NAMES);
		boolean empty = prices.has("empty") && prices.get("empty").getAsBoolean();
		Valuation valuation = new Valuation(empty ? null : today::get, settings.money(), ItemIds.bundled(names));
		List<SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks);
		JsonObject shown = JsonParser.parseString(report.parts().get("view")).getAsJsonObject();
		long id = shown.getAsJsonObject("session").get("id").getAsLong();
		SessionSummary session = sessions.stream().filter(s -> s.id() == id).findFirst().orElse(null);
		if (session == null) return new Result(settings, null, null, List.of("no session in the data"), List.of(), missing);
		SessionView.Shown again = SessionView.of(session, valuation::value, valuation::value, ZoneId.systemDefault());
		List<String> unpriced = new ArrayList<>();
		for (JournalEntry entry : session.entries()) {
			ShaftValue value = valuation.value(entry);
			if (value == null) continue;
			for (ShaftValue.Line line : value.unpriced()) unpriced.add(entry.shaftId() + " " + line.item() + " x" + Math.round(line.count()));
		}
		return new Result(settings, session, again, SessionView.diff(shown, again.view()), unpriced, missing);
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
