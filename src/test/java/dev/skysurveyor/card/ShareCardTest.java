package dev.skysurveyor.card;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.DoubleStream;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.card.ShareCard.Row;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.FiestaUse;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.PricedShafts;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.money.ShaftValues;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.review.Line;
import dev.skysurveyor.review.SessionReview;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.screen.JournalText;
import dev.skysurveyor.util.Format;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShareCardTest {
	private static final Path DIR = OldSaves.ROOT.resolve("0.30.0-alpha.38");
	private static final Valuation VALUER = new Valuation(id -> null, PricedShafts.INSTA_SELL, ItemIds.bundled(Map.of()));
	private static final SessionMoney MONEY = new SessionMoney(VALUER, Excluded.NONE);
	private static final int TIER = PricedShafts.INSTA_SELL.metalTierUsed().tier();
	private static final long FIESTA_FLASK = 1796551991638L;
	private static final Pattern SESSION = Pattern.compile("^session " + FIESTA_FLASK + " .* coins=(\\S+) .* perHour=(\\S+) outsidePerHour");
	private static final double M = 1e6;

	@Test
	void saysWhatTheJournalSays() throws Exception {
		SessionSummary session = session();
		ShareCard card = card(session, null);
		Matcher money = Files.readAllLines(DIR.resolve("expected-money.txt")).stream().map(SESSION::matcher).filter(Matcher::find).findFirst().orElseThrow();
		assertEquals(JournalText.coinText(Double.parseDouble(money.group(1))), card.coins());
		assertEquals("§f" + Coins.format(Double.parseDouble(money.group(2))), card.perHour());
		assertEquals(session.start(), card.start());
		assertEquals(new FiestaUse(8, 8), card.fiesta());
		assertEquals(List.of("Avg spawn", "Shafts / h", "Efficiency", "Fine", "Powder"), card.numbers().stream().map(Row::name).toList());
		assertEquals("§f" + Format.duration(session.averageSearchMillis()), card.numbers().getFirst().value());
		assertEquals("§b" + Format.number(session.powder()), card.numbers().getLast().value());
		assertFalse(card.loot().isEmpty());
		assertNull(card.usual());
		assertFalse(card.mined().isEmpty());
		assertFalse(card.corpses().isEmpty());
	}

	@Test
	void everyMinedShaftHasARowAndTheRestOne() throws Exception {
		SessionSummary session = session();
		CardShafts shafts = card(session, null).shafts();
		List<JournalEntry> mined = session.entries().stream().filter(entry -> !NotMined.of(entry)).toList();
		assertTrue(mined.size() <= CardShafts.MINED_ROWS);
		assertEquals(mined.size() + 1, shafts.rows().size());
		for (int i = 0; i < mined.size(); i++) {
			assertEquals(JournalText.shaftCell(mined.get(i)), shafts.rows().get(i).name());
			assertEquals(JournalText.coinText(VALUER.net(mined.get(i))), shafts.rows().get(i).coins());
		}
		assertEquals("§7" + (session.shafts() - mined.size()) + " not mined", shafts.rows().getLast().name());
		assertEquals("§7-", shafts.rows().getLast().mined());
		for (CardShafts.Row row : shafts.rows()) assertEquals(shafts.types().size(), row.corpses().size());
	}

	@Test
	void tooManyShaftsKeepTheBestOnes() throws Exception {
		List<JournalEntry> mined = OldSaves.journal(DIR).stream().filter(entry -> !NotMined.of(entry) && VALUER.net(entry) != null).limit(12).toList();
		Function<JournalEntry, Double> later = entry -> (double) mined.indexOf(entry);
		List<CardShafts.Row> rows = CardShafts.of(mined, later, TIER).rows();
		assertEquals(CardShafts.MINED_ROWS, rows.size());
		assertEquals("§7+ 8 more", rows.getLast().name());
		assertEquals(mined.subList(8, 12).stream().map(JournalText::shaftCell).toList(), rows.subList(0, 4).stream().map(CardShafts.Row::name).toList());
		assertEquals(JournalText.coinText(28.0), rows.getLast().coins());
	}

	@Test
	void theUsualSplitsWhatWentWellAndWrong() throws Exception {
		SessionSummary session = session();
		double rate = MONEY.of(session).perHour();
		Map<Line, Double> lines = Map.of(Line.DROPS, 33.1 * M, Line.EFFICIENCY, -5.9 * M, Line.EARLY, 2 * M, Line.SPAWN_TIME, 4.1 * M, Line.NOT_MEASURED, -3 * M);
		double difference = lines.values().stream().mapToDouble(Double::doubleValue).sum();
		ShareCard.Usual usual = card(session, new Reviewed(rate, rate - difference, lines, Fiesta.State.COLE, 5, 12_000)).usual();
		assertEquals(List.of("Luck", "Your play", "Unexplained"), usual.kinds().stream().map(Row::name).toList());
		assertEquals(List.of(new Row("More Glossy drops", "§a+33.1M"), new Row("Faster spawns", "§a+4.1M"), new Row("None left early", "§a+2.0M")), usual.well());
		assertEquals(List.of(new Row("Efficiency", "§c-5.9M")), usual.wrong());
	}

	@Test
	void aReviewOfAnotherRateIsLeftOut() throws Exception {
		SessionSummary session = session();
		double rate = MONEY.of(session).perHour() + 5 * M;
		assertNull(card(session, new Reviewed(rate, rate, Map.of(), Fiesta.State.COLE, 5, 12_000)).usual());
	}

	@Test
	void sourcesThatDontFitAreOneRowTogether() {
		ShaftValue value = ShaftValues.of(line(Part.MINED, 50), line(Part.GLOSSY, 20), line(Part.OTHER, 15), line(Part.CORPSES, 8), line(Part.SCRAP, 4),
				line(Part.CRYSTALS, 3), line(Part.KEYS, -6), line(Part.FOSSIL, 2));
		MoneyStats stats = MoneyStats.of(List.of(new EntryBuilder().build()), entry -> value, List.of(), entry -> null, false);
		assertEquals(List.of(new Row("Mined gems", "§6+50.0M"), new Row("Glossy", "§6+20.0M"), new Row("Corpse loot", "§6+8.0M"), new Row("Keys", "§c-6.0M"),
				new Row("Scrap", "§6+4.0M"), new Row("Other", "§6+20.0M")), ShareCard.from(stats));
	}

	private static ShaftValue.Line line(Part part, double millions) {
		return new ShaftValue.Line(part, part.displayName(), 1, millions * M);
	}

	@Test
	void onlyAGoodPlaceIsTold() {
		List<Double> rates = DoubleStream.iterate(1, rate -> rate + 1).limit(34).boxed().toList();
		assertEquals("Best of 34 sessions", ShareCard.place(34.0, rates));
		assertEquals("2nd best of 34", ShareCard.place(33.0, rates));
		assertEquals("3rd best of 34", ShareCard.place(32.0, rates));
		assertEquals("10th best of 34", ShareCard.place(25.0, rates));
		assertNull(ShareCard.place(24.0, rates));
		assertNull(ShareCard.place(4.0, rates.subList(0, 8)));
		assertNull(ShareCard.place(4.0, rates.subList(0, 4)));
		assertNull(ShareCard.place(99.0, rates));
		assertNull(ShareCard.place(null, rates));
	}

	@Test
	void olderSavesMakeACardToo() throws Exception {
		Path dir = OldSaves.ROOT.resolve("0.25.0");
		for (SessionSummary session : sessions(dir)) {
			ShareCard card = card(session, null);
			assertFalse(card.fiesta().any());
			assertTrue(card.from().size() <= ShareCard.SOURCES);
			assertTrue(card.shafts().rows().size() <= CardShafts.MINED_ROWS + 1);
		}
	}

	private static SessionSummary session() throws Exception {
		return sessions(DIR).stream().filter(session -> session.id() == FIESTA_FLASK).findFirst().orElseThrow();
	}

	private static List<SessionSummary> sessions(Path dir) throws Exception {
		return new ArrayList<>(JournalStats.sessions(OldSaves.journal(dir), OldSaves.mining(dir), OldSaves.breaks(dir)));
	}

	private static ShareCard card(SessionSummary session, SessionReview review) {
		return ShareCard.of(session, new ShareCard.Money(MONEY.of(session), MONEY.breakdown(session), VALUER::net, List.of(), TIER), review);
	}
}
