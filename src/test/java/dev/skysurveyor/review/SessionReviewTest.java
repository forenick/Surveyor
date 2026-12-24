package dev.skysurveyor.review;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.review.ReviewData.Session;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewFixture.Expected;
import dev.skysurveyor.review.SessionReview.NoPrices;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.review.SessionReview.TooShort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionReviewTest {
	private static final ReviewFixture FIXTURE = ReviewFixture.read();
	private static final long LEFT_AN_AMBER_EARLY = 1797628899956L;

	@Test
	void sameReviewsAsThePrototype() {
		Map<Long, Reviewed> reviews = new HashMap<>();
		for (int i = 0; i < FIXTURE.sessions().size(); i++) {
			if (SessionReview.of(FIXTURE.data(i)) instanceof Reviewed review) reviews.put(FIXTURE.sessions().get(i).id(), review);
		}
		assertEquals(FIXTURE.reviews().stream().map(Expected::id).sorted().toList(), reviews.keySet().stream().sorted().toList());
		for (Expected expected : FIXTURE.reviews()) {
			Reviewed review = reviews.get(expected.id());
			assertEquals(expected.usual(), review.usual(), 1, "usual " + expected.id());
			assertEquals(expected.difference(), review.difference(), 1, "difference " + expected.id());
			assertEquals(expected.usualSessions(), review.usualSessions());
			assertEquals(expected.usualSeconds(), review.usualSeconds(), 1e-6);
			for (Line line : Line.values()) {
				double was = expected.lines().getOrDefault(line, 0.0);
				double now = review.lines().getOrDefault(line, 0.0);
				assertEquals(was, now, 1, line + " " + expected.id());
			}
			expected.kinds().forEach((kind, coins) -> assertEquals(coins, review.total(kind), 1, kind + " " + expected.id()));
		}
	}

	private static ReviewData reviewed() {
		long id = FIXTURE.reviews().getLast().id();
		return FIXTURE.data(FIXTURE.sessions().stream().map(Session::id).toList().indexOf(id));
	}

	@Test
	void noReviewOfAShortSession() {
		ReviewData data = reviewed();
		Session s = data.session();
		Session tooShort = new Session(s.id(), SessionReview.SHORTEST_SECONDS - 1, s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), 0, s.shafts());
		assertInstanceOf(TooShort.class, SessionReview.of(new ReviewData(tooShort, data.before(), data.gemPrices())));
		Session twoShafts = new Session(s.id(), s.seconds(), s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), 0, s.shafts().subList(0, 2));
		assertInstanceOf(TooShort.class, SessionReview.of(new ReviewData(twoShafts, data.before(), data.gemPrices())));
	}

	@Test
	void saysHowMuchUsualThereIs() {
		ReviewData data = reviewed();
		Session last = data.before().reversed().stream().filter(s -> s.state() == data.session().state() && s.seconds() >= Usual.SHORTEST_SECONDS)
				.findFirst().orElseThrow();
		NotEnough missing = assertInstanceOf(NotEnough.class, SessionReview.of(new ReviewData(data.session(), List.of(last), data.gemPrices())));
		assertEquals(new NotEnough(data.session().state(), last.seconds(), last.mined()), missing);
	}

	@Test
	void theUsualDoesNotLeanOnTheSession() {
		ReviewData data = reviewed();
		Session s = data.session();
		Session slower = new Session(s.id(), s.seconds(), s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), 0, s.shafts().subList(0, 3));
		Reviewed whole = (Reviewed) SessionReview.of(data);
		Reviewed fewer = (Reviewed) SessionReview.of(new ReviewData(slower, data.before(), data.gemPrices()));
		assertEquals(whole.usual(), fewer.usual(), 0.01);
		assertEquals(fewer.difference(), fewer.lines().values().stream().mapToDouble(Double::doubleValue).sum(), 1);
	}

	@Test
	void leavingAShaftNotWorthMiningIsNoEarlyExit() {
		ReviewData data = FIXTURE.data(FIXTURE.sessions().stream().map(Session::id).toList().indexOf(LEFT_AN_AMBER_EARLY));
		assertTrue(((Reviewed) SessionReview.of(data)).lines().containsKey(Line.EARLY));
		Map<String, Double> prices = new HashMap<>(data.gemPrices());
		prices.put("Amber", 0.0);
		Reviewed worthless = (Reviewed) SessionReview.of(new ReviewData(data.session(), data.before(), prices));
		assertEquals(0, worthless.lines().getOrDefault(Line.EARLY, 0.0));
	}

	@Test
	void sessionsWithoutTunnelsAreNoUsual() {
		ReviewData data = reviewed();
		List<Session> onlyInside = data.before().stream().map(s -> new Session(s.id(), s.shafts().stream().mapToDouble(Shaft::seconds).sum(),
				0, 0, 0, s.spent(), 0, s.shafts())).toList();
		assertInstanceOf(NotEnough.class, SessionReview.of(new ReviewData(data.session(), onlyInside, data.gemPrices())));
	}

	@Test
	void noReviewWithoutEveryGemPrice() {
		ReviewData data = reviewed();
		Map<String, Double> prices = new HashMap<>(data.gemPrices());
		prices.remove("Opal");
		assertInstanceOf(NoPrices.class, SessionReview.of(new ReviewData(data.session(), data.before(), prices)));
	}
}
