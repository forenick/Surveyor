package dev.skysurveyor.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.detection.RecordingReplay;
import dev.skysurveyor.detection.RecordingReplay.EntryRow;
import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.RecordingReplay.LiveCheck;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.ConsumableUse;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.Sale;
import dev.skysurveyor.money.Sales;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Spend;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.recorder.RecordingFiles;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.util.Format;

// one page about a game log: what looks wrong first, then marks, errors and text no pattern knows
public final class LogPage {
	private static final int EARLIER_LOGS = 30;
	private static final int MOST_LINES = 25;

	private final Path file;
	private final List<JsonObject> records;
	private final List<String> odd = new ArrayList<>();
	private final List<String> about = new ArrayList<>();

	private LogPage(Path file) throws IOException {
		this.file = file;
		this.records = RecordingReplay.read(file);
	}

	public static void main(String[] args) throws IOException {
		if (args.length != 1 || !Files.isRegularFile(Path.of(args[0]))) {
			System.err.println("usage: logPage <game log>");
			System.exit(2);
		}
		new LogPage(Path.of(args[0]).toAbsolutePath()).print();
	}

	private void print() throws IOException {
		if (records.isEmpty()) {
			System.out.println(file.getFileName() + " is empty");
			return;
		}
		long length = RecordingReplay.time(records.getLast());
		System.out.println(file.getFileName() + ", " + Format.duration(length) + ", Surveyor " + RecordingReplay.version(records)
				+ (RecordingReplay.type(records.getLast()).equals("stop") ? "" : ", no end: still being written or cut off"));
		Path data = file.getParent().getParent();
		if (data != null && Files.exists(data.resolve("journal.jsonl")) && records.getFirst().has("time")) {
			long start = LocalDateTime.parse(records.getFirst().get("time").getAsString()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
			sessions(data, start, start + length);
		} else {
			about.add("No journal beside this log, so no check on coins and efficiency");
		}
		about.forEach(System.out::println);
		String held = null;
		for (JsonObject record : records) {
			if (RecordingReplay.type(record).equals("held_item")) held = record.toString();
			if (!RecordingReplay.type(record).equals("leap_landing")) continue;
			String wrong = LogSense.leap(record, held);
			if (wrong != null) odd.add(Replay.time(RecordingReplay.time(record)) + "  " + wrong);
		}
		live();
		section("Looks wrong", odd);
		section("Errors", lines("error"));
		marks();
		section("New text no pattern knows", unmatched());
	}

	private void live() {
		LiveCheck check = RecordingReplay.liveCheck(records);
		if (!check.hasLive()) return;
		int diff = check.firstDifference();
		List<EntryRow> entries = RecordingReplay.entryCheck(records, Feed.of(records).all(records).entries());
		long wrong = entries.stream().filter(row -> !row.ok()).count();
		if (diff >= 0) odd.add("The replay differs from live at event " + (diff + 1) + " of " + check.live().size() + ", see sv-verify replay");
		if (wrong > 0) odd.add(wrong + " of " + entries.size() + " shafts differ from live, see sv-verify replay");
		if (diff < 0 && wrong == 0) System.out.println("Live and replay agree: " + check.live().size() + " events, " + entries.size() + " shafts");
	}

	private void sessions(Path data, long from, long to) throws IOException {
		Settings settings = LiveSettings.fromJson(ProgressionDump.json(data.resolve("config.json")));
		PriceBook book = PriceBook.fromJson(ProgressionDump.json(data.resolve("prices.json")));
		JsonObject items = Files.exists(data.resolve("items.json")) ? ProgressionDump.json(data.resolve("items.json")) : new JsonObject();
		Valuation valuation = new Valuation(book::get, settings.money(), ItemIds.bundled(ProgressionDump.map(items, "names")));
		Spend spend = Spend.of(ProgressionDump.lines(data.resolve(ConsumableUse.FILE), ConsumableUse.class), settings.money(), valuation.today())
				.withSales(Sales.of(ProgressionDump.lines(data.resolve(Sale.FILE), Sale.class), settings.money()));
		SessionMoney money = new SessionMoney(valuation, Excluded.fromJson(text(data.resolve(Excluded.FILE))), spend);
		List<SessionSummary> all = JournalStats.sessions(ProgressionDump.lines(data.resolve("journal.jsonl"), JournalEntry.class),
				ProgressionDump.lines(data.resolve("mining.jsonl"), MiningEntry.class), ProgressionDump.lines(data.resolve("breaks.jsonl"), BreakEntry.class),
				settings.journal().tracking().breakMillis(), SessionBook.fromJson(text(data.resolve(SessionBook.FILE))));
		for (SessionSummary session : all) {
			if (session.start() > to || session.end() < from) continue;
			Worth worth = money.of(session);
			about.add("Session of " + session.shafts() + " shafts, " + session.minedShafts() + " mined: " + coins(worth.coins()) + " in "
					+ Format.duration(worth.moneyMillis()) + ", " + coins(worth.perHour()) + " / h");
			odd.addAll(LogSense.coins(worth.coins(), worth.perHour(), money.breakdown(session).total(), session.lengthMillis() - session.breakMillis()
					- worth.excludedMillis()));
			for (JournalEntry entry : session.entries()) {
				String wrong = entry.endedAt() < from || entry.enteredAt() > to ? null : LogSense.efficiency(entry);
				if (wrong != null) odd.add(Replay.time(Math.max(0, entry.enteredAt() - from)) + "  " + wrong);
			}
		}
	}

	private static String coins(Double coins) {
		return coins == null ? "no prices" : Coins.format(coins);
	}

	private static String text(Path path) throws IOException {
		return Files.exists(path) ? Files.readString(path) : "{}";
	}

	private List<String> lines(String type) {
		return records.stream().filter(r -> RecordingReplay.type(r).equals(type))
				.map(r -> Replay.time(RecordingReplay.time(r)) + "  " + Marks.describe(r)).toList();
	}

	private void marks() {
		List<JsonObject> own = records.stream().filter(r -> !isUnmatched(r)).toList();
		if (own.stream().anyMatch(r -> RecordingReplay.type(r).equals("mark"))) {
			System.out.println();
			System.out.print("== ");
			Marks.print(file, own);
		} else {
			System.out.println();
			System.out.println("== Marks: none");
		}
	}

	private static boolean isUnmatched(JsonObject record) {
		return RecordingReplay.type(record).equals("mark") && record.has("auto") && record.get("auto").getAsString().equals("unmatched");
	}

	private List<String> unmatched() throws IOException {
		Map<String, Integer> counts = new LinkedHashMap<>();
		Map<String, String> first = new LinkedHashMap<>();
		for (JsonObject record : records) {
			if (!isUnmatched(record)) continue;
			String note = record.get("note").getAsString();
			counts.merge(shape(note), 1, Integer::sum);
			first.putIfAbsent(shape(note), Replay.time(RecordingReplay.time(record)) + "  " + note.strip());
		}
		Set<String> known = counts.isEmpty() ? Set.of() : earlier();
		List<String> out = new ArrayList<>();
		counts.forEach((shape, count) -> {
			if (!known.contains(shape)) out.add(first.get(shape) + (count > 1 ? " (" + count + " times)" : ""));
		});
		return out;
	}

	static String shape(String text) {
		return text.replaceAll("\\d[\\d,.]*", "#").strip();
	}

	private Set<String> earlier() throws IOException {
		List<Path> before;
		try (Stream<Path> files = Files.list(file.getParent())) {
			before = files.filter(RecordingFiles::isRecording).filter(f -> f.getFileName().compareTo(file.getFileName()) < 0).sorted().toList();
		}
		Set<String> known = new HashSet<>();
		for (Path log : before.subList(Math.max(0, before.size() - EARLIER_LOGS), before.size())) {
			for (String line : RecordingFiles.lines(log)) {
				if (!line.contains("\"unmatched\"")) continue;
				JsonObject record = JsonParser.parseString(line).getAsJsonObject();
				if (isUnmatched(record)) known.add(shape(record.get("note").getAsString()));
			}
		}
		return known;
	}

	private static void section(String title, List<String> lines) {
		System.out.println();
		System.out.println("== " + title + ": " + (lines.isEmpty() ? "none" : lines.size()));
		lines.stream().limit(MOST_LINES).forEach(line -> System.out.println("  " + line));
		if (lines.size() > MOST_LINES) System.out.println("  and " + (lines.size() - MOST_LINES) + " more");
	}
}
