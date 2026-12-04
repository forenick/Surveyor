package dev.skysurveyor.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.recorder.NameMask;
import dev.skysurveyor.report.ReportText.Part;
import dev.skysurveyor.report.ReportText.Report;
import dev.skysurveyor.report.ReportText.Section;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportTest {
	// nicks real files, written by 0.28.0-alpha.4
	private static final Path SAVES = Path.of("src/test/resources/old-saves/0.28.0-alpha.4");
	// made up, today's prices for whatever a shaft didnt save
	private static final Map<String, ItemPrice> TODAY = Map.of("FINE_JADE_GEM", new ItemPrice(26_000.0, 28_000.0, null, 2_400.0),
			"FLAWLESS_JADE_GEM", new ItemPrice(2_100_000.0, 2_400_000.0, null),
			"GLOSSY_GEMSTONE", new ItemPrice(50_000.0, 55_000.0, null),
			"SUSPICIOUS_SCRAP", new ItemPrice(140_000.0, 146_000.0, null),
			"TUNGSTEN_KEY", new ItemPrice(2_600_000.0, 2_800_000.0, null),
			"UMBER_KEY", new ItemPrice(2_900_000.0, 3_000_000.0, null));
	private static final Map<String, String> FETCHED = Map.of("Glossy Gemstone", "GLOSSY_GEMSTONE");

	@Test
	void textRoundTrip() throws IOException {
		Report report = new Report("7F3K", List.of("Made: today", "Session: none"), List.of(new Section("Errors", List.of("none", "a: b"))),
				List.of(new Part("config", "{\"money\":{}}"), new Part("session", "{\"a\":1}\n{\"a\":2}\n")), List.of());
		String text = "hey here it is\n" + ReportText.text(report) + "\nthx";
		ReportText.Parsed parsed = ReportText.parse(text);
		assertNotNull(parsed);
		assertEquals("7F3K", parsed.id());
		assertEquals(ReportText.SCHEMA, parsed.schema());
		assertEquals("today", parsed.head("Made"));
		assertEquals(List.of("none", "a: b"), parsed.section("Errors").lines());
		assertEquals("{\"a\":1}\n{\"a\":2}\n", parsed.parts().get("session"));
		assertTrue(parsed.whole());
		assertTrue(text.startsWith("hey here it is\n```\nSurveyor report 7F3K"));
	}

	@Test
	void cutOffPasteKeepsTheWholeParts() {
		Report report = new Report("AB12", List.of(), List.of(), List.of(new Part("config", "{}"), new Part("session", "x".repeat(500))), List.of());
		String text = ReportText.text(report);
		String cut = text.substring(0, text.indexOf("data session ") + 30);
		ReportText.Parsed parsed = ReportText.parse(cut);
		assertEquals("{}", parsed.parts().get("config"));
		assertEquals(List.of("session"), parsed.broken());
		assertFalse(parsed.whole());
	}

	@Test
	void fitDropsTheLastPartsFirst() {
		List<Part> parts = List.of(new Part("config", "{}"), new Part("session", random(20_000)), new Part("older", random(60_000)));
		Report fitted = ReportText.fit(new Report("AB12", List.of(), List.of(), parts, List.of()), ReportText.MAX_BYTES);
		assertTrue(ReportText.bytes(ReportText.text(fitted)) <= ReportText.MAX_BYTES);
		assertEquals(List.of("config", "session"), fitted.parts().stream().map(Part::name).toList());
		assertEquals(List.of("older"), ReportText.parse(ReportText.text(fitted)).dropped());
	}

	@Test
	void fitCutsLongSectionsLast() {
		List<String> lines = new ArrayList<>();
		for (int i = 0; i < 4000; i++) lines.add("19:06  JADE_1  mined 12:23  eff 61%  3.4M line " + i);
		Report fitted = ReportText.fit(new Report("AB12", List.of(), List.of(new Section("Shafts, as shown", lines)), List.of(), List.of()),
				ReportText.MAX_BYTES);
		assertTrue(ReportText.bytes(ReportText.text(fitted)) <= ReportText.MAX_BYTES);
		assertTrue(fitted.sections().getFirst().lines().getLast().endsWith("more lines left out, too big)"));
	}

	// what the mod writes, read back by ./gradlew report: same numbers on every session of a real journal
	@Test
	void againMatchesWhatWasShown() throws IOException {
		Settings settings = LiveSettings.fromJson(JsonParser.parseString(Files.readString(SAVES.resolve("config.json"))).getAsJsonObject());
		List<SessionSummary> sessions = JournalStats.sessions(read("journal.jsonl", JournalEntry.class), read("mining.jsonl", MiningEntry.class),
				read("breaks.jsonl", BreakEntry.class));
		Valuation live = new Valuation(TODAY::get, settings.money(), ItemIds.bundled(FETCHED));
		Scrub scrub = new Scrub(NameMask.defaults());
		int priced = 0;
		for (SessionSummary session : sessions) {
			SessionView.Shown shown = ReportParts.shown(session, live::value, live::value);
			List<Part> parts = new ArrayList<>();
			parts.add(new Part("config", ReportParts.GSON.toJson(LiveSettings.toJson(settings))));
			parts.addAll(ReportParts.session(session, shown, new ReportParts.Prices(recording(settings), 1, 1, false), scrub));
			ReportText.Parsed parsed = ReportText.parse(ReportText.text(new Report("AB12", List.of(), List.of(), parts, List.of())));
			ReportAgain.Result again = ReportAgain.of(parsed);
			assertEquals(List.of(), again.missing());
			assertEquals(List.of(), again.diff(), "session " + session.id());
			if (shown.view().getAsJsonObject("session").has("coins")) priced++;
		}
		assertTrue(priced > 30, "most sessions have coins, " + priced);
	}

	@Test
	void againSaysWhatDiffers() throws IOException {
		Settings settings = Settings.DEFAULTS;
		List<SessionSummary> sessions = JournalStats.sessions(read("journal.jsonl", JournalEntry.class), read("mining.jsonl", MiningEntry.class),
				read("breaks.jsonl", BreakEntry.class));
		SessionSummary session = ReportParts.pick(sessions, null);
		Valuation live = new Valuation(TODAY::get, settings.money(), ItemIds.bundled(FETCHED));
		SessionView.Shown shown = ReportParts.shown(session, live::value, live::value);
		JsonObject view = shown.view().deepCopy();
		view.getAsJsonObject("session").addProperty("coins", 1);
		List<Part> parts = new ArrayList<>();
		parts.add(new Part("config", ReportParts.GSON.toJson(LiveSettings.toJson(settings))));
		parts.addAll(ReportParts.session(session, new SessionView.Shown(shown.session(), shown.shafts(), view),
				new ReportParts.Prices(recording(settings), 1, 1, false), new Scrub(NameMask.defaults())));
		ReportAgain.Result again = ReportAgain.of(ReportText.parse(ReportText.text(new Report("AB12", List.of(), List.of(), parts, List.of()))));
		assertEquals(1, again.diff().size());
		assertTrue(again.diff().getFirst().startsWith("session.coins: shown 1, again "), again.diff().getFirst());
	}

	@Test
	void olderShaftsOnlyWhileTheyFit() throws IOException {
		List<JournalEntry> entries = read("journal.jsonl", JournalEntry.class);
		Report report = new Report("AB12", List.of(), List.of(), List.of(new Part("config", "{}")), List.of());
		Report withOlder = ReportParts.withOlder(report, entries, new Scrub(NameMask.defaults()));
		assertTrue(ReportText.bytes(ReportText.text(withOlder)) <= ReportText.MAX_BYTES);
		String older = ReportText.parse(ReportText.text(withOlder)).parts().get("older");
		int count = (int) older.lines().count();
		assertTrue(count > 20 && count < entries.size(), "newest " + count + " of " + entries.size());
		assertTrue(older.endsWith(ReportParts.GSON.toJson(entries.getLast()) + "\n"), "the newest are kept");
	}

	@Test
	void picksTheRunningSessionElseTheNewest() throws IOException {
		List<SessionSummary> sessions = JournalStats.sessions(read("journal.jsonl", JournalEntry.class));
		long newest = sessions.stream().mapToLong(SessionSummary::start).max().orElseThrow();
		assertEquals(newest, ReportParts.pick(sessions, null).start());
		assertEquals(newest, ReportParts.pick(sessions, 42L).start());
		SessionSummary old = sessions.get(5);
		assertEquals(old, ReportParts.pick(sessions, old.id()));
	}

	// the design's privacy test: a known name, uuid + home folder never get out
	@Test
	void noNamesUuidsOrHomeFolders() throws IOException {
		NameMask mask = NameMask.defaults();
		mask.update("Steve_42", List.of("Alex_99"));
		Scrub scrub = new Scrub(mask);
		String uuid = "069a79f4-44e9-4726-a5be-fca90e38aaf5";
		List<String> lines = List.of("Box Steve_42 stats at 4, 4", "  Party: Alex_99, Steve_42", "    at net.x(/home/steve/mods/a.jar)",
				"uuid " + uuid + " or " + uuid.replace("-", ""), "C:\\Users\\steve\\AppData\\Roaming\\.minecraft", "/Users/steve/Library");
		String hud = "{\"boxes\":[{\"id\":\"mine\",\"title\":\"Steve_42 coins\",\"lines\":[{\"text\":\"hi Alex_99\"}]}],"
				+ "\"path\":\"C:\\\\Users\\\\steve\\\\x\",\"owner\":\"" + uuid + "\"}";
		Report report = new Report("AB12", List.of(scrub.line("Note: Steve_42 here")), List.of(new Section("HUD, as shown",
				lines.stream().map(scrub::line).toList())), List.of(new Part("hud", scrub.json(hud))), List.of());
		String text = ReportText.text(report);
		ReportText.Parsed parsed = ReportText.parse(text);
		for (String all : List.of(text, parsed.parts().get("hud"))) {
			for (String secret : List.of("Steve_42", "Alex_99", "steve", uuid, uuid.replace("-", ""))) {
				assertFalse(all.contains(secret), secret + " got out:\n" + all);
			}
		}
		assertTrue(text.contains("Box You stats"));
		assertTrue(text.contains("Party: Player1, You"));
		assertTrue(parsed.parts().get("hud").contains("\"title\":\"You coins\""), "keys stay, values masked");
		JsonParser.parseString(parsed.parts().get("hud"));
	}

	// LiveMoney.recording w/o the game
	private static java.util.function.Function<Map<String, ItemPrice>, java.util.function.Function<Map<String, String>, Valuation>> recording(
			Settings settings) {
		return prices -> names -> recording(settings, prices, names);
	}

	private static Valuation recording(Settings settings, Map<String, ItemPrice> prices, Map<String, String> names) {
		return new Valuation(id -> {
			ItemPrice price = TODAY.get(id);
			if (price != null) prices.put(id, price);
			return price;
		}, settings.money(), ItemIds.bundled(new java.util.AbstractMap<>() {
			@Override
			public String get(Object name) {
				String id = FETCHED.get(name);
				if (id != null) names.put((String) name, id);
				return id;
			}

			@Override
			public java.util.Set<Map.Entry<String, String>> entrySet() {
				return FETCHED.entrySet();
			}
		}));
	}

	private static <T> List<T> read(String file, Class<T> type) throws IOException {
		return ReportAgain.lines(Files.readString(SAVES.resolve(file), StandardCharsets.UTF_8), type);
	}

	private static String random(int length) {
		StringBuilder out = new StringBuilder();
		java.util.Random random = new java.util.Random(1);
		for (int i = 0; i < length; i++) out.append((char) ('a' + random.nextInt(26)));
		return out.toString();
	}
}
