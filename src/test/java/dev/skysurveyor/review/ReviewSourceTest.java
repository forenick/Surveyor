package dev.skysurveyor.review;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.money.ConsumableUse;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.RngMeter;
import dev.skysurveyor.money.Sale;
import dev.skysurveyor.money.Sales;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Spend;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.review.ReviewData.Session;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewData.Stay;
import dev.skysurveyor.review.SessionReview.NoPrices;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.settings.MoneySettings;

import static dev.skysurveyor.journal.SessionBuilder.session;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReviewSourceTest {
	private static final Path NEWEST = OldSaves.ROOT.resolve("0.30.0-alpha.38");
	private static final Path BEFORE_MINING = OldSaves.ROOT.resolve("0.24.0-alpha.14");
	private static final double YELLOW_UP_TO = GameData.defaults().start("close_call");
	private static final PriceBook PRICES = PriceBook.fromJson(
			JsonParser.parseString(OldSaves.read(Path.of("src/gametest/resources/seed/prices.json"))).getAsJsonObject());

	private static List<SessionSummary> journal(Path dir) {
		return JournalStats.sessions(OldSaves.journal(dir), OldSaves.mining(dir), OldSaves.breaks(dir), Breaks.BREAK_MILLIS, SessionBook.NONE);
	}

	private static ReviewSource source(Path dir, Excluded excluded, List<Sale> sales) {
		return source(dir, excluded, sales, PRICES::get, MoneySettings.DEFAULTS.withVanguardSales(true));
	}

	private static ReviewSource source(Path dir, Excluded excluded, List<Sale> sales, ShaftValue.Prices prices, MoneySettings settings) {
		Path uses = dir.resolve(ConsumableUse.FILE);
		return new ReviewSource(prices, settings, ItemIds.bundled(Map.of()), excluded,
				Files.exists(uses) ? OldSaves.lines(uses, ConsumableUse.class, ConsumableUse::complete) : List.of(), sales, YELLOW_UP_TO);
	}

	private static Worth shown(ReviewSource source, SessionSummary session) {
		Spend spend = Spend.of(source.uses(), source.settings(), source.today()).withSales(Sales.of(source.sales(), source.settings()));
		return new SessionMoney(new Valuation(source.today(), source.settings(), source.ids()), source.excluded(), spend).of(session);
	}

	private static void assertSameMoney(ReviewSource source, SessionSummary session, List<SessionSummary> journal) {
		Session read = source.data(session, journal).session();
		Worth worth = shown(source, session);
		assertEquals(worth.coins() == null ? 0 : worth.coins(), read.perHour() * read.seconds() / 3600, 0.01, "coins " + session.id());
		assertEquals(worth.moneyMillis(), read.seconds() * 1000, 0.01, "time " + session.id());
	}

	private static Excluded everyThirdShaft(List<SessionSummary> journal) {
		List<JournalEntry> entries = journal.stream().flatMap(session -> session.entries().stream()).toList();
		return Excluded.of(Stream.iterate(0, i -> i < entries.size(), i -> i + 3).map(i -> entries.get(i).enteredAt())
				.collect(Collectors.toSet()));
	}

	@TestFactory
	Stream<DynamicTest> sessionsHaveTheCoinsTheJournalShows() {
		return OldSaves.withFile("journal.jsonl").stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			List<SessionSummary> journal = journal(dir);
			for (SessionSummary session : journal) {
				assertSameMoney(source(dir, Excluded.NONE, List.of()), session, List.of());
				assertSameMoney(source(dir, everyThirdShaft(journal), List.of()), session, List.of());
			}
		}));
	}

	@Test
	void aPickedDropOrLeftOutLootKeepsTheReviewOnTheShownRate() {
		RngMeter meter = new RngMeter("Skeleton Key", 1_250_000, Map.of("Lapis", 500.0, "Umber", 2_500.0, "Tungsten", 2_500.0), 0, null, null);
		List<SessionSummary> journal = journal(NEWEST);
		for (boolean rare : List.of(true, false)) {
			ReviewSource source = source(NEWEST, Excluded.NONE, List.of(), ShaftValue.Prices.of(PRICES::get, meter), MoneySettings.DEFAULTS.withRareLoot(rare));
			for (SessionSummary session : journal) assertSameMoney(source, session, List.of());
		}
	}

	@Test
	void aVanguardSaleHasItsOwnLine() {
		SessionSummary session = journal(NEWEST).getFirst();
		Sale sale = new Sale(session.end(), session.entries().getFirst().enteredAt(), 5_000_000, session.id());
		assertSameMoney(source(NEWEST, Excluded.NONE, List.of(sale)), session, List.of());
		assertSameMoney(source(NEWEST, Excluded.of(Set.of(sale.shaft())), List.of(sale)), session, List.of());
		Sale lostShaft = new Sale(session.end(), 1, 5_000_000, session.id());
		assertSameMoney(source(NEWEST, Excluded.NONE, List.of(lostShaft)), session, List.of());

		List<SessionSummary> journal = journal(NEWEST);
		SessionSummary reviewed = journal.stream().filter(s -> source(NEWEST, Excluded.NONE, List.of()).review(s, journal) instanceof Reviewed)
				.findFirst().orElseThrow();
		Sale sold = new Sale(reviewed.end(), reviewed.entries().getFirst().enteredAt(), 5_000_000, reviewed.id());
		Reviewed without = (Reviewed) source(NEWEST, Excluded.NONE, List.of()).review(reviewed, journal);
		Reviewed with = (Reviewed) source(NEWEST, Excluded.NONE, List.of(sold)).review(reviewed, journal);
		for (Line line : Line.values()) {
			double more = line == Line.SOLD ? with.perHour() - without.perHour() : 0;
			assertEquals(without.lines().getOrDefault(line, 0.0) + more, with.lines().getOrDefault(line, 0.0), 0.01, line.name());
		}
	}

	@Test
	void aPauseWhileMiningIsNoTimeInTheShaft() {
		SessionSummary session = journal(NEWEST).stream().filter(s -> s.breaks().isEmpty() && s.entries().stream().anyMatch(ReviewSourceTest::measured))
				.findFirst().orElseThrow();
		int at = session.entries().indexOf(session.entries().stream().filter(ReviewSourceTest::measured).findFirst().orElseThrow());
		JournalEntry entry = session.entries().get(at);
		long from = entry.enteredAt() + entry.durationMillis() / 2;
		SessionSummary paused = session.withBreaks(List.of(new BreakEntry(BreakEntry.VERSION, session.id(), from, from + 120_000, "manual")));
		ReviewSource source = source(NEWEST, Excluded.NONE, List.of());
		assertSameMoney(source, paused, List.of());
		Shaft before = source.data(session, List.of()).session().shafts().get(at);
		Shaft after = source.data(paused, List.of()).session().shafts().get(at);
		assertEquals(before.seconds() - 120, after.seconds(), 0.01);
		assertEquals(before.mined().blocks(), after.mined().blocks(), 0.01);
	}

	private static boolean measured(JournalEntry entry) {
		return Learner.mined(entry) && !entry.sackFull();
	}

	private static SessionSummary priced(long start, Map<String, ItemPrice> prices) {
		return session(start, List.of(EntryBuilder.entry(start, start).prices(prices).build())).build();
	}

	private static ItemPrice offer(double coins) {
		return new ItemPrice(coins, coins, null);
	}

	@Test
	void missingPricesComeFromTheNearestShaft() {
		long day = 86_400_000;
		SessionSummary reviewed = priced(10 * day, Map.of("FLAWLESS_JADE_GEM", offer(1)));
		List<SessionSummary> journal = List.of(priced(13 * day, Map.of("FLAWLESS_JASPER_GEM", offer(2), "FLAWLESS_ONYX_GEM", offer(3))), reviewed,
				priced(9 * day, Map.of("FLAWLESS_JASPER_GEM", offer(4), "FLAWLESS_JADE_GEM", offer(5))), priced(8 * day, Map.of("FLAWLESS_JASPER_GEM", offer(6))));
		MoneySettings untaxed = MoneySettings.DEFAULTS.withGemTier(MoneySettings.GemTier.FLAWLESS).withBazaarTax(0);
		ReviewSource thatDay = new ReviewSource(id -> offer(7), untaxed, ItemIds.bundled(Map.of()), Excluded.NONE, List.of(), List.of(), YELLOW_UP_TO);
		Map<String, Double> prices = thatDay.data(reviewed, journal).gemPrices();
		assertEquals(1, prices.get("Jade") * GemYield.RECIPE, 1e-9);
		assertEquals(4, prices.get("Jasper") * GemYield.RECIPE, 1e-9);
		assertEquals(3, prices.get("Onyx") * GemYield.RECIPE, 1e-9);
		assertEquals(7, prices.get("Opal") * GemYield.RECIPE, 1e-9);

		Map<String, Double> nothingSaved = thatDay.data(priced(10 * day, Map.of()), journal).gemPrices();
		assertEquals(Set.of(7.0 / GemYield.RECIPE), Set.copyOf(nothingSaved.values()));
		ReviewSource today = new ReviewSource(id -> offer(7), untaxed.withOldShafts(MoneySettings.OldShafts.TODAY), ItemIds.bundled(Map.of()),
				Excluded.NONE, List.of(), List.of(), YELLOW_UP_TO);
		assertEquals(Set.of(7.0 / GemYield.RECIPE), Set.copyOf(today.data(reviewed, journal).gemPrices().values()));
	}

	private static List<Double> flawedPerCorpse(List<JournalEntry> entries) {
		return source(NEWEST, Excluded.NONE, List.of()).data(session(1, entries).build(), List.of()).session().shafts().stream()
				.map(shaft -> shaft.flawedPerCorpse() * 100).toList();
	}

	@Test
	void anUnknownPetIsTheAverageOfTheMinedShafts() {
		JournalEntry mined = OldSaves.journal(NEWEST).stream().filter(ReviewSourceTest::measured).findFirst().orElseThrow();
		JournalEntry unknown = EntryBuilder.from(mined).perfection(null).build();
		List<JournalEntry> entries = List.of(unknown, EntryBuilder.from(mined).perfection(0.5).build(), EntryBuilder.from(mined).perfection(0.0).build(),
				EntryBuilder.entry(1, 1).perfection(1.0).build());
		assertEquals(List.of(0.25, 0.5, 0.0, 1.0), flawedPerCorpse(entries));
		assertEquals(List.of(1.0), flawedPerCorpse(List.of(unknown)));
	}

	@Test
	void saysWhenThereAreNoPrices() {
		List<SessionSummary> journal = journal(NEWEST);
		ReviewSource source = new ReviewSource(null, MoneySettings.DEFAULTS.withOldShafts(MoneySettings.OldShafts.TODAY), ItemIds.bundled(Map.of()),
				Excluded.NONE, List.of(), List.of(), YELLOW_UP_TO);
		SessionSummary longest = journal.stream().max(Comparator.comparingLong(SessionSummary::rateMillis)).orElseThrow();
		assertInstanceOf(NoPrices.class, source.review(longest, journal));
	}

	@TestFactory
	Stream<DynamicTest> linesAddUp() {
		return OldSaves.withFile("journal.jsonl").stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			List<SessionSummary> journal = journal(dir);
			ReviewSource source = source(dir, Excluded.NONE, List.of());
			int reviews = 0;
			for (SessionSummary session : journal) {
				if (!(source.review(session, journal) instanceof Reviewed review)) continue;
				reviews++;
				assertEquals(shown(source, session).perHour(), review.perHour(), 0.01, "Coins / h " + session.id());
				assertEquals(review.difference(), review.lines().values().stream().mapToDouble(Double::doubleValue).sum(), 1, "lines " + session.id());
			}
			if (dir.equals(NEWEST)) assertTrue(reviews > 0, "no session with a review to check");
		}));
	}

	@Test
	void noReviewFromBeforeMiningWasMeasured() {
		List<SessionSummary> journal = journal(BEFORE_MINING);
		ReviewSource source = source(BEFORE_MINING, Excluded.NONE, List.of());
		List<SessionSummary> longEnough = journal.stream().filter(session -> session.rateMillis() >= SessionReview.SHORTEST_SECONDS * 1000
				&& session.shafts() >= SessionReview.FEWEST_SHAFTS).toList();
		assertFalse(longEnough.isEmpty());
		for (SessionSummary session : longEnough) {
			assertEquals(0, assertInstanceOf(NotEnough.class, source.review(session, journal)).mined());
		}
	}

	private static SessionSummary reviewed(ReviewSource source, List<SessionSummary> journal) {
		return journal.stream().filter(s -> source.review(s, journal) instanceof Reviewed && s.entries().stream().anyMatch(ReviewSourceTest::measured))
				.findFirst().orElseThrow();
	}

	private static void assertAddsUp(Reviewed review) {
		for (Map.Entry<Line, Double> line : review.lines().entrySet()) assertTrue(Double.isFinite(line.getValue()), line.toString());
		assertEquals(review.difference(), review.lines().values().stream().mapToDouble(Double::doubleValue).sum(), 1);
	}

	@Test
	void aShaftPausedForAllOfItsMiningIsNotMeasured() {
		List<SessionSummary> journal = journal(NEWEST);
		ReviewSource source = source(NEWEST, Excluded.NONE, List.of());
		SessionSummary session = reviewed(source, journal);
		JournalEntry entry = session.entries().stream().filter(ReviewSourceTest::measured).findFirst().orElseThrow();
		long from = entry.enteredAt() + entry.mining().setupMillis();
		SessionSummary paused = session.withBreaks(List.of(new BreakEntry(BreakEntry.VERSION, session.id(), from, from + entry.mining().millis(), "manual")));
		Shaft shaft = source.data(paused, journal).session().shafts().get(session.entries().indexOf(entry));
		assertEquals(Stay.UNMEASURED, shaft.stay());
		assertAddsUp((Reviewed) source.review(paused, journal));
	}

	private static SessionSummary startedInFirstMined(SessionSummary session, long millisInside) {
		JournalEntry first = session.entries().stream().filter(ReviewSourceTest::measured).findFirst().orElseThrow();
		List<JournalEntry> entries = session.entries().subList(session.entries().indexOf(first), session.entries().size());
		long start = first.enteredAt() + millisInside;
		return new SessionSummary(start, entries, session.mining().stream().filter(entry -> entry.at() > start).toList(), List.of(), session.breakAfter());
	}

	@Test
	void aSessionThatStartsWithAShaftMeasuresIt() {
		List<SessionSummary> journal = journal(NEWEST);
		ReviewSource source = source(NEWEST, Excluded.NONE, List.of());
		SessionSummary started = startedInFirstMined(reviewed(source, journal), 1_090);
		assertEquals(Stay.MINED, source.data(started, List.of()).session().shafts().getFirst().stay());
	}

	@Test
	void aSessionStartedInAShaftCountsOnlyTheRestOfIt() {
		List<SessionSummary> journal = journal(NEWEST);
		ReviewSource source = source(NEWEST, Excluded.NONE, List.of());
		SessionSummary session = reviewed(source, journal);
		SessionSummary started = startedInFirstMined(session, 300_000);
		JournalEntry first = started.entries().getFirst();
		List<SessionSummary> earlier = journal.stream().filter(s -> s.id() != session.id()).toList();
		Session read = source.data(started, earlier).session();
		assertEquals((first.durationMillis() - 300_000) / 1000.0, read.shafts().getFirst().seconds(), 1e-9);
		assertEquals(Stay.UNMEASURED, read.shafts().getFirst().stay());
		assertTrue(read.shafts().stream().mapToDouble(Shaft::seconds).sum() <= read.seconds());
		assertAddsUp((Reviewed) source.review(started, earlier));
	}
}
