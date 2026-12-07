package dev.skysurveyor.money;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.report.SessionView;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// real journal, saved prices only (0.28.0-alpha.4)
class ExcludedTest {
	private static final Gson GSON = new Gson();
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final ItemIds IDS = ItemIds.bundled(Map.of());
	private static List<JournalEntry> entries;
	private static List<SessionSummary> sessions;

	@BeforeAll
	static void read() throws IOException {
		Path dir = OldSaves.ROOT.resolve("0.28.0-alpha.4");
		entries = lines(dir.resolve("journal.jsonl"), JournalEntry.class);
		sessions = JournalStats.sessions(entries, lines(dir.resolve("mining.jsonl"), MiningEntry.class),
				lines(dir.resolve("breaks.jsonl"), BreakEntry.class));
	}

	private static <T> List<T> lines(Path file, Class<T> type) throws IOException {
		return Files.readAllLines(file, StandardCharsets.UTF_8).stream().filter(l -> !l.isBlank()).map(l -> GSON.fromJson(l, type)).toList();
	}

	private static ShaftValue value(JournalEntry entry) {
		return ShaftValue.of(entry, ShaftValue.layered(entry.prices(), id -> null), MoneySettings.DEFAULTS, IDS, PATTERNS);
	}

	private static Double outside(MiningEntry entry) {
		List<ShaftValue.Line> lines = MiningValue.lines(entry, ShaftValue.layered(entry.prices(), id -> null), MoneySettings.DEFAULTS, IDS, PATTERNS);
		return lines == null ? null : MiningValue.total(lines);
	}

	private static Double net(JournalEntry entry) {
		return MoneyStats.net(value(entry));
	}

	// longest session w/ 3+ priced shafts
	private static SessionSummary session() {
		return sessions.stream().filter(s -> s.entries().stream().filter(e -> net(e) != null).count() >= 3)
				.max(Comparator.comparingLong(SessionSummary::rateMillis)).orElseThrow();
	}

	private static JournalEntry priced(SessionSummary session) {
		return session.entries().stream().filter(e -> net(e) != null && Math.abs(net(e)) > 1).findFirst().orElseThrow();
	}

	@Test
	void sessionLosesExactlyItsNet() {
		SessionSummary session = session();
		JournalEntry out = priced(session);
		Excluded excluded = Excluded.NONE.toggle(out);
		Double before = MoneyStats.session(session, ExcludedTest::value, ExcludedTest::outside);
		Double after = MoneyStats.session(session, excluded.counted(ExcludedTest::value), ExcludedTest::outside);
		assertEquals(before - net(out), after, 1e-6);

		MoneyStats all = MoneyStats.of(entries, ExcludedTest::value, false);
		MoneyStats less = MoneyStats.of(entries, excluded.counted(ExcludedTest::value), false);
		assertEquals(all.coins() - net(out), less.coins(), 1e-6);
		assertEquals(all.valued() - 1, less.valued());
		// own coins stay
		assertEquals(net(out), MoneyStats.net(value(out)));
	}

	@Test
	void coinRateUsesTheShorterTime() {
		SessionSummary session = session();
		JournalEntry out = priced(session);
		Excluded excluded = Excluded.NONE.toggle(out);
		assertEquals(session.rateMillis() - out.durationMillis(), excluded.moneyMillis(session));
		assertEquals(session.rateMillis(), Excluded.NONE.moneyMillis(session));
		assertEquals(1e6 * 3_600_000 / (session.rateMillis() - out.durationMillis()), excluded.perHour(session, 1e6), 1e-6);

		JsonObject before = SessionView.of(session, ExcludedTest::value, ExcludedTest::outside, ZoneId.of("UTC")).view().getAsJsonObject("session");
		JsonObject after = SessionView.of(session, ExcludedTest::value, ExcludedTest::outside, excluded, ZoneId.of("UTC")).view()
				.getAsJsonObject("session");
		// time, shafts, corpses etc keep the shaft
		for (String key : List.of("shafts", "mined", "lengthMillis", "breakMillis", "rateMillis", "powder", "lapisLooted", "avgSpawnMillis",
				"shaftsPerHour", "outsideCoins")) {
			assertEquals(before.get(key), after.get(key), key);
		}
		assertEquals(before.get("coins").getAsDouble() - net(out), after.get("coins").getAsDouble(), 1e-3);
		assertEquals(after.get("coins").getAsDouble() * 3_600_000 / excluded.moneyMillis(session), after.get("coinsPerHour").getAsDouble(), 1e-3);
		assertEquals(1, after.get("excluded").getAsInt());
		assertFalse(before.has("excluded"));
	}

	// a /sv pause inside an excluded shaft comes off once (review 12-07)
	@Test
	void pauseInsideCountsOnce() {
		SessionSummary plain = session();
		JournalEntry out = priced(plain);
		long pause = out.durationMillis() / 2;
		List<BreakEntry> breaks = new ArrayList<>(plain.breaks());
		breaks.add(new BreakEntry(BreakEntry.VERSION, out.sessionId(), out.enteredAt() + 1, out.enteredAt() + 1 + pause, "manual"));
		SessionSummary session = plain.withBreaks(breaks);
		Excluded excluded = Excluded.NONE.toggle(out);
		assertEquals(plain.rateMillis() - pause, session.rateMillis());
		assertEquals(plain.rateMillis() - out.durationMillis(), excluded.moneyMillis(session));
	}

	@Test
	void neverBelowZero() {
		SessionSummary session = session();
		Excluded all = Excluded.of(Set.copyOf(session.entries().stream().map(JournalEntry::enteredAt).toList()));
		assertTrue(all.moneyMillis(session) >= 0);
		assertEquals(0, all.moneyMillis(1000, session.entries()));
		// all out = no coins, not 0
		assertEquals(null, MoneyStats.coins(session.entries(), all.counted(ExcludedTest::value)));
	}

	@Test
	void coinPbsSkipIt() {
		PersonalBests.Coins plain = PersonalBests.Coins.of(ExcludedTest::net, ExcludedTest::outside);
		PersonalBests.Def coins = new PersonalBests.Def("shaft_coins", null, null, null);
		PersonalBests.Def corpses = new PersonalBests.Def("shaft_corpses", null, null, null);
		PersonalBests.Def rate = new PersonalBests.Def("session_coin_rate", null, null, null);
		PersonalBests.Result best = PersonalBests.best(coins, entries, sessions, plain);
		assertNotNull(best.entry());
		Excluded excluded = Excluded.NONE.toggle(best.entry());
		PersonalBests.Coins less = PersonalBests.Coins.of(ExcludedTest::net, ExcludedTest::outside, excluded);
		PersonalBests.Result next = PersonalBests.best(coins, entries, sessions, less);
		assertTrue(next.value() < best.value());
		double second = entries.stream().filter(e -> e != best.entry() && net(e) != null).mapToDouble(ExcludedTest::net).max().orElseThrow();
		assertEquals(second, next.value(), 1e-6);
		assertEquals(PersonalBests.best(corpses, entries, sessions, plain), PersonalBests.best(corpses, entries, sessions, less));

		// session coin rate: w/o its coins, over the shorter time
		SessionSummary session = sessions.stream().filter(s -> s.entries().contains(best.entry())).findFirst().orElseThrow();
		Double total = MoneyStats.plus(less.session(session.entries()), less.outside(session.mining()));
		Double expected = session.shafts() < JournalStats.MIN_SHAFTS_FOR_RATE_RECORD ? null : excluded.perHour(session, total);
		Double got = PersonalBests.best(rate, entries, List.of(session), less).value();
		assertEquals(expected, got);
	}

	@Test
	void toggleBackRestoresEverything() {
		SessionSummary session = session();
		JournalEntry out = priced(session);
		Excluded back = Excluded.NONE.toggle(out).toggle(out);
		assertTrue(back.isEmpty());
		assertEquals(MoneyStats.session(session, ExcludedTest::value, ExcludedTest::outside),
				MoneyStats.session(session, back.counted(ExcludedTest::value), ExcludedTest::outside));
		assertEquals(session.rateMillis(), back.moneyMillis(session));
		assertEquals(SessionView.of(session, ExcludedTest::value, ExcludedTest::outside, ZoneId.of("UTC")).view(),
				SessionView.of(session, ExcludedTest::value, ExcludedTest::outside, back, ZoneId.of("UTC")).view());
	}

	// exit null = the shaft ur in. outside mining isnt a JournalEntry
	@Test
	void liveShaftCantBeExcluded() {
		JsonObject json = GSON.toJsonTree(entries.getLast()).getAsJsonObject();
		json.add("exit", null);
		JournalEntry live = GSON.fromJson(json, JournalEntry.class);
		assertFalse(Excluded.canExclude(live));
		assertSame(Excluded.NONE, Excluded.NONE.toggle(live));
		assertFalse(Excluded.canExclude(null));
		assertTrue(Excluded.canExclude(entries.getLast()));
	}

	@Test
	void fileRoundTripsAndKeepsUnknownKeys(@TempDir Path dir) throws IOException {
		Path file = dir.resolve(Excluded.FILE);
		assertSame(Excluded.NONE, ExcludedFile.read(file));
		Excluded two = Excluded.NONE.toggle(entries.get(3)).toggle(entries.get(7));
		ExcludedFile.write(file, two);
		Excluded read = ExcludedFile.read(file);
		assertEquals(two.shafts(), read.shafts());
		assertTrue(read.has(entries.get(3)) && read.has(entries.get(7)) && !read.has(entries.get(4)));

		// newer version's keys + odd items
		Files.writeString(file, "{\"shafts\":[" + entries.get(3).enteredAt() + ",\"x\",null,{\"a\":1}],\"note\":{\"by\":\"later\"},\"version\":2}");
		Excluded newer = ExcludedFile.read(file);
		assertEquals(Set.of(entries.get(3).enteredAt()), newer.shafts());
		ExcludedFile.write(file, newer.toggle(entries.get(9)));
		JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		assertEquals("later", saved.getAsJsonObject("note").get("by").getAsString());
		assertEquals(2, saved.get("version").getAsInt());
		assertEquals(2, saved.getAsJsonArray("shafts").size());
	}

	@Test
	void brokenFileMovedAside(@TempDir Path dir) throws IOException {
		Path file = dir.resolve(Excluded.FILE);
		Files.writeString(file, "{\"shafts\":[1,2");
		assertSame(Excluded.NONE, ExcludedFile.read(file));
		assertFalse(Files.exists(file));
		try (Stream<Path> files = Files.list(dir)) {
			List<String> names = files.map(p -> p.getFileName().toString()).toList();
			assertEquals(1, names.size());
			assertTrue(names.getFirst().startsWith("excluded.json.") && names.getFirst().endsWith(".bad"), names.getFirst());
		}
		// not an object, own folder so the .bad names cant clash
		Path other = Files.createDirectory(dir.resolve("other")).resolve(Excluded.FILE);
		Files.writeString(other, "[1,2]");
		assertSame(Excluded.NONE, ExcludedFile.read(other));
		assertFalse(Files.exists(other));
	}

	// nothing excluded: every old save's numbers as before
	@Test
	void oldSavesUnchangedWithNoneExcluded() throws IOException {
		int checked = 0;
		for (Path dir : OldSaves.withFile("journal.jsonl")) {
			List<JournalEntry> old;
			try {
				old = lines(dir.resolve("journal.jsonl"), JournalEntry.class);
			} catch (RuntimeException e) {
				// oldest formats need JournalFile's upgrades, not this test's
				continue;
			}
			List<MiningEntry> mining = Files.exists(dir.resolve("mining.jsonl")) ? lines(dir.resolve("mining.jsonl"), MiningEntry.class) : List.of();
			List<BreakEntry> breaks = Files.exists(dir.resolve("breaks.jsonl")) ? lines(dir.resolve("breaks.jsonl"), BreakEntry.class) : List.of();
			Function<JournalEntry, ShaftValue> values = ExcludedTest::value;
			assertSame(values, Excluded.NONE.counted(values));
			assertSame(old, Excluded.NONE.counted(old));
			List<SessionSummary> oldSessions = JournalStats.sessions(old, mining, breaks);
			for (SessionSummary session : oldSessions) {
				assertEquals(session.rateMillis(), Excluded.NONE.moneyMillis(session));
				assertEquals(SessionView.of(session, values, ExcludedTest::outside, ZoneId.of("UTC")).view(),
						SessionView.of(session, values, ExcludedTest::outside, Excluded.NONE, ZoneId.of("UTC")).view(), dir + " " + session.id());
			}
			List<Long> rates = new ArrayList<>();
			for (SessionSummary session : oldSessions) rates.add(session.rateMillis());
			assertEquals(rates.stream().mapToLong(Long::longValue).sum(), Excluded.NONE.moneyMillis(oldSessions));
			checked++;
		}
		assertTrue(checked > 5, "old saves checked " + checked);
	}
}
