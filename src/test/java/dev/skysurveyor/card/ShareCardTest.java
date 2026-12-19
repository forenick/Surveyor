package dev.skysurveyor.card;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.FiestaUse;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.screen.JournalText;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Format;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShareCardTest {
	private static final Path DIR = OldSaves.ROOT.resolve("0.30.0-alpha.38");
	private static final Valuation VALUER = new Valuation(id -> null, MoneySettings.DEFAULTS.withRareDrops(MoneySettings.RareDrops.AS_DROPPED),
			ItemIds.bundled(Map.of()));
	private static final SessionMoney MONEY = new SessionMoney(VALUER, Excluded.NONE);
	private static final int TIER = MoneySettings.DEFAULTS.metalTierUsed().tier();
	private static final long FIESTA_FLASK = 1796551991638L;
	private static final long NO_FLASK = 1796846966465L;
	private static final Pattern SESSION = Pattern.compile("^session (\\d+) .* coins=(\\S+) .* perHour=(\\S+) outsidePerHour");
	private static final Pattern SHAFT = Pattern.compile("^(\\d+) (\\S+) (\\S+) powder=\\d+ corpses=\\{(.*?)\\} gems=");
	private static final Pattern LAPIS = Pattern.compile("Lapis=CorpseCount\\[looted=(\\d+), total=(\\d+)\\]");

	@Test
	void fiestaAndFlaskSessionShowsTheJournalsNumbers() throws Exception {
		Data data = data(DIR);
		SessionSummary session = data.session(FIESTA_FLASK);
		ShareCard card = card(session, data);
		String[] money = expectedMoney().get(FIESTA_FLASK);

		assertEquals(session.start(), card.start());
		assertEquals(session.end(), card.end());
		assertEquals(4_265_024, card.lengthMillis());
		assertEquals(8, card.shafts());
		assertEquals(JournalText.coinText(Double.parseDouble(money[0])), card.coins());
		assertEquals("§6" + Coins.format(Double.parseDouble(money[1])), card.perHour());
		assertEquals(JournalText.coinText(Double.parseDouble(money[0])).substring(0, 3), "§6+");
		assertTrue(card.fiesta().all());
		assertEquals(new FiestaUse(8, 8), card.fiesta());

		assertEquals(List.of("spawn", "lapis", "powder", "eff", "flask"), card.cells().stream().map(ShareCard.Cell::id).toList());
		assertEquals(List.of("Avg spawn", "Lapis", "Powder", "Efficiency", "Flask"), card.cells().stream().map(ShareCard.Cell::label).toList());
		assertEquals("§f7 of 8", cell(card, "flask"));
		int[] lapis = expectedLapis(session);
		assertEquals("§9" + lapis[0] + "/" + lapis[1], cell(card, "lapis"));
		assertEquals("§a" + Format.duration(session.averageSearchMillis()), cell(card, "spawn"));
		assertEquals("§b" + Format.number(session.powder()), cell(card, "powder"));

		Map<Long, String> exits = expectedExits();
		Long allTimeSpawn = JournalStats.averageSearch(data.entries());
		assertEquals(8, card.rows().size());
		assertEquals(0, card.more());
		for (int i = 0; i < session.entries().size(); i++) {
			JournalEntry entry = session.entries().get(i);
			ShareCard.Row row = card.rows().get(i);
			assertEquals(exits.get(entry.enteredAt()).equals("DEATH") ? "§bFroze" : "§b" + entry.coldAtExit(), row.cold(), "cold " + i);
			assertEquals(JournalText.mined(entry, TIER), row.mined());
			assertEquals(JournalText.coinText(VALUER.net(entry)), row.coins());
			assertEquals(JournalText.shortCorpses(entry), row.corpses());
			assertTrue(row.fiesta());
			assertEquals(entry.flaskMillis() > 0, row.flask());
			assertEquals(entry.searchMillis() < allTimeSpawn, row.faster(), "faster " + i);
		}
		assertEquals(List.of(false, true, true, true, true, true, true, true), card.rows().stream().map(ShareCard.Row::flask).toList());
		ShareCard.Row onyx = card.rows().get(1);
		assertEquals(List.of("§91L §61U §71T", "§7519.4", "§b-99"), List.of(onyx.corpses(), onyx.mined(), onyx.cold()));
		ShareCard.Row amethyst = card.rows().get(6);
		assertEquals(List.of("§92L §80/1U", "§8-"), List.of(amethyst.corpses(), amethyst.mined()));
		assertEquals("§bFroze", card.rows().getLast().cold());
		ShareCard.Row topaz = card.rows().getLast();
		assertTrue(topaz.name().contains("Topaz"), topaz.name());
		assertEquals("§74m 7s", topaz.flaskTime());
		assertEquals("§f1m 47s", topaz.spawn());
		assertEquals("§f12s", card.rows().getFirst().inside());
		assertNull(card.rows().get(1).flaskTime());
		assertEquals("§710s", card.rows().get(6).flaskTime());
		double slowest = session.entries().stream().mapToLong(JournalEntry::searchMillis).max().orElseThrow();
		assertEquals(45_236 / slowest, card.rows().getFirst().bar(), 1e-9);
		assertEquals(1.0, card.rows().stream().mapToDouble(ShareCard.Row::bar).max().orElseThrow(), 1e-9);
	}

	@Test
	void fiestaOnSomeShaftsSaysHowMany() throws Exception {
		Data data = data(DIR);
		SessionSummary real = data.session(FIESTA_FLASK);
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 0; i < real.entries().size(); i++) {
			JournalEntry entry = real.entries().get(i);
			entries.add(i < 3 ? entry.withFiesta(false, entry.flaskMillis()) : entry);
		}
		SessionSummary part = new SessionSummary(real.id(), entries, real.mining(), real.breaks(), real.breakAfter());
		ShareCard card = card(part, data);
		assertEquals(new FiestaUse(5, 8), card.fiesta());
		assertTrue(card.fiesta().any());
		assertFalse(card.fiesta().all());
		for (int i = 0; i < entries.size(); i++) assertEquals(i >= 3, card.rows().get(i).fiesta());
		assertFalse(card.rows().getFirst().fiesta());
		assertTrue(card.rows().getLast().fiesta());
	}

	@Test
	void noFlaskLeavesTheCellOut() throws Exception {
		Data data = data(DIR);
		SessionSummary session = data.session(NO_FLASK);
		ShareCard card = card(session, data);
		assertNull(JournalText.cardValue("eff", JournalText.Card.of(session, MONEY.of(session))));
		assertEquals(List.of("spawn", "lapis", "powder"), card.cells().stream().map(ShareCard.Cell::id).toList());
		assertTrue(card.fiesta().all());
		assertTrue(card.rows().stream().noneMatch(ShareCard.Row::flask));
		assertEquals(card(data.session(NO_FLASK), data).shafts(), card.rows().size());
		assertTrue(card.rows().stream().allMatch(row -> row.flaskTime() == null));
	}

	@Test
	void olderSavesHaveNeitherFiestaNorFlask() throws Exception {
		Data data = data(OldSaves.ROOT.resolve("0.25.0"));
		for (SessionSummary session : data.sessions()) {
			ShareCard card = card(session, data);
			assertFalse(card.fiesta().any());
			assertTrue(card.cells().stream().noneMatch(c -> c.id().equals("flask")));
			assertTrue(card.rows().stream().noneMatch(row -> row.flask() || row.fiesta()));
		}
	}

	@Test
	void tooManyShaftsShowWhatFitsAndACount() throws Exception {
		Data data = data(DIR);
		SessionSummary many = new SessionSummary(1, data.entries().subList(0, 80));
		ShareCard card = card(many, data);
		assertEquals(ShareCard.ROWS - 1, card.rows().size());
		assertEquals(80 - ShareCard.ROWS + 1, card.more());
		List<JournalEntry> shown = ShareCard.shown(many.entries());
		assertEquals(shown.stream().map(JournalText::shaftCell).toList(), card.rows().stream().map(ShareCard.Row::name).toList());
		assertTrue(shown.stream().noneMatch(NotMined::of), "mined shafts first");
		assertTrue(many.entries().indexOf(shown.getLast()) > ShareCard.ROWS, "skips shafts not mined");
		assertInOrder(many.entries(), shown);
		SessionSummary full = new SessionSummary(1, data.entries().subList(0, ShareCard.ROWS));
		assertEquals(ShareCard.ROWS, card(full, data).rows().size());
		assertEquals(0, card(full, data).more());
	}

	@Test
	void fewMinedShaftsAreFilledUpInOrder() throws Exception {
		List<JournalEntry> entries = data(DIR).entries();
		List<JournalEntry> picked = new ArrayList<>();
		for (JournalEntry entry : entries) {
			boolean mined = !NotMined.of(entry);
			long minedSoFar = picked.stream().filter(e -> !NotMined.of(e)).count();
			if (mined ? minedSoFar < 3 : picked.size() - minedSoFar < 20) picked.add(entry);
		}
		List<JournalEntry> shown = ShareCard.shown(picked);
		assertEquals(ShareCard.ROWS - 1, shown.size());
		assertEquals(3, shown.stream().filter(e -> !NotMined.of(e)).count());
		assertTrue(shown.containsAll(picked.stream().filter(e -> !NotMined.of(e)).toList()));
		assertInOrder(picked, shown);
	}

	private static void assertInOrder(List<JournalEntry> all, List<JournalEntry> shown) {
		int last = -1;
		for (JournalEntry entry : shown) {
			int at = all.indexOf(entry);
			assertTrue(at > last, "session order");
			last = at;
		}
	}

	@Test
	void allTimeIsTheStatsTabsRateFromFiveSessions() throws Exception {
		Data data = data(DIR);
		SessionSummary session = data.session(FIESTA_FLASK);
		Double perHour = MONEY.perHour(data.sessions(), data.entries(), inSessions(data.sessions()));
		String range = Files.readAllLines(DIR.resolve("expected-money.txt")).stream().filter(l -> l.startsWith("range ")).findFirst().orElseThrow();
		Matcher m = Pattern.compile("perHour=(\\S+)").matcher(range);
		assertTrue(m.find());
		assertEquals(Double.parseDouble(m.group(1)), perHour, 0.05);
		Worth worth = MONEY.of(session);
		assertEquals("§6" + Coins.format(perHour), ShareCard.of(session, worth, VALUER::net, new ShareCard.Journal(60, perHour, null, TIER)).allTime());
		assertEquals("§6" + Coins.format(perHour),
				ShareCard.of(session, worth, VALUER::net, new ShareCard.Journal(ShareCard.ALL_TIME_SESSIONS, perHour, null, TIER)).allTime());
		assertNull(ShareCard.of(session, worth, VALUER::net, new ShareCard.Journal(ShareCard.ALL_TIME_SESSIONS - 1, perHour, null, TIER)).allTime());
		assertNull(ShareCard.of(session, worth, VALUER::net, new ShareCard.Journal(60, null, null, TIER)).allTime());
	}

	private record Data(List<JournalEntry> entries, List<MiningEntry> mining, List<SessionSummary> sessions) {
		SessionSummary session(long id) {
			return sessions.stream().filter(s -> s.id() == id).findFirst().orElseThrow();
		}
	}

	private static Data data(Path dir) throws Exception {
		List<JournalEntry> entries = new JournalFile(dir.resolve("journal.jsonl"), Runnable::run).load().join();
		List<MiningEntry> mining = read(dir.resolve("mining.jsonl"), MiningEntry.class, e -> e.items() != null);
		List<BreakEntry> breaks = read(dir.resolve("breaks.jsonl"), BreakEntry.class, e -> e.to() > e.from());
		return new Data(entries, mining, JournalStats.sessions(entries, mining, breaks));
	}

	private static <T> List<T> read(Path file, Class<T> type, Predicate<T> complete) throws Exception {
		if (!Files.exists(file)) return List.of();
		return new JsonLinesFile<>(file, type, complete, Runnable::run).load().join();
	}

	private static List<MiningEntry> inSessions(List<SessionSummary> sessions) {
		List<MiningEntry> mining = new ArrayList<>();
		for (SessionSummary session : sessions) mining.addAll(session.mining());
		return mining;
	}

	private static ShareCard card(SessionSummary session, Data data) {
		return ShareCard.of(session, MONEY.of(session), VALUER::net,
				new ShareCard.Journal(data.sessions().size(), null, JournalStats.averageSearch(data.entries()), TIER));
	}

	private static String cell(ShareCard card, String id) {
		return card.cells().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().value();
	}

	private static Map<Long, String[]> expectedMoney() throws Exception {
		Map<Long, String[]> out = new HashMap<>();
		for (String line : Files.readAllLines(DIR.resolve("expected-money.txt"))) {
			if (line.startsWith("# every")) break;
			Matcher m = SESSION.matcher(line);
			if (m.find()) out.put(Long.parseLong(m.group(1)), new String[] {m.group(2), m.group(3)});
		}
		return out;
	}

	private static Map<Long, String> expectedExits() throws Exception {
		Map<Long, String> out = new HashMap<>();
		for (String line : Files.readAllLines(DIR.resolve("expected-journal.txt"))) {
			Matcher m = SHAFT.matcher(line);
			if (m.find()) out.put(Long.parseLong(m.group(1)), m.group(3));
		}
		return out;
	}

	private static int[] expectedLapis(SessionSummary session) throws Exception {
		int[] sum = new int[2];
		List<Long> ids = session.entries().stream().map(JournalEntry::enteredAt).toList();
		for (String line : Files.readAllLines(DIR.resolve("expected-journal.txt"))) {
			Matcher m = SHAFT.matcher(line);
			if (!m.find() || !ids.contains(Long.parseLong(m.group(1)))) continue;
			Matcher lapis = LAPIS.matcher(m.group(4));
			if (!lapis.find()) continue;
			sum[0] += Integer.parseInt(lapis.group(1));
			sum[1] += Integer.parseInt(lapis.group(2));
		}
		return sum;
	}
}
