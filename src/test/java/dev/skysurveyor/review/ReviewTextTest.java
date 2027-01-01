package dev.skysurveyor.review;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.review.Line.Kind;
import dev.skysurveyor.review.ReviewText.Part;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ReviewTextTest {
	private static final ReviewFixture FIXTURE = ReviewFixture.read();
	private static final double YELLOW_UP_TO = GameData.defaults().start("close_call");
	private static final double M = 1e6;

	private static Reviewed review(Map<Line, Double> lines) {
		return review(100 * M, lines);
	}

	private static Reviewed review(double usual, Map<Line, Double> lines) {
		double difference = lines.values().stream().mapToDouble(Double::doubleValue).sum();
		return new Reviewed(usual + difference, usual, lines, Fiesta.State.FLASK, 5, 12_420);
	}

	private static ReviewText text(Map<Line, Double> lines) {
		return ReviewText.of(review(lines));
	}

	private static List<String> rows(ReviewText text) {
		return text.parts().stream().map(part -> part.name() + " " + ReviewText.amount(part.amount())).toList();
	}

	private static List<String> reasons(ReviewText text) {
		return text.reasons().stream().map(reason -> reason.name() + " " + ReviewText.amount(reason.amount())).toList();
	}

	private static List<String> hover(ReviewText text, Kind kind) {
		return text.parts().stream().filter(part -> part.kind() == kind).flatMap(part -> part.rows().stream())
				.map(row -> row.name() + " " + ReviewText.amount(row.amount())).toList();
	}

	@Test
	void goodLuckHidesPoorPlay() {
		int at = FIXTURE.sessions().stream().map(ReviewData.Session::id).toList().indexOf(1797628899956L);
		ReviewText text = ReviewText.of((Reviewed) SessionReview.of(FIXTURE.data(at), YELLOW_UP_TO));
		assertEquals("§c3.4M / h §7under your usual", text.heading(false));
		assertEquals("§c3.4M / h §7under usual", text.heading(true));
		assertEquals(List.of("Your play -15.0M", "Luck +13.0M", "Unexplained -1.4M"), rows(text));
		assertEquals(List.of("Good shaft types +6.9M", "More Glossy drops +6.2M", "Mine or skip -5.0M"), reasons(text));
		assertEquals(List.of("shaft types", "Glossy drops", "mine or skip"), text.reasons().stream().map(ReviewText.Reason::chatName).toList());
		assertEquals(List.of("Mine or skip"), text.reasons(Kind.PLAY).stream().map(ReviewText.Reason::name).toList());
		assertEquals(List.of("Mine or skip -5.0M", "Shafts left early -4.0M", "Short breaks -3.4M", "No full sack +2.6M", "Consumables -2.3M",
				"Pickaxe ability -1.8M", "Keys -0.7M", "Smaller ones -0.4M"), hover(text, Kind.PLAY));
	}

	@Test
	void everyNamesTheSmallOnesToo() {
		Map<Line, Double> lines = Map.of(Line.EFFICIENCY, -5.9 * M, Line.BREAKS, -1.4 * M, Line.CORPSES, 4.7 * M, Line.PET, 0.4 * M);
		assertEquals(List.of("Efficiency -5.9M", "More corpses +4.7M", "Short breaks -1.4M"),
				ReviewText.every(review(lines)).stream().map(reason -> reason.name() + " " + ReviewText.amount(reason.amount())).toList());
	}

	@Test
	void everyReviewAddsUp() {
		for (int i = 0; i < FIXTURE.sessions().size(); i++) {
			if (!(SessionReview.of(FIXTURE.data(i), YELLOW_UP_TO) instanceof Reviewed review)) continue;
			ReviewText text = ReviewText.of(review);
			assertEquals(text.difference(), text.parts().stream().mapToLong(Part::amount).sum());
			for (Part part : text.parts()) assertEquals(part.amount(), part.rows().stream().mapToLong(ReviewText.Row::amount).sum());
		}
	}

	@Test
	void thePartFurthestFromItsRoundedValueTakesTheRest() {
		ReviewText text = text(Map.of(Line.TYPES, 1.04 * M, Line.CHOICE, 1.03 * M, Line.TUNNEL, 1.03 * M));
		assertEquals(List.of("Luck +1.1M", "Your play +1.0M", "Unexplained +1.0M"), rows(text));
		assertEquals("§a3.1M / h §7above your usual", text.heading(false));
	}

	@Test
	void headingIsTheShownRateMinusTheShownUsual() {
		Reviewed review = review(124.28 * M, Map.of(Line.TYPES, -14.52 * M, Line.CHOICE, 4.01 * M, Line.TUNNEL, 1.07 * M));
		assertEquals("114.8M", Coins.format(review.perHour()));
		assertEquals("124.3M", Coins.format(review.usual()));
		ReviewText text = ReviewText.of(review);
		assertEquals("§c9.5M / h §7under your usual", text.heading(false));
		assertEquals(-95, text.parts().stream().mapToLong(Part::amount).sum());
	}

	@Test
	void aboutYourUsualWhenTheShownNumbersAreEqual() {
		assertEquals("§7About your usual", ReviewText.of(review(99.96 * M, Map.of(Line.TYPES, 0.08 * M))).heading(false));
	}

	@Test
	void aRateNotShownInMillionsRoundsTheDifferenceItself() {
		assertEquals("§a0.1M / h §7above your usual", ReviewText.of(review(0.94 * M, Map.of(Line.TYPES, 0.12 * M))).heading(false));
		assertEquals("§a1.0M / h §7above your usual", ReviewText.of(review(999.44 * M, Map.of(Line.TYPES, 0.98 * M))).heading(false));
	}

	@Test
	void unexplainedGoesLast() {
		assertEquals(List.of("Your play -0.6M", "Luck 0.0M", "Unexplained +9.0M"), rows(text(Map.of(Line.TUNNEL, 9 * M, Line.KEYS, -0.6 * M))));
	}

	@Test
	void aReasonIsAtLeastTwoMillion() {
		assertEquals(List.of(), text(Map.of(Line.TYPES, 1.99 * M, Line.KEYS, -1.99 * M)).reasons());
		assertEquals(List.of("Keys -5.0M", "Pet +4.0M", "Corpse loot +3.0M"),
				reasons(text(Map.of(Line.TYPES, 2 * M, Line.LOOT, 3 * M, Line.PET, 4 * M, Line.KEYS, -5 * M))));
	}

	@Test
	void smallLinesAreOneRow() {
		ReviewText text = text(Map.of(Line.EARLY, 0.5 * M, Line.KEYS, 0.3 * M, Line.TIME, -0.49 * M));
		assertEquals(List.of("No shaft left early +0.5M", "Smaller ones -0.2M"), hover(text, Kind.PLAY));
		assertEquals(List.of(), hover(text, Kind.LUCK));
	}

	@Test
	void everyLineHasItsNames() {
		for (Line line : Line.values()) {
			for (double coins : new double[] {3 * M, -3 * M}) {
				ReviewText.Reason reason = text(Map.of(line, coins)).reasons().getFirst();
				assertFalse(reason.name().isEmpty() || reason.chatName().isEmpty(), line.name());
			}
		}
		assertEquals(List.of("Shorter in shafts -3.0M"), reasons(text(Map.of(Line.TIME, -3 * M))));
		assertEquals(List.of("Longer in shafts +3.0M"), reasons(text(Map.of(Line.TIME, 3 * M))));
	}

	@Test
	void noDifferenceHasNoAmount() {
		assertEquals("§7About your usual", text(Map.of(Line.TYPES, 0.04 * M)).heading(false));
		assertEquals("§7About usual", text(Map.of()).heading(true));
		assertEquals("§70.0M", ReviewText.coloured(0));
	}

	@Test
	void saysWhatUsualIs() {
		assertEquals("Your last 5 sessions, 3h 27m with a Fiesta Flask, at average luck and this session's prices.", ReviewText.usual(review(Map.of()), false));
		Reviewed one = new Reviewed(0, 0, Map.of(), Fiesta.State.NONE, 1, 10_800);
		assertEquals("Your last session, 3h 00m outside a Mining Fiesta, at average luck and today's prices.", ReviewText.usual(one, true));
	}

	@Test
	void saysWhatIsMissing() {
		assertEquals("Needs 3h of sessions with a Fiesta Flask. You have 1h 40m.", ReviewText.notEnough(new NotEnough(Fiesta.State.FLASK, 6_000, 4)));
		assertEquals("Needs 3h of sessions in a Mining Fiesta. You have 25m.", ReviewText.notEnough(new NotEnough(Fiesta.State.COLE, 1_530, 12)));
		assertEquals("Needs 3h of sessions outside a Mining Fiesta. You have none.", ReviewText.notEnough(new NotEnough(Fiesta.State.NONE, 0, 0)));
		assertEquals("Needs 10 mined shafts with a Fiesta Flask. You have 7.", ReviewText.notEnough(new NotEnough(Fiesta.State.FLASK, 11_000, 7)));
		assertEquals("Needs 10 mined shafts with a Fiesta Flask. You have none.", ReviewText.notEnough(new NotEnough(Fiesta.State.FLASK, 11_000, 0)));
	}

	private static List<String> chat(SessionReview review) {
		return ReviewText.chat(((Reviewed) review).perHour(), review);
	}

	private static List<String> chat(long session) {
		int at = FIXTURE.sessions().stream().map(ReviewData.Session::id).toList().indexOf(session);
		return chat(SessionReview.of(FIXTURE.data(at), YELLOW_UP_TO));
	}

	@Test
	void chatSaysTheSplitThenTheReasons() {
		assertEquals(List.of("§7Usual §f111.3M§7: luck §a+13.0M§7, play §c-15.0M§7, unexplained §f-1.4M",
				"§7Shaft types §a+6.9M§7, Glossy drops §a+6.2M§7, mine or skip §c-5.0M"), chat(1797628899956L));
		assertEquals(List.of("§7Usual §f108.2M§7: luck §a+40.0M§7, play §c-4.3M§7, unexplained §f+10.7M",
				"§7Glossy drops §a+33.1M§7, efficiency §c-5.9M§7, shaft types §a+5.6M"), chat(1797716967557L));
	}

	@Test
	void chatWithoutABigReasonIsOneLine() {
		assertEquals(List.of("§7Usual §f100.0M§7: luck §a+1.5M§7, play §c-1.5M§7, unexplained §f0.0M"),
				chat(review(Map.of(Line.TYPES, 1.5 * M, Line.KEYS, -1.5 * M))));
	}

	@Test
	void chatSaysNothingWithoutAReview() {
		assertEquals(List.of(), ReviewText.chat(100 * M, null));
		assertEquals(List.of(), ReviewText.chat(100 * M, new NotEnough(Fiesta.State.FLASK, 6_000, 4)));
	}

	@Test
	void aGainNeverRoundsToALoss() {
		Reviewed review = review(100.06 * M, Map.of(Line.TYPES, 0.049 * M, Line.CHOICE, -0.048 * M, Line.TUNNEL, -0.048 * M));
		assertEquals(List.of("Your play -0.1M", "Luck 0.0M", "Unexplained 0.0M"), rows(ReviewText.of(review)));
		Reviewed twoLeft = review(100.04 * M, Map.of(Line.TYPES, 0.04 * M, Line.CHOICE, 0.04 * M, Line.TUNNEL, 0.04 * M));
		assertEquals(List.of("Luck +0.1M", "Your play +0.1M", "Unexplained 0.0M"), rows(ReviewText.of(twoLeft)));
	}

	@Test
	void aReviewOnlyStandsBesideItsOwnRate() {
		Reviewed review = review(Map.of(Line.TYPES, 10 * M));
		assertSame(review, ReviewText.beside(110.04 * M, review));
		assertNull(ReviewText.beside(90 * M, review), "a shaft was left out");
		assertNull(ReviewText.beside(null, review));
		assertEquals(List.of(), ReviewText.chat(110.1 * M, review));
		NotEnough missing = new NotEnough(Fiesta.State.FLASK, 6_000, 4);
		assertSame(missing, ReviewText.beside(90 * M, missing), "says nothing about the rate");
	}
}
